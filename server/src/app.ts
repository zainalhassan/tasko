import { Hono } from "hono";
import { cors } from "hono/cors";
import type { DatabaseSync } from "node:sqlite";
import {
  cleanText,
  isDate,
  newId,
  normalizeColor,
  todayUtc,
  type Category,
  type Habit,
  type Project,
  type Task,
} from "./db.ts";

type Row = Record<string, unknown>;

function asString(value: unknown): string | null {
  return typeof value === "string" ? value : null;
}

function mapProject(row: Row): Project {
  return { id: String(row.id), name: String(row.name) };
}

function mapCategory(row: Row): Category {
  return { id: String(row.id), name: String(row.name), color: String(row.color) };
}

function mapTask(row: Row): Task {
  return {
    id: String(row.id),
    title: String(row.title),
    dueOn: row.due_on == null ? null : String(row.due_on),
    done: Number(row.done) === 1,
    project: { id: String(row.project_id), name: String(row.project_name) },
    category:
      row.category_id == null
        ? null
        : {
            id: String(row.category_id),
            name: String(row.category_name),
            color: String(row.category_color),
          },
  };
}

function mapHabit(row: Row): Habit {
  return {
    id: String(row.id),
    title: String(row.title),
    doneToday: Number(row.done_today) === 1,
    project:
      row.project_id == null
        ? null
        : { id: String(row.project_id), name: String(row.project_name) },
    category:
      row.category_id == null
        ? null
        : {
            id: String(row.category_id),
            name: String(row.category_name),
            color: String(row.category_color),
          },
  };
}

const TASK_SELECT = `
  SELECT t.id, t.title, t.due_on, t.done,
         p.id AS project_id, p.name AS project_name,
         c.id AS category_id, c.name AS category_name, c.color AS category_color
  FROM tasks t
  JOIN projects p ON p.id = t.project_id
  LEFT JOIN categories c ON c.id = t.category_id
`;

const HABIT_SELECT = `
  SELECT h.id, h.title,
         p.id AS project_id, p.name AS project_name,
         c.id AS category_id, c.name AS category_name, c.color AS category_color,
         CASE WHEN m.habit_id IS NULL THEN 0 ELSE 1 END AS done_today
  FROM habits h
  LEFT JOIN projects p ON p.id = h.project_id
  LEFT JOIN categories c ON c.id = h.category_id
  LEFT JOIN habit_marks m ON m.habit_id = h.id AND m.day = ?
`;

function readDay(value: string | undefined): string | null {
  const day = value && value.length > 0 ? value : todayUtc();
  return isDate(day) ? day : null;
}

async function readJson(c: { req: { json: () => Promise<unknown> } }): Promise<Record<string, unknown> | null> {
  try {
    const value = await c.req.json();
    if (!value || typeof value !== "object" || Array.isArray(value)) return null;
    return value as Record<string, unknown>;
  } catch {
    return null;
  }
}

