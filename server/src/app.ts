import { Hono } from "hono";
import { cors } from "hono/cors";
import type { DatabaseSync } from "node:sqlite";
import {
  cleanNotes,
  cleanText,
  isDate,
  groupColors,
  newId,
  normalizeColor,
  todayUtc,
  type Category,
  type GroupKind,
  type Habit,
  type Project,
  type Task,
} from "./db.ts";
import { habitStats, nextAfter, normalizeClock, normalizeEarly, normalizeRepeat, occursOn } from "../../shared/schedule.ts";

type Row = Record<string, unknown>;

function mapProject(row: Row): Project {
  return {
    id: String(row.id),
    name: String(row.name),
    kind: row.kind === "habit" ? "habit" : "task",
    color: typeof row.color === "string" && row.color ? row.color : "#6B6560",
    position: Number(row.position) || 0,
  };
}

function reservedGroup(name: string): boolean {
  const key = name.trim().toLowerCase();
  return key === "inbox" || key === "all";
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
    priority: Number(row.priority) || 0,
    notes: row.notes == null || row.notes === "" ? null : String(row.notes),
    repeat: row.repeat == null || row.repeat === "" ? null : String(row.repeat),
    remindAt: row.remind_at == null || row.remind_at === "" ? null : String(row.remind_at),
    remindEarly: row.remind_early == null || row.remind_early === "" ? null : Number(row.remind_early),
    project:
      row.project_id == null
        ? null
        : {
            id: String(row.project_id),
            name: String(row.project_name),
            kind: row.project_kind === "habit" ? "habit" : "task",
            color: typeof row.project_color === "string" && row.project_color ? String(row.project_color) : "#6B6560",
            position: Number(row.project_position) || 0,
          },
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
    priority: Number(row.priority) || 0,
    notes: row.notes == null || row.notes === "" ? null : String(row.notes),
    repeat: row.repeat == null || row.repeat === "" ? "daily" : String(row.repeat),
    remindAt: row.remind_at == null || row.remind_at === "" ? null : String(row.remind_at),
    remindEarly: row.remind_early == null || row.remind_early === "" ? null : Number(row.remind_early),
    archived: Number(row.archived) === 1,
    createdAt: Number(row.created_at) || 0,
    position: Number(row.position) || 0,
    streak: 0,
    best: 0,
    total: 0,
    project:
      row.project_id == null
        ? null
        : {
            id: String(row.project_id),
            name: String(row.project_name),
            kind: row.project_kind === "habit" ? "habit" : "task",
            color: typeof row.project_color === "string" && row.project_color ? String(row.project_color) : "#6B6560",
            position: Number(row.project_position) || 0,
          },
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
  SELECT t.id, t.title, t.due_on, t.done, t.priority, t.notes, t.repeat, t.remind_at, t.remind_early,
         p.id AS project_id, p.name AS project_name, p.kind AS project_kind, p.color AS project_color, p.position AS project_position,
         c.id AS category_id, c.name AS category_name, c.color AS category_color
  FROM tasks t
  LEFT JOIN projects p ON p.id = t.project_id
  LEFT JOIN categories c ON c.id = t.category_id
`;

const HABIT_SELECT = `
  SELECT h.id, h.title, h.priority, h.notes, h.repeat, h.remind_at, h.remind_early, h.archived, h.created_at, h.position,
         p.id AS project_id, p.name AS project_name, p.kind AS project_kind, p.color AS project_color, p.position AS project_position,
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

function readPriority(body: Record<string, unknown> | null, fallback: number): number | null {
  if (!body || !("priority" in body) || body.priority == null || body.priority === "") return fallback;
  const value = typeof body.priority === "number" ? body.priority : Number(body.priority);
  if (!Number.isInteger(value) || value < 0 || value > 3) return null;
  return value;
}

function readNotes(body: Record<string, unknown> | null, fallback: string | null): string | null | false {
  if (!body || !("notes" in body)) return fallback;
  if (body.notes == null) return null;
  if (typeof body.notes !== "string") return false;
  return cleanNotes(body.notes);
}

function readRepeat(body: Record<string, unknown> | null, fallback: string | null): string | null | false {
  if (!body || !("repeat" in body)) return fallback;
  if (body.repeat == null || body.repeat === "") return null;
  return normalizeRepeat(body.repeat) ?? false;
}

function readReminder(
  body: Record<string, unknown> | null,
  fallbackAt: string | null,
  fallbackEarly: number | null,
): { at: string | null; early: number | null } | false {
  if (!body || (!("remindAt" in body) && !("remindEarly" in body))) return { at: fallbackAt, early: fallbackEarly };
  let at = fallbackAt;
  if ("remindAt" in body) {
    if (body.remindAt == null || body.remindAt === "") at = null;
    else {
      const clock = normalizeClock(body.remindAt);
      if (!clock) return false;
      at = clock;
    }
  }
  let early = fallbackEarly;
  if ("remindEarly" in body) {
    if (body.remindEarly == null || body.remindEarly === "") early = null;
    else {
      const offset = normalizeEarly(body.remindEarly);
      if (offset == null) return false;
      early = offset;
    }
  }
  if (!at) return { at: null, early: null };
  return { at, early: early ?? 0 };
}

export function createApp(db: DatabaseSync) {
  const app = new Hono();
  app.use("/api/*", cors({ origin: "*" }));

  function nextGroupColor(kind: GroupKind): string {
    const used = new Set((db.prepare("SELECT color FROM projects WHERE kind = ?").all(kind) as Row[]).map((row) => String(row.color)));
    return groupColors.find((color) => !used.has(color)) ?? groupColors[used.size % groupColors.length];
  }

  app.get("/api/health", (c) => c.json({ ok: true }));

  app.get("/api/projects", (c) => {
    const kind = c.req.query("kind");
    if (kind && kind !== "task" && kind !== "habit") return c.json({ error: "Group is invalid." }, 400);
    const rows = (
      kind
        ? db.prepare("SELECT id, name, kind, color, position FROM projects WHERE kind = ? ORDER BY position, name COLLATE NOCASE").all(kind)
        : db.prepare("SELECT id, name, kind, color, position FROM projects ORDER BY kind, position, name COLLATE NOCASE").all()
    ) as Row[];
    return c.json(rows.map(mapProject));
  });

  app.post("/api/projects", async (c) => {
    const body = await readJson(c);
    const name = cleanText(body?.name, 60);
    const kind = body?.kind === "habit" ? "habit" : body?.kind == null || body.kind === "task" ? "task" : null;
    if (!name) return c.json({ error: "Name is required." }, 400);
    if (reservedGroup(name)) return c.json({ error: "Inbox and All are already there." }, 400);
    if (!kind) return c.json({ error: "Group is invalid." }, 400);
    const color = typeof body?.color === "string" ? normalizeColor(body.color) : nextGroupColor(kind);
    if (!color) return c.json({ error: "Color is invalid." }, 400);
    const taken = db.prepare("SELECT 1 AS ok FROM projects WHERE kind = ? AND name = ? COLLATE NOCASE").get(kind, name);
    if (taken) return c.json({ error: "That group already exists." }, 400);
    const position = Number(
      (db.prepare("SELECT COALESCE(MAX(position), -1) + 1 AS next FROM projects WHERE kind = ?").get(kind) as Row).next,
    );
    const project: Project = { id: newId(), name, kind, color, position };
    db.prepare("INSERT INTO projects (id, name, kind, color, position, created_at) VALUES (?, ?, ?, ?, ?, ?)").run(
      project.id,
      project.name,
      project.kind,
      project.color,
      project.position,
      Date.now(),
    );
    return c.json(project, 201);
  });

  app.put("/api/projects/order", async (c) => {
    const body = await readJson(c);
    const kind = body?.kind === "habit" ? "habit" : body?.kind === "task" ? "task" : null;
    const ids = Array.isArray(body?.ids) ? body.ids.filter((id): id is string => typeof id === "string") : null;
    if (!kind || !ids) return c.json({ error: "Group order is invalid." }, 400);
    const rows = db.prepare("SELECT id FROM projects WHERE kind = ?").all(kind) as Row[];
    const have = new Set(rows.map((row) => String(row.id)));
    if (ids.length !== have.size || new Set(ids).size !== ids.length || ids.some((id) => !have.has(id))) {
      return c.json({ error: "Group order is invalid." }, 400);
    }
    const update = db.prepare("UPDATE projects SET position = ? WHERE id = ?");
    db.exec("BEGIN");
    try {
      ids.forEach((id, index) => update.run(index, id));
      db.exec("COMMIT");
    } catch (error) {
      db.exec("ROLLBACK");
      throw error;
    }
    const listed = db
      .prepare("SELECT id, name, kind, color, position FROM projects WHERE kind = ? ORDER BY position, name COLLATE NOCASE")
      .all(kind) as Row[];
    return c.json(listed.map(mapProject));
  });

  app.patch("/api/projects/:id", async (c) => {
    const existing = db.prepare("SELECT id, name, kind, color, position FROM projects WHERE id = ?").get(c.req.param("id")) as Row | undefined;
    if (!existing) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    const name = body && "name" in body ? cleanText(body.name, 60) : String(existing.name);
    const color = body && "color" in body ? (typeof body.color === "string" ? normalizeColor(body.color) : null) : String(existing.color);
    if (!name) return c.json({ error: "Name is required." }, 400);
    if (reservedGroup(name)) return c.json({ error: "Inbox and All are already there." }, 400);
    if (!color) return c.json({ error: "Color is invalid." }, 400);
    const taken = db.prepare("SELECT 1 AS ok FROM projects WHERE kind = ? AND name = ? COLLATE NOCASE AND id != ?").get(existing.kind, name, existing.id);
    if (taken) return c.json({ error: "That group already exists." }, 400);
    db.prepare("UPDATE projects SET name = ?, color = ? WHERE id = ?").run(name, color, existing.id);
    return c.json(mapProject({ ...existing, name, color }));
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

  function decorateHabits(rows: Row[], day: string): Habit[] {
    const habits = rows.map(mapHabit);
    if (habits.length === 0) return habits;
    const marks = db
      .prepare(`SELECT habit_id, day FROM habit_marks WHERE habit_id IN (${habits.map(() => "?").join(",")})`)
      .all(...habits.map((habit) => habit.id)) as Row[];
    const byHabit = new Map<string, string[]>();
    for (const mark of marks) {
      const id = String(mark.habit_id);
      const days = byHabit.get(id) ?? [];
      days.push(String(mark.day));
      byHabit.set(id, days);
    }
    return habits.map((habit) => ({ ...habit, ...habitStats(habit.repeat, byHabit.get(habit.id) ?? [], day) }));
  }

  function habitById(id: string, day: string): Habit | null {
    const row = db.prepare(`${HABIT_SELECT} WHERE h.id = ?`).get(day, id) as Row | undefined;
    return row ? decorateHabits([row], day)[0] : null;
  }

  function projectExists(id: string, kind: GroupKind): boolean {
    return Boolean(db.prepare("SELECT 1 AS ok FROM projects WHERE id = ? AND kind = ?").get(id, kind));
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
    if (projectId === "none") where.push("t.project_id IS NULL");
    else if (projectId) {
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
                  t.priority DESC, t.due_on, t.title COLLATE NOCASE`,
      )
      .all(...params) as Row[];
    return c.json(rows.map(mapTask));
  });

  app.post("/api/tasks", async (c) => {
    const body = await readJson(c);
    const title = cleanText(body?.title, 200);
    if (!title) return c.json({ error: "Title is required." }, 400);
    let projectId: string | null = null;
    if (body && "projectId" in body && body.projectId != null) {
      if (typeof body.projectId !== "string" || !projectExists(body.projectId, "task")) {
        return c.json({ error: "Group was not found." }, 400);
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
    let dueOn: string | null = null;
    if (body && "dueOn" in body && body.dueOn != null) {
      if (typeof body.dueOn !== "string" || !isDate(body.dueOn)) return c.json({ error: "Date is invalid." }, 400);
      dueOn = body.dueOn;
    }
    const priority = readPriority(body, 0);
    if (priority == null) return c.json({ error: "Priority is invalid." }, 400);
    const notes = readNotes(body, null);
    if (notes === false) return c.json({ error: "Description is invalid." }, 400);
    const repeat = readRepeat(body, null);
    if (repeat === false) return c.json({ error: "Repeat is invalid." }, 400);
    const reminder = readReminder(body, null, null);
    if (reminder === false) return c.json({ error: "Reminder is invalid." }, 400);
    const id = newId();
    const now = Date.now();
    db.prepare(
      "INSERT INTO tasks (id, project_id, category_id, title, due_on, done, priority, notes, repeat, remind_at, remind_early, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?, ?)",
    ).run(id, projectId, categoryId, title, dueOn, priority, notes, repeat, reminder.at, reminder.early, now, now);
    return c.json(taskById(id), 201);
  });

  app.patch("/api/tasks/:id", async (c) => {
    const current = taskById(c.req.param("id"));
    if (!current) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    if (!body) return c.json({ error: "Title is required." }, 400);
    let title = current.title;
    let projectId = current.project?.id ?? null;
    let categoryId = current.category?.id ?? null;
    let dueOn = current.dueOn;
    let done = current.done;
    let priority = current.priority;
    let notes = current.notes;
    let repeat = current.repeat;
    let remindAt = current.remindAt;
    let remindEarly = current.remindEarly;
    if ("title" in body) {
      const next = cleanText(body.title, 200);
      if (!next) return c.json({ error: "Title is required." }, 400);
      title = next;
    }
    if ("projectId" in body) {
      if (body.projectId == null || body.projectId === "") projectId = null;
      else if (typeof body.projectId !== "string" || !projectExists(body.projectId, "task")) {
        return c.json({ error: "Group was not found." }, 400);
      } else projectId = body.projectId;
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
    const nextPriority = readPriority(body, priority);
    if (nextPriority == null) return c.json({ error: "Priority is invalid." }, 400);
    priority = nextPriority;
    const nextNotes = readNotes(body, notes);
    if (nextNotes === false) return c.json({ error: "Description is invalid." }, 400);
    notes = nextNotes;
    const nextRepeat = readRepeat(body, repeat);
    if (nextRepeat === false) return c.json({ error: "Repeat is invalid." }, 400);
    repeat = nextRepeat;
    const reminder = readReminder(body, remindAt, remindEarly);
    if (reminder === false) return c.json({ error: "Reminder is invalid." }, 400);
    remindAt = reminder.at;
    remindEarly = reminder.early;
    db.prepare(
      "UPDATE tasks SET project_id = ?, category_id = ?, title = ?, due_on = ?, done = ?, priority = ?, notes = ?, repeat = ?, remind_at = ?, remind_early = ?, updated_at = ? WHERE id = ?",
    ).run(projectId, categoryId, title, dueOn, done ? 1 : 0, priority, notes, repeat, remindAt, remindEarly, Date.now(), current.id);
    return c.json(taskById(current.id));
  });

  app.post("/api/tasks/:id/toggle", async (c) => {
    const current = taskById(c.req.param("id"));
    if (!current) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    const day = readDay(typeof body?.today === "string" ? body.today : undefined);
    if (!day) return c.json({ error: "Date is invalid." }, 400);
    const markingDone = !current.done;
    db.prepare("UPDATE tasks SET done = CASE done WHEN 1 THEN 0 ELSE 1 END, updated_at = ? WHERE id = ?").run(
      Date.now(),
      current.id,
    );
    if (markingDone && current.repeat) {
      const dueOn = nextAfter(current.repeat, current.dueOn ?? day);
      const existing = db
        .prepare(
          "SELECT 1 AS ok FROM tasks WHERE done = 0 AND title = ? AND due_on = ? AND ifnull(repeat, '') = ? AND ifnull(project_id, '') = ?",
        )
        .get(current.title, dueOn, current.repeat, current.project?.id ?? "");
      if (!existing) {
        const now = Date.now();
        db.prepare(
          "INSERT INTO tasks (id, project_id, category_id, title, due_on, done, priority, notes, repeat, remind_at, remind_early, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?, ?)",
        ).run(
          newId(),
          current.project?.id ?? null,
          current.category?.id ?? null,
          current.title,
          dueOn,
          current.priority,
          current.notes,
          current.repeat,
          current.remindAt,
          current.remindEarly,
          now,
          now,
        );
      }
    }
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
    const archived = c.req.query("archived") === "1";
    const status = c.req.query("status") ?? "open";
    if (!archived && status !== "open" && status !== "done") return c.json({ error: "Status is invalid." }, 400);
    const where = archived ? ["archived = 1"] : ["done_today = ?", "archived = 0"];
    const params: Array<string | number> = archived ? [today] : [today, status === "done" ? 1 : 0];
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
        `SELECT * FROM (${HABIT_SELECT}) habits WHERE ${where.join(" AND ")} ORDER BY position, title COLLATE NOCASE`,
      )
      .all(...params) as Row[];
    return c.json(decorateHabits(rows, today));
  });

  app.post("/api/habits", async (c) => {
    const body = await readJson(c);
    const title = cleanText(body?.title, 200);
    if (!title) return c.json({ error: "Title is required." }, 400);
    let projectId: string | null = null;
    if (body && "projectId" in body && body.projectId != null) {
      if (typeof body.projectId !== "string" || !projectExists(body.projectId, "habit")) {
        return c.json({ error: "Group was not found." }, 400);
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
    const priority = readPriority(body, 0);
    if (priority == null) return c.json({ error: "Priority is invalid." }, 400);
    const notes = readNotes(body, null);
    if (notes === false) return c.json({ error: "Description is invalid." }, 400);
    const repeat = readRepeat(body, "daily");
    if (repeat === false) return c.json({ error: "Repeat is invalid." }, 400);
    const reminder = readReminder(body, null, null);
    if (reminder === false) return c.json({ error: "Reminder is invalid." }, 400);
    const id = newId();
    const next = db.prepare("SELECT COALESCE(MAX(position), -1) + 1 AS next FROM habits").get() as Row;
    db.prepare(
      "INSERT INTO habits (id, project_id, category_id, title, priority, notes, repeat, remind_at, remind_early, position, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
    ).run(id, projectId, categoryId, title, priority, notes, repeat || "daily", reminder.at, reminder.early, Number(next.next) || 0, Date.now());
    const today = readDay(undefined);
    return c.json(habitById(id, today!), 201);
  });

  app.put("/api/habits/order", async (c) => {
    const body = await readJson(c);
    const ids = Array.isArray(body?.ids) ? body.ids.filter((id): id is string => typeof id === "string") : null;
    if (!ids) return c.json({ error: "Habit order is invalid." }, 400);
    const rows = db.prepare("SELECT id FROM habits WHERE archived = 0").all() as Row[];
    const have = new Set(rows.map((row) => String(row.id)));
    if (ids.length !== have.size || new Set(ids).size !== ids.length || ids.some((id) => !have.has(id))) {
      return c.json({ error: "Habit order is invalid." }, 400);
    }
    const update = db.prepare("UPDATE habits SET position = ? WHERE id = ?");
    db.exec("BEGIN");
    try {
      ids.forEach((id, index) => update.run(index, id));
      db.exec("COMMIT");
    } catch (error) {
      db.exec("ROLLBACK");
      throw error;
    }
    const today = readDay(undefined);
    const listed = db
      .prepare(`SELECT * FROM (${HABIT_SELECT}) habits WHERE archived = 0 ORDER BY position, title COLLATE NOCASE`)
      .all(today) as Row[];
    return c.json(decorateHabits(listed, today!));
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
    let priority = current.priority;
    let notes = current.notes;
    let repeat = current.repeat ?? "daily";
    let remindAt = current.remindAt;
    let remindEarly = current.remindEarly;
    let archived = current.archived;
    if ("title" in body) {
      const next = cleanText(body.title, 200);
      if (!next) return c.json({ error: "Title is required." }, 400);
      title = next;
    }
    if ("projectId" in body) {
      if (body.projectId == null) projectId = null;
      else if (typeof body.projectId !== "string" || !projectExists(body.projectId, "habit")) {
        return c.json({ error: "Group was not found." }, 400);
      } else projectId = body.projectId;
    }
    if ("categoryId" in body) {
      if (body.categoryId == null) categoryId = null;
      else if (typeof body.categoryId !== "string" || !categoryExists(body.categoryId)) {
        return c.json({ error: "Category was not found." }, 400);
      } else categoryId = body.categoryId;
    }
    const nextPriority = readPriority(body, priority);
    if (nextPriority == null) return c.json({ error: "Priority is invalid." }, 400);
    priority = nextPriority;
    const nextNotes = readNotes(body, notes);
    if (nextNotes === false) return c.json({ error: "Description is invalid." }, 400);
    notes = nextNotes;
    const nextRepeat = readRepeat(body, repeat);
    if (nextRepeat === false) return c.json({ error: "Repeat is invalid." }, 400);
    repeat = nextRepeat || "daily";
    const reminder = readReminder(body, remindAt, remindEarly);
    if (reminder === false) return c.json({ error: "Reminder is invalid." }, 400);
    remindAt = reminder.at;
    remindEarly = reminder.early;
    if ("archived" in body) archived = Boolean(body.archived);
    db.prepare(
      "UPDATE habits SET project_id = ?, category_id = ?, title = ?, priority = ?, notes = ?, repeat = ?, remind_at = ?, remind_early = ?, archived = ? WHERE id = ?",
    ).run(projectId, categoryId, title, priority, notes, repeat, remindAt, remindEarly, archived ? 1 : 0, current.id);
    return c.json(habitById(current.id, today));
  });

  function setHabitDone(id: string, day: string, done: boolean) {
    if (done) {
      db.prepare("INSERT INTO habit_marks (habit_id, day) VALUES (?, ?) ON CONFLICT DO NOTHING").run(id, day);
    } else {
      db.prepare("DELETE FROM habit_marks WHERE habit_id = ? AND day = ?").run(id, day);
    }
  }

  app.get("/api/habits/:id/marks", (c) => {
    const id = c.req.param("id");
    const existing = db.prepare("SELECT 1 AS ok FROM habits WHERE id = ?").get(id);
    if (!existing) return c.json({ error: "Not found." }, 404);
    const rows = db.prepare("SELECT day FROM habit_marks WHERE habit_id = ? ORDER BY day").all(id) as Row[];
    return c.json({ days: rows.map((row) => String(row.day)) });
  });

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
        `SELECT * FROM (${HABIT_SELECT}) habits WHERE archived = 0 ORDER BY position, title COLLATE NOCASE`,
      )
      .all(date) as Row[];
    const scheduled = habits.filter((row) => occursOn(row.repeat == null ? "daily" : String(row.repeat), date)).slice(0, 24);
    return c.json({
      date,
      tasks: tasks.map((row) => {
        const task = mapTask(row);
        return {
          id: task.id,
          title: task.title,
          dueOn: task.dueOn,
          overdue: task.dueOn != null && task.dueOn < date,
          project: task.project?.name ?? "",
          category: task.category?.name ?? "",
          color: task.category?.color ?? "",
        };
      }),
      habits: scheduled.map((row) => {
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