export function createApp(db: DatabaseSync) {
  const app = new Hono();
  app.use("/api/*", cors({ origin: "*" }));

  app.get("/api/health", (c) => c.json({ ok: true }));

  app.get("/api/projects", (c) => {
    const rows = db.prepare("SELECT id, name FROM projects ORDER BY name COLLATE NOCASE").all() as Row[];
    return c.json(rows.map(mapProject));
  });

  app.post("/api/projects", async (c) => {
    const body = await readJson(c);
    const name = cleanText(body?.name, 60);
    if (!name) return c.json({ error: "Name is required." }, 400);
    const project = { id: newId(), name };
    db.prepare("INSERT INTO projects (id, name, created_at) VALUES (?, ?, ?)").run(project.id, project.name, Date.now());
    return c.json(project, 201);
  });

  app.patch("/api/projects/:id", async (c) => {
    const existing = db.prepare("SELECT id, name FROM projects WHERE id = ?").get(c.req.param("id")) as Row | undefined;
    if (!existing) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    const name = cleanText(body?.name, 60);
    if (!name) return c.json({ error: "Name is required." }, 400);
    db.prepare("UPDATE projects SET name = ? WHERE id = ?").run(name, existing.id);
    return c.json({ id: String(existing.id), name });
  });

  app.delete("/api/projects/:id", (c) => {
    const result = db.prepare("DELETE FROM projects WHERE id = ?").run(c.req.param("id"));
    if (result.changes === 0) return c.json({ error: "Not found." }, 404);
    return c.body(null, 204);
  });

  app.get("/api/categories", (c) => {
    const rows = db.prepare("SELECT id, name, color FROM categories ORDER BY name COLLATE NOCASE").all() as Row[];
    return c.json(rows.map(mapCategory));
  });

  app.post("/api/categories", async (c) => {
    const body = await readJson(c);
    const name = cleanText(body?.name, 24);
    const color = typeof body?.color === "string" ? normalizeColor(body.color) : null;
    if (!name) return c.json({ error: "Name is required." }, 400);
    if (!color) return c.json({ error: "Color is required." }, 400);
    const category = { id: newId(), name, color };
    db.prepare("INSERT INTO categories (id, name, color, created_at) VALUES (?, ?, ?, ?)").run(
      category.id,
      category.name,
      category.color,
      Date.now(),
    );
    return c.json(category, 201);
  });

  app.patch("/api/categories/:id", async (c) => {
    const existing = db.prepare("SELECT id, name, color FROM categories WHERE id = ?").get(c.req.param("id")) as
      | Row
      | undefined;
    if (!existing) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    const name = body && "name" in body ? cleanText(body.name, 24) : String(existing.name);
    const color =
      body && "color" in body
        ? typeof body.color === "string"
          ? normalizeColor(body.color)
          : null
        : String(existing.color);
    if (!name) return c.json({ error: "Name is required." }, 400);
    if (!color) return c.json({ error: "Color is required." }, 400);
    db.prepare("UPDATE categories SET name = ?, color = ? WHERE id = ?").run(name, color, existing.id);
    return c.json({ id: String(existing.id), name, color });
  });

  app.delete("/api/categories/:id", (c) => {
    const result = db.prepare("DELETE FROM categories WHERE id = ?").run(c.req.param("id"));
    if (result.changes === 0) return c.json({ error: "Not found." }, 404);
    return c.body(null, 204);
  });

  function taskById(id: string): Task | null {
    const row = db.prepare(`${TASK_SELECT} WHERE t.id = ?`).get(id) as Row | undefined;
    return row ? mapTask(row) : null;
  }

  function habitById(id: string, day: string): Habit | null {
    const row = db.prepare(`${HABIT_SELECT} WHERE h.id = ?`).get(day, id) as Row | undefined;
    return row ? mapHabit(row) : null;
  }

  function projectExists(id: string): boolean {
    return Boolean(db.prepare("SELECT 1 AS ok FROM projects WHERE id = ?").get(id));
  }

  function categoryExists(id: string): boolean {
    return Boolean(db.prepare("SELECT 1 AS ok FROM categories WHERE id = ?").get(id));
  }

  app.get("/api/tasks", (c) => {
    const today = readDay(c.req.query("today"));
    if (!today) return c.json({ error: "Date is invalid." }, 400);
    const status = c.req.query("status") ?? "open";
    const when = c.req.query("when") ?? "any";
    if (status !== "open" && status !== "done") return c.json({ error: "Status is invalid." }, 400);
    if (when !== "any" && when !== "today" && when !== "overdue") return c.json({ error: "Filter is invalid." }, 400);
    const where = ["t.done = ?"];
    const params: Array<string | number> = [status === "done" ? 1 : 0];
    const projectId = c.req.query("projectId");
    const categoryId = c.req.query("categoryId");
    if (projectId) {
      where.push("t.project_id = ?");
      params.push(projectId);
    }
    if (categoryId) {
      where.push("t.category_id = ?");
      params.push(categoryId);
    }
    if (when === "today") {
      where.push("t.due_on = ?");
      params.push(today);
    } else if (when === "overdue") {
      where.push("t.due_on IS NOT NULL AND t.due_on < ?");
      params.push(today);
    }
    params.push(today);
    const rows = db
      .prepare(
        `${TASK_SELECT} WHERE ${where.join(" AND ")}
         ORDER BY CASE WHEN t.due_on IS NULL THEN 2 WHEN t.due_on < ? THEN 0 ELSE 1 END,
                  t.due_on, t.title COLLATE NOCASE`,
      )
      .all(...params) as Row[];
    return c.json(rows.map(mapTask));
  });

  app.post("/api/tasks", async (c) => {
    const body = await readJson(c);
    const title = cleanText(body?.title, 200);
    const projectId = asString(body?.projectId);
    if (!title) return c.json({ error: "Title is required." }, 400);
    if (!projectId || !projectExists(projectId)) return c.json({ error: "A task needs a project." }, 400);
    let categoryId: string | null = null;
    if (body && "categoryId" in body && body.categoryId != null) {
      if (typeof body.categoryId !== "string" || !categoryExists(body.categoryId)) {
        return c.json({ error: "Category was not found." }, 400);
      }
      categoryId = body.categoryId;
    }
    let dueOn: string | null = null;
    if (body && "dueOn" in body && body.dueOn != null) {
      if (typeof body.dueOn !== "string" || !isDate(body.dueOn)) return c.json({ error: "Date is invalid." }, 400);
      dueOn = body.dueOn;
    }
    const id = newId();
    const now = Date.now();
    db.prepare(
      "INSERT INTO tasks (id, project_id, category_id, title, due_on, done, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 0, ?, ?)",
    ).run(id, projectId, categoryId, title, dueOn, now, now);
    return c.json(taskById(id), 201);
  });

  app.patch("/api/tasks/:id", async (c) => {
    const current = taskById(c.req.param("id"));
    if (!current) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    if (!body) return c.json({ error: "Title is required." }, 400);
    let title = current.title;
    let projectId = current.project.id;
    let categoryId = current.category?.id ?? null;
    let dueOn = current.dueOn;
    let done = current.done;
    if ("title" in body) {
      const next = cleanText(body.title, 200);
      if (!next) return c.json({ error: "Title is required." }, 400);
      title = next;
    }
    if ("projectId" in body) {
      if (typeof body.projectId !== "string" || !projectExists(body.projectId)) {
        return c.json({ error: "A task needs a project." }, 400);
      }
      projectId = body.projectId;
    }
    if ("categoryId" in body) {
      if (body.categoryId == null) categoryId = null;
      else if (typeof body.categoryId !== "string" || !categoryExists(body.categoryId)) {
        return c.json({ error: "Category was not found." }, 400);
      } else categoryId = body.categoryId;
    }
    if ("dueOn" in body) {
      if (body.dueOn == null || body.dueOn === "") dueOn = null;
      else if (typeof body.dueOn !== "string" || !isDate(body.dueOn)) return c.json({ error: "Date is invalid." }, 400);
      else dueOn = body.dueOn;
    }
    if ("done" in body) done = Boolean(body.done);
    db.prepare(
      "UPDATE tasks SET project_id = ?, category_id = ?, title = ?, due_on = ?, done = ?, updated_at = ? WHERE id = ?",
    ).run(projectId, categoryId, title, dueOn, done ? 1 : 0, Date.now(), current.id);
    return c.json(taskById(current.id));
  });

  app.post("/api/tasks/:id/toggle", (c) => {
    const current = taskById(c.req.param("id"));
    if (!current) return c.json({ error: "Not found." }, 404);
    db.prepare("UPDATE tasks SET done = CASE done WHEN 1 THEN 0 ELSE 1 END, updated_at = ? WHERE id = ?").run(
      Date.now(),
      current.id,
    );
    return c.json(taskById(current.id));
  });

  app.delete("/api/tasks/:id", (c) => {
    const result = db.prepare("DELETE FROM tasks WHERE id = ?").run(c.req.param("id"));
    if (result.changes === 0) return c.json({ error: "Not found." }, 404);
    return c.body(null, 204);
  });

  app.get("/api/habits", (c) => {
    const today = readDay(c.req.query("today"));
    if (!today) return c.json({ error: "Date is invalid." }, 400);
    const status = c.req.query("status") ?? "open";
    if (status !== "open" && status !== "done") return c.json({ error: "Status is invalid." }, 400);
    const where = ["done_today = ?"];
    const params: Array<string | number> = [today, status === "done" ? 1 : 0];
    const projectId = c.req.query("projectId");
    const categoryId = c.req.query("categoryId");
    if (projectId === "none") where.push("project_id IS NULL");
    else if (projectId) {
      where.push("project_id = ?");
      params.push(projectId);
    }
    if (categoryId) {
      where.push("category_id = ?");
      params.push(categoryId);
    }
    const rows = db
      .prepare(
        `SELECT * FROM (${HABIT_SELECT}) habits WHERE ${where.join(" AND ")} ORDER BY done_today, title COLLATE NOCASE`,
      )
      .all(...params) as Row[];
    return c.json(rows.map(mapHabit));
  });

  app.post("/api/habits", async (c) => {
    const body = await readJson(c);
    const title = cleanText(body?.title, 200);
    if (!title) return c.json({ error: "Title is required." }, 400);
    let projectId: string | null = null;
    if (body && "projectId" in body && body.projectId != null) {
      if (typeof body.projectId !== "string" || !projectExists(body.projectId)) {
        return c.json({ error: "Project was not found." }, 400);
      }
      projectId = body.projectId;
    }
    let categoryId: string | null = null;
    if (body && "categoryId" in body && body.categoryId != null) {
      if (typeof body.categoryId !== "string" || !categoryExists(body.categoryId)) {
        return c.json({ error: "Category was not found." }, 400);
      }
      categoryId = body.categoryId;
    }
    const id = newId();
    db.prepare("INSERT INTO habits (id, project_id, category_id, title, created_at) VALUES (?, ?, ?, ?, ?)").run(
      id,
      projectId,
      categoryId,
      title,
      Date.now(),
    );
    const today = readDay(undefined);
    return c.json(habitById(id, today!), 201);
  });

  app.patch("/api/habits/:id", async (c) => {
    const today = readDay(c.req.query("today"));
    if (!today) return c.json({ error: "Date is invalid." }, 400);
    const current = habitById(c.req.param("id"), today);
    if (!current) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    if (!body) return c.json({ error: "Title is required." }, 400);
    let title = current.title;
    let projectId = current.project?.id ?? null;
    let categoryId = current.category?.id ?? null;
    if ("title" in body) {
      const next = cleanText(body.title, 200);
      if (!next) return c.json({ error: "Title is required." }, 400);
      title = next;
    }
    if ("projectId" in body) {
      if (body.projectId == null) projectId = null;
      else if (typeof body.projectId !== "string" || !projectExists(body.projectId)) {
        return c.json({ error: "Project was not found." }, 400);
      } else projectId = body.projectId;
    }
    if ("categoryId" in body) {
      if (body.categoryId == null) categoryId = null;
      else if (typeof body.categoryId !== "string" || !categoryExists(body.categoryId)) {
        return c.json({ error: "Category was not found." }, 400);
      } else categoryId = body.categoryId;
    }
    db.prepare("UPDATE habits SET project_id = ?, category_id = ?, title = ? WHERE id = ?").run(
      projectId,
      categoryId,
      title,
      current.id,
    );
    return c.json(habitById(current.id, today));
  });

  function setHabitDone(id: string, day: string, done: boolean) {
    if (done) {
      db.prepare("INSERT INTO habit_marks (habit_id, day) VALUES (?, ?) ON CONFLICT DO NOTHING").run(id, day);
    } else {
      db.prepare("DELETE FROM habit_marks WHERE habit_id = ? AND day = ?").run(id, day);
    }
  }

  app.post("/api/habits/:id/toggle", async (c) => {
    const body = await readJson(c);
    const day = readDay(typeof body?.day === "string" ? body.day : undefined);
    if (!day) return c.json({ error: "Date is invalid." }, 400);
    const current = habitById(c.req.param("id"), day);
    if (!current) return c.json({ error: "Not found." }, 404);
    setHabitDone(current.id, day, !current.doneToday);
    return c.json(habitById(current.id, day));
  });

  app.post("/api/habits/:id/done", async (c) => {
    const body = await readJson(c);
    const day = readDay(typeof body?.day === "string" ? body.day : c.req.query("day"));
    if (!day) return c.json({ error: "Date is invalid." }, 400);
    const current = habitById(c.req.param("id"), day);
    if (!current) return c.json({ error: "Not found." }, 404);
    setHabitDone(current.id, day, true);
    return c.json(habitById(current.id, day));
  });

  app.delete("/api/habits/:id", (c) => {
    const result = db.prepare("DELETE FROM habits WHERE id = ?").run(c.req.param("id"));
    if (result.changes === 0) return c.json({ error: "Not found." }, 404);
    return c.body(null, 204);
  });

  app.get("/api/widget", (c) => {
    const date = readDay(c.req.query("date"));
    if (!date) return c.json({ error: "Date is invalid." }, 400);
    const tasks = db
      .prepare(
        `${TASK_SELECT}
         WHERE t.done = 0 AND t.due_on IS NOT NULL AND t.due_on <= ?
         ORDER BY t.due_on, t.title COLLATE NOCASE
         LIMIT 24`,
      )
      .all(date) as Row[];
    const habits = db
      .prepare(
        `SELECT * FROM (${HABIT_SELECT}) habits ORDER BY done_today, title COLLATE NOCASE LIMIT 24`,
      )
      .all(date) as Row[];
    return c.json({
      date,
      tasks: tasks.map((row) => {
        const task = mapTask(row);
        return {
          id: task.id,
          title: task.title,
          dueOn: task.dueOn,
          overdue: task.dueOn != null && task.dueOn < date,
          project: task.project.name,
          category: task.category?.name ?? "",
          color: task.category?.color ?? "",
        };
      }),
      habits: habits.map((row) => {
        const habit = mapHabit(row);
        return {
          id: habit.id,
          title: habit.title,
          done: habit.doneToday,
          project: habit.project?.name ?? "",
          category: habit.category?.name ?? "",
          color: habit.category?.color ?? "",
        };
      }),
    });
  });

  return app;
}
