import { createHash, randomBytes, scryptSync, timingSafeEqual } from "node:crypto";
import { Hono } from "hono";
import { cors } from "hono/cors";
import { HTTPException } from "hono/http-exception";
import type { DatabaseSync } from "node:sqlite";
import {
  cleanNotes,
  cleanText,
  isDate,
  groupColors,
  newId,
  normalizeColor,
  normalizeDoneWhen,
  todayUtc,
  type Category,
  type DoneWhen,
  type GroupKind,
  type Habit,
  type HabitPartner,
  type Milestone,
  type MilestoneRef,
  type Project,
  type Task,
} from "./db.ts";
import { addDays, habitTarget, habitStats, nextAfter, normalizeClock, normalizeEarly, normalizeRepeat, occursOn } from "../../shared/schedule.ts";
import { habitIcons } from "../../shared/habit-icons.ts";
import { groupIcons } from "../../shared/group-icons.ts";

type Row = Record<string, unknown>;

function mapProject(row: Row, userId = ""): Project {
  return {
    id: String(row.id),
    name: String(row.name),
    kind: row.kind === "habit" ? "habit" : "task",
    color: typeof row.color === "string" && row.color ? row.color : "#6B6560",
    position: Number(row.position) || 0,
    icon: typeof row.icon === "string" && groupIconIds.has(row.icon) ? row.icon : null,
    mine: String(row.owner_id ?? "") === userId,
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
    startOn: row.start_on == null ? null : String(row.start_on),
    done: Number(row.done) === 1,
    wontDo: Number(row.wont_do) === 1,
    doneWhen: normalizeDoneWhen(row.done_when, "anyone") ?? "anyone",
    checkedByMe: false,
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
            icon: typeof row.project_icon === "string" && groupIconIds.has(row.project_icon) ? row.project_icon : null,
          },
    milestone:
      row.milestone_id == null
        ? null
        : {
            id: String(row.milestone_id),
            name: String(row.milestone_name),
            dueOn: row.milestone_due_on == null || row.milestone_due_on === "" ? null : String(row.milestone_due_on),
            position: Number(row.milestone_position) || 0,
          },
    category:
      row.category_id == null
        ? null
        : {
            id: String(row.category_id),
            name: String(row.category_name),
            color: String(row.category_color),
          },
    assignee:
      row.assignee_id == null
        ? null
        : {
            id: String(row.assignee_id),
            username: String(row.assignee_username ?? ""),
            name:
              row.assignee_display == null || row.assignee_display === ""
                ? String(row.assignee_username ?? "")
                : String(row.assignee_display),
          },
    partners: [],
    subtasks: [],
    position: Number(row.position) || 0,
  };
}

function mapHabit(row: Row): Habit {
  return {
    countToday: 0,
    id: String(row.id),
    title: String(row.title),
    doneToday: Number(row.done_today) === 1,
    doneWhen: normalizeDoneWhen(row.done_when, "anyone") ?? "anyone",
    checkedByMe: Number(row.done_today) === 1,
    icon: typeof row.icon === "string" && habitIconIds.has(row.icon) ? row.icon : null,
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
            icon: typeof row.project_icon === "string" && groupIconIds.has(row.project_icon) ? row.project_icon : null,
            mine: false,
          },
    category:
      row.category_id == null
        ? null
        : {
            id: String(row.category_id),
            name: String(row.category_name),
            color: String(row.category_color),
          },
    mine: false,
    partners: [],
  };
}

function rollupDone(mode: DoneWhen, mine: boolean, any: boolean, all: boolean): boolean {
  if (mode === "each") return mine;
  if (mode === "everyone") return all;
  return any;
}

const TASK_SELECT = `
  SELECT t.id, t.title, t.due_on, t.start_on, t.done, t.wont_do, t.done_when, t.priority, t.notes, t.repeat, t.remind_at, t.remind_early, t.parent_id, t.assignee_id, t.position, t.owner_id,
         p.id AS project_id, p.name AS project_name, p.kind AS project_kind, p.icon AS project_icon, p.color AS project_color, p.position AS project_position, p.owner_id AS project_owner_id,
         m.id AS milestone_id, m.name AS milestone_name, m.due_on AS milestone_due_on, m.position AS milestone_position,
         c.id AS category_id, c.name AS category_name, c.color AS category_color,
         au.username AS assignee_username, au.display_name AS assignee_display
  FROM tasks t
  LEFT JOIN projects p ON p.id = t.project_id
  LEFT JOIN milestones m ON m.id = t.milestone_id
  LEFT JOIN categories c ON c.id = t.category_id
  LEFT JOIN users au ON au.id = t.assignee_id
`;

const HABIT_SELECT = `
  SELECT h.id, h.title, h.priority, h.notes, h.icon, h.repeat, h.remind_at, h.remind_early, h.archived, h.created_at, h.position, h.owner_id, h.done_when,
         p.id AS project_id, p.name AS project_name, p.kind AS project_kind, p.icon AS project_icon, p.color AS project_color, p.position AS project_position, p.owner_id AS project_owner_id,
         c.id AS category_id, c.name AS category_name, c.color AS category_color,
         CASE WHEN m.habit_id IS NULL THEN 0 ELSE 1 END AS done_today
  FROM habits h
  LEFT JOIN projects p ON p.id = h.project_id
  LEFT JOIN categories c ON c.id = h.category_id
  LEFT JOIN habit_marks m ON m.habit_id = h.id AND m.day = ? AND m.user_id = ?
`;

function readDay(value: string | undefined): string | null {
  const day = value && value.length > 0 ? value : todayUtc();
  return isDate(day) ? day : null;
}

const groupIconIds = new Set(groupIcons.map((icon) => icon.id));
const habitIconIds = new Set(habitIcons.map((icon) => icon.id));

function readHabitIcon(body: Record<string, unknown> | null, fallback: string | null): string | null | false {
  if (!body || !("icon" in body)) return fallback;
  if (body.icon === null) return null;
  return typeof body.icon === "string" && habitIconIds.has(body.icon) ? body.icon : false;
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
  const boardListeners = new Map<string, Set<() => void>>();

  function publishCompletion(kind: "task" | "habit", id: string, removedUserId?: string) {
    if (boardListeners.size === 0) return;
    const visibility = kind === "task" ? seeTask : seeHabit;
    const table = kind === "task" ? "tasks" : "habits";
    const readable = db.prepare(`SELECT 1 FROM ${table} item WHERE item.id = ? AND ${visibility("item", "").sql}`);
    for (const [userId, listeners] of boardListeners) {
      if (userId !== removedUserId && !readable.get(id, ...visibility("item", userId).params)) continue;
      for (const notify of listeners) notify();
    }
  }

  function seeProject(alias: string, userId: string) {
    return {
      sql: `(${alias}.owner_id = ? OR EXISTS (SELECT 1 FROM group_shares gs WHERE gs.project_id = ${alias}.id AND gs.user_id = ?))`,
      params: [userId, userId],
    };
  }

  function seeTask(alias: string, userId: string) {
    return {
      sql: `(${alias}.owner_id = ? OR EXISTS (
        SELECT 1 FROM projects p WHERE p.id = ${alias}.project_id AND (
          p.owner_id = ? OR EXISTS (SELECT 1 FROM group_shares gs WHERE gs.project_id = p.id AND gs.user_id = ?)
        )
      ) OR EXISTS (
        SELECT 1 FROM tasks parent WHERE parent.id = ${alias}.parent_id AND (
          parent.owner_id = ? OR EXISTS (
            SELECT 1 FROM projects pp WHERE pp.id = parent.project_id AND (
              pp.owner_id = ? OR EXISTS (SELECT 1 FROM group_shares gsp WHERE gsp.project_id = pp.id AND gsp.user_id = ?)
            )
          )
        )
      ))`,
      params: [userId, userId, userId, userId, userId, userId],
    };
  }

  function seeHabit(alias: string, userId: string) {
    return {
      sql: `(${alias}.owner_id = ? OR EXISTS (SELECT 1 FROM habit_shares hs WHERE hs.habit_id = ${alias}.id AND hs.user_id = ?) OR (EXISTS (
        SELECT 1 FROM projects p WHERE p.id = ${alias}.project_id AND (
          p.owner_id = ? OR EXISTS (SELECT 1 FROM group_shares gs WHERE gs.project_id = p.id AND gs.user_id = ?)
        )
      ) AND NOT EXISTS (
        SELECT 1 FROM habit_share_exclusions x WHERE x.habit_id = ${alias}.id AND x.user_id = ?
      )))`,
      params: [userId, userId, userId, userId, userId],
    };
  }

  function claim(userId: string) {
    const home = db.prepare("SELECT user_id FROM home WHERE id = 1").get() as Row | undefined;
    if (home) return;
    db.exec("BEGIN");
    try {
      db.prepare("INSERT INTO home (id, user_id) VALUES (1, ?)").run(userId);
      db.prepare("UPDATE projects SET owner_id = ? WHERE owner_id = ''").run(userId);
      db.prepare("UPDATE tasks SET owner_id = ? WHERE owner_id = ''").run(userId);
      db.prepare("UPDATE habits SET owner_id = ? WHERE owner_id = ''").run(userId);
      db.prepare("UPDATE task_day_times SET user_id = ? WHERE user_id = ''").run(userId);
      db.prepare("UPDATE habit_day_times SET user_id = ? WHERE user_id = ''").run(userId);
      db.prepare("UPDATE habit_marks SET user_id = ? WHERE user_id = ''").run(userId);
      db.prepare("UPDATE activity_events SET actor_id = ? WHERE actor_id = ''").run(userId);
      db.exec("COMMIT");
    } catch (error) {
      db.exec("ROLLBACK");
      throw error;
    }
  }

  function recordActivity(input: {
    kind: string;
    actorId: string;
    taskId?: string | null;
    habitId?: string | null;
    projectId?: string | null;
    body?: string | null;
  }) {
    db.prepare(
      "INSERT INTO activity_events (id, kind, actor_id, task_id, habit_id, project_id, body, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
    ).run(
      newId(),
      input.kind,
      input.actorId,
      input.taskId ?? null,
      input.habitId ?? null,
      input.projectId ?? null,
      input.body ?? null,
      Date.now(),
    );
  }

  function mapActivity(row: Row, viewerId: string) {
    const actorId = String(row.actor_id ?? "");
    const username = row.actor_username == null ? "" : String(row.actor_username);
    const display = row.actor_display == null || row.actor_display === "" ? null : String(row.actor_display);
    const name = display || username || (actorId === viewerId ? "You" : "Someone");
    return {
      id: String(row.id),
      kind: String(row.kind),
      body: row.body == null ? null : String(row.body),
      createdAt: Number(row.created_at) || 0,
      taskId: row.task_id == null ? null : String(row.task_id),
      habitId: row.habit_id == null ? null : String(row.habit_id),
      projectId: row.project_id == null ? null : String(row.project_id),
      title: row.item_title == null ? null : String(row.item_title),
      actor: { id: actorId, username, name },
    };
  }

  function actor(c: { req: { header: (name: string) => string | undefined } }) {
    const authorization = c.req.header("authorization");
    const web = c.req.header("x-tasko-client") === "pwa";
    const row = accountFrom(authorization);
    if (!row) {
      if (web && authorization) throw new HTTPException(401, { res: Response.json({ error: "Sign in again to continue." }, { status: 401 }) });
      return { id: "", account: false };
    }
    const id = String(row.id);
    // PWA accounts can be created by collaborators. Keep the shared guest data separate.
    if (!web) claim(id);
    return { id, account: true };
  }

  function accountName(value: unknown): string | null {
    if (typeof value !== "string") return null;
    const name = value.trim().replace(/\s+/g, " ");
    if (name.length < 1 || name.length > 40) return null;
    return name;
  }

  function usernameOf(value: unknown): string | null {
    if (typeof value !== "string") return null;
    const name = value.trim();
    if (!/^[A-Za-z0-9_]{3,20}$/.test(name)) return null;
    return name;
  }

  function emailOf(value: unknown): string | null {
    if (typeof value !== "string") return null;
    const email = value.trim().toLowerCase();
    if (email.length > 80 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return null;
    return email;
  }

  function avatarOf(value: unknown): { bytes: Buffer; type: string } | null | false {
    if (value == null || value === "") return null;
    if (typeof value !== "string") return false;
    const match = /^data:(image\/(?:jpeg|png|webp));base64,([A-Za-z0-9+/=\s]+)$/.exec(value.trim());
    const type = match?.[1] ?? "image/jpeg";
    const payload = (match?.[2] ?? value).replace(/\s/g, "");
    if (!match && !/^[A-Za-z0-9+/=]+$/.test(payload)) return false;
    if (!match && type !== "image/jpeg") return false;
    let bytes: Buffer;
    try {
      bytes = Buffer.from(payload, "base64");
    } catch {
      return false;
    }
    if (bytes.length < 16 || bytes.length > 1_200_000) return false;
    return { bytes, type };
  }

  function hashPassword(password: string): string {
    const salt = randomBytes(16);
    const hash = scryptSync(password, salt, 32);
    return `scrypt$${salt.toString("base64")}$${hash.toString("base64")}`;
  }

  function passwordMatches(password: string, stored: string): boolean {
    const [kind, salt, expected] = stored.split("$");
    if (kind !== "scrypt" || !salt || !expected) return false;
    const actual = scryptSync(password, Buffer.from(salt, "base64"), 32);
    const want = Buffer.from(expected, "base64");
    return actual.length === want.length && timingSafeEqual(actual, want);
  }

  function tokenHash(token: string): string {
    return createHash("sha256").update(token).digest("hex");
  }

  function bearer(header: string | undefined): string | null {
    if (!header?.startsWith("Bearer ")) return null;
    const token = header.slice(7).trim();
    return token || null;
  }

  function avatarData(row: Row): string | null {
    const bytes = row.avatar == null ? null : Buffer.isBuffer(row.avatar) ? row.avatar : Buffer.from(row.avatar as Uint8Array);
    return bytes && bytes.length > 0 ? `data:${row.avatar_type || "image/jpeg"};base64,${bytes.toString("base64")}` : null;
  }

  function publicAccount(row: Row) {
    const username = String(row.username);
    const displayName = row.display_name == null || row.display_name === "" ? null : String(row.display_name);
    return {
      id: String(row.id),
      username,
      email: String(row.email),
      displayName,
      avatar: avatarData(row),
      name: displayName ?? username,
    };
  }

  function accountFrom(header: string | undefined): Row | null {
    const token = bearer(header);
    if (!token) return null;
    const row = db
      .prepare(
        `SELECT u.* FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token_hash = ?`,
      )
      .get(tokenHash(token)) as Row | undefined;
    return row ?? null;
  }

  app.get("/api/board/updates", (c) => {
    const token = bearer(c.req.header("authorization"));
    const session = db.prepare("SELECT user_id FROM sessions WHERE token_hash = ?");
    const hash = token ? tokenHash(token) : "";
    const account = token ? session.get(hash) : undefined;
    if (!account) return c.json({ error: "Sign in to receive board updates." }, 401);
    const userId = String(account.user_id);
    const signal = c.req.raw.signal;
    const encoder = new TextEncoder();
    const refresh = encoder.encode("data: refresh\n\n");
    const heartbeat = encoder.encode(": heartbeat\n\n");
    const listeners = boardListeners.get(userId) ?? new Set<() => void>();
    let cleanup = () => {};
    const stream = new ReadableStream<Uint8Array>({
      start(controller) {
        let closed = false;
        function send(data: Uint8Array) {
          if (closed) return;
          if (!session.get(hash) || (controller.desiredSize ?? 0) <= 0) {
            stop();
            return;
          }
          controller.enqueue(data);
        }
        const notify = () => send(refresh);
        const timer = setInterval(() => send(heartbeat), 15_000);
        function stop() {
          cleanup();
          controller.close();
        }
        cleanup = () => {
          if (closed) return;
          closed = true;
          clearInterval(timer);
          signal.removeEventListener("abort", stop);
          listeners.delete(notify);
          if (listeners.size === 0) boardListeners.delete(userId);
        };
        listeners.add(notify);
        boardListeners.set(userId, listeners);
        signal.addEventListener("abort", stop, { once: true });
        if (signal.aborted) stop();
        else notify();
      },
      cancel() {
        cleanup();
      },
    }, { highWaterMark: 8 });
    return new Response(stream, {
      headers: {
        "Content-Type": "text/event-stream; charset=utf-8",
        "Cache-Control": "no-store, no-transform",
        "X-Accel-Buffering": "no",
      },
    });
  });

  function issueSession(row: Row) {
    const token = randomBytes(32).toString("base64url");
    db.prepare("INSERT INTO sessions (token_hash, user_id, created_at) VALUES (?, ?, ?)").run(tokenHash(token), String(row.id), Date.now());
    return { token, ...publicAccount(row) };
  }

  app.post("/api/account", async (c) => {
    const body = await readJson(c);
    const username = usernameOf(body?.username);
    const email = emailOf(body?.email);
    const password = typeof body?.password === "string" ? body.password : "";
    const displayName = body?.displayName == null || body.displayName === "" ? null : accountName(body.displayName);
    const avatar = avatarOf(body?.avatar);
    if (!username) return c.json({ error: "Username needs 3 to 20 letters, numbers, or underscores." }, 400);
    if (!email) return c.json({ error: "Email is required." }, 400);
    if (password.length < 8) return c.json({ error: "Use at least 8 characters." }, 400);
    if (body?.displayName != null && body.displayName !== "" && !displayName) return c.json({ error: "Display name is too long." }, 400);
    if (avatar === false) return c.json({ error: "That photo could not be used." }, 400);
    const takenName = db.prepare("SELECT id FROM users WHERE username = ? COLLATE NOCASE").get(username) as Row | undefined;
    if (takenName) return c.json({ error: "That username is taken." }, 409);
    const takenEmail = db.prepare("SELECT id FROM users WHERE email = ? COLLATE NOCASE").get(email) as Row | undefined;
    if (takenEmail) return c.json({ error: "That email already has an account. Sign in instead." }, 409);
    const id = newId();
    db.prepare(
      "INSERT INTO users (id, username, email, password_hash, display_name, avatar, avatar_type, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
    ).run(id, username, email, hashPassword(password), displayName, avatar?.bytes ?? null, avatar?.type ?? null, Date.now());
    const row = db.prepare("SELECT * FROM users WHERE id = ?").get(id) as Row;
    return c.json(issueSession(row), 201);
  });

  app.post("/api/account/login", async (c) => {
    const body = await readJson(c);
    const login = typeof body?.username === "string" ? body.username.trim() : "";
    const password = typeof body?.password === "string" ? body.password : "";
    if (!login || !password) return c.json({ error: "Username and password are required." }, 400);
    const row = db
      .prepare("SELECT * FROM users WHERE username = ? COLLATE NOCASE OR email = ? COLLATE NOCASE")
      .get(login, login.toLowerCase()) as Row | undefined;
    if (!row || !passwordMatches(password, String(row.password_hash))) return c.json({ error: "Username or password is wrong." }, 401);
    return c.json(issueSession(row));
  });

  app.patch("/api/account", async (c) => {
    const row = accountFrom(c.req.header("authorization"));
    if (!row) return c.json({ error: "Not signed in." }, 401);
    const body = await readJson(c);
    let displayName = row.display_name == null ? null : String(row.display_name);
    let avatar = row.avatar ?? null;
    let avatarType = row.avatar_type ?? null;
    if (body && "displayName" in body) {
      displayName = body.displayName == null || body.displayName === "" ? null : accountName(body.displayName);
      if (body.displayName != null && body.displayName !== "" && !displayName) return c.json({ error: "Display name is too long." }, 400);
    }
    if (body && "avatar" in body) {
      const next = avatarOf(body.avatar);
      if (next === false) return c.json({ error: "That photo could not be used." }, 400);
      avatar = next?.bytes ?? null;
      avatarType = next?.type ?? null;
    }
    db.prepare("UPDATE users SET display_name = ?, avatar = ?, avatar_type = ? WHERE id = ?").run(displayName, avatar, avatarType, String(row.id));
    const saved = db.prepare("SELECT * FROM users WHERE id = ?").get(String(row.id)) as Row;
    return c.json(publicAccount(saved));
  });

  app.get("/api/account", (c) => {
    const account = accountFrom(c.req.header("authorization"));
    if (!account) return c.json({ error: "Not signed in." }, 401);
    return c.json(publicAccount(account));
  });

  app.delete("/api/account/session", (c) => {
    const token = bearer(c.req.header("authorization"));
    if (token) db.prepare("DELETE FROM sessions WHERE token_hash = ?").run(tokenHash(token));
    return c.body(null, 204);
  });

  app.post("/api/collaborate", (c) => {
    const account = accountFrom(c.req.header("authorization"));
    if (!account) return c.json({ error: "Create an account to collaborate." }, 401);
    return c.json({ ready: false, name: publicAccount(account).name });
  });

  function nextGroupColor(kind: GroupKind): string {
    const used = new Set((db.prepare("SELECT color FROM projects WHERE kind = ?").all(kind) as Row[]).map((row) => String(row.color)));
    return groupColors.find((color) => !used.has(color)) ?? groupColors[used.size % groupColors.length];
  }

  app.get("/api/health", (c) => c.json({ ok: true }));

  app.get("/api/projects", (c) => {
    const who = actor(c);
    const kind = c.req.query("kind");
    if (kind && kind !== "task" && kind !== "habit") return c.json({ error: "Group is invalid." }, 400);
    const see = seeProject("projects", who.id);
    const rows = (
      kind
        ? db.prepare(`SELECT id, name, kind, color, icon, position, owner_id FROM projects WHERE kind = ? AND ${see.sql} ORDER BY position, name COLLATE NOCASE`).all(kind, ...see.params)
        : db.prepare(`SELECT id, name, kind, color, icon, position, owner_id FROM projects WHERE ${see.sql} ORDER BY kind, position, name COLLATE NOCASE`).all(...see.params)
    ) as Row[];
    return c.json(rows.map((row) => mapProject(row, who.id)));
  });

  app.post("/api/projects", async (c) => {
    const body = await readJson(c);
    const name = cleanText(body?.name, 60);
    const kind = body?.kind === "habit" ? "habit" : body?.kind == null || body.kind === "task" ? "task" : null;
    if (!name) return c.json({ error: "Name is required." }, 400);
    if (reservedGroup(name)) return c.json({ error: "Inbox and All are already there." }, 400);
    if (!kind) return c.json({ error: "Group is invalid." }, 400);
    const who = actor(c);
    const color = typeof body?.color === "string" ? normalizeColor(body.color) : nextGroupColor(kind);
    if (!color) return c.json({ error: "Color is invalid." }, 400);
    const icon = body?.icon ?? null;
    if (icon !== null && (typeof icon !== "string" || !groupIconIds.has(icon))) return c.json({ error: "Icon is invalid." }, 400);
    const taken = db.prepare("SELECT 1 AS ok FROM projects WHERE kind = ? AND owner_id = ? AND name = ? COLLATE NOCASE").get(kind, who.id, name);
    if (taken) return c.json({ error: "That group already exists." }, 400);
    const position = Number(
      (db.prepare("SELECT COALESCE(MAX(position), -1) + 1 AS next FROM projects WHERE kind = ? AND owner_id = ?").get(kind, who.id) as Row).next,
    );
    const id = newId();
    db.prepare("INSERT INTO projects (id, name, kind, color, position, owner_id, created_at, icon) VALUES (?, ?, ?, ?, ?, ?, ?, ?)").run(
      id,
      name,
      kind,
      color,
      position,
      who.id,
      Date.now(),
      icon,
    );
    return c.json(mapProject({ id, name, kind, color, icon, position, owner_id: who.id }, who.id), 201);
  });

  app.put("/api/projects/order", async (c) => {
    const body = await readJson(c);
    const kind = body?.kind === "habit" ? "habit" : body?.kind === "task" ? "task" : null;
    const ids = Array.isArray(body?.ids) ? body.ids.filter((id): id is string => typeof id === "string") : null;
    if (!kind || !ids) return c.json({ error: "Group order is invalid." }, 400);
    const who = actor(c);
    const see = seeProject("p", who.id);
    const rows = db.prepare(`SELECT id FROM projects p WHERE kind = ? AND ${see.sql}`).all(kind, ...see.params) as Row[];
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
      .prepare(`SELECT id, name, kind, color, icon, position, owner_id FROM projects p WHERE kind = ? AND ${see.sql} ORDER BY position, name COLLATE NOCASE`)
      .all(kind, ...see.params) as Row[];
    return c.json(listed.map((row) => mapProject(row, who.id)));
  });

  app.patch("/api/projects/:id", async (c) => {
    const who = actor(c);
    const existing = db.prepare("SELECT id, name, kind, color, icon, position, owner_id FROM projects WHERE id = ? AND owner_id = ?").get(c.req.param("id"), who.id) as Row | undefined;
    if (!existing) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    const name = body && "name" in body ? cleanText(body.name, 60) : String(existing.name);
    const color = body && "color" in body ? (typeof body.color === "string" ? normalizeColor(body.color) : null) : String(existing.color);
    if (!name) return c.json({ error: "Name is required." }, 400);
    if (reservedGroup(name)) return c.json({ error: "Inbox and All are already there." }, 400);
    if (!color) return c.json({ error: "Color is invalid." }, 400);
    const icon = body && "icon" in body ? body.icon : existing.icon ?? null;
    if (icon !== null && (typeof icon !== "string" || !groupIconIds.has(icon))) return c.json({ error: "Icon is invalid." }, 400);
    const taken = db.prepare("SELECT 1 AS ok FROM projects WHERE kind = ? AND owner_id = ? AND name = ? COLLATE NOCASE AND id != ?").get(existing.kind, who.id, name, existing.id);
    if (taken) return c.json({ error: "That group already exists." }, 400);
    db.prepare("UPDATE projects SET name = ?, color = ?, icon = ? WHERE id = ?").run(name, color, icon, existing.id);
    return c.json(mapProject({ ...existing, name, color, icon }, who.id));
  });

  app.delete("/api/projects/:id", (c) => {
    const who = actor(c);
    const result = db.prepare("DELETE FROM projects WHERE id = ? AND owner_id = ?").run(c.req.param("id"), who.id);
    if (result.changes === 0) return c.json({ error: "Not found." }, 404);
    return c.body(null, 204);
  });

  app.get("/api/milestones", (c) => {
    const who = actor(c);
    const today = readDay(c.req.query("today"));
    if (!today) return c.json({ error: "Date is invalid." }, 400);
    return c.json(listVisibleMilestones(who.id, today));
  });

  app.get("/api/projects/:id/milestones", (c) => {
    const who = actor(c);
    const today = readDay(c.req.query("today"));
    if (!today) return c.json({ error: "Date is invalid." }, 400);
    const id = c.req.param("id");
    if (!projectVisible(id, "task", who.id)) return c.json({ error: "Not found." }, 404);
    return c.json(decorateMilestones(id, who.id, today));
  });

  app.post("/api/projects/:id/milestones", async (c) => {
    const who = actor(c);
    const project = ownedTaskProject(c.req.param("id"), who.id);
    if (!project) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    const name = cleanText(body?.name, 80);
    if (!name) return c.json({ error: "Name is required." }, 400);
    let dueOn: string | null = null;
    if (body && "dueOn" in body && body.dueOn != null && body.dueOn !== "") {
      if (typeof body.dueOn !== "string" || !isDate(body.dueOn)) return c.json({ error: "Date is invalid." }, 400);
      dueOn = body.dueOn;
    }
    const taken = db.prepare("SELECT 1 AS ok FROM milestones WHERE project_id = ? AND name = ? COLLATE NOCASE").get(project.id, name);
    if (taken) return c.json({ error: "That milestone already exists." }, 400);
    const position = Number((db.prepare("SELECT COALESCE(MAX(position), -1) + 1 AS next FROM milestones WHERE project_id = ?").get(project.id) as Row).next);
    const id = newId();
    db.prepare("INSERT INTO milestones (id, project_id, name, due_on, position, created_at) VALUES (?, ?, ?, ?, ?, ?)").run(
      id, project.id, name, dueOn, position, Date.now(),
    );
    const today = readDay(undefined)!;
    return c.json(decorateMilestones(String(project.id), who.id, today).find((item) => item.id === id), 201);
  });

  app.put("/api/projects/:id/milestones/order", async (c) => {
    const who = actor(c);
    const project = ownedTaskProject(c.req.param("id"), who.id);
    if (!project) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    const ids = Array.isArray(body?.ids) ? body.ids.filter((id): id is string => typeof id === "string") : null;
    if (!ids) return c.json({ error: "Milestone order is invalid." }, 400);
    const rows = db.prepare("SELECT id FROM milestones WHERE project_id = ?").all(project.id) as Row[];
    const have = new Set(rows.map((row) => String(row.id)));
    if (ids.length !== have.size || new Set(ids).size !== ids.length || ids.some((id) => !have.has(id))) {
      return c.json({ error: "Milestone order is invalid." }, 400);
    }
    const update = db.prepare("UPDATE milestones SET position = ? WHERE id = ?");
    db.exec("BEGIN");
    try {
      ids.forEach((id, index) => update.run(index, id));
      db.exec("COMMIT");
    } catch (error) {
      db.exec("ROLLBACK");
      throw error;
    }
    return c.json(decorateMilestones(String(project.id), who.id, readDay(undefined)!));
  });

  app.patch("/api/milestones/:id", async (c) => {
    const who = actor(c);
    const existing = visibleMilestone(c.req.param("id"), who.id);
    if (!existing || String(existing.owner_id) !== who.id) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    const name = body && "name" in body ? cleanText(body.name, 80) : String(existing.name);
    if (!name) return c.json({ error: "Name is required." }, 400);
    let dueOn = existing.due_on == null || existing.due_on === "" ? null : String(existing.due_on);
    if (body && "dueOn" in body) {
      if (body.dueOn == null || body.dueOn === "") dueOn = null;
      else if (typeof body.dueOn !== "string" || !isDate(body.dueOn)) return c.json({ error: "Date is invalid." }, 400);
      else dueOn = body.dueOn;
    }
    const taken = db.prepare("SELECT 1 AS ok FROM milestones WHERE project_id = ? AND name = ? COLLATE NOCASE AND id != ?").get(existing.project_id, name, existing.id);
    if (taken) return c.json({ error: "That milestone already exists." }, 400);
    db.prepare("UPDATE milestones SET name = ?, due_on = ? WHERE id = ?").run(name, dueOn, existing.id);
    return c.json(decorateMilestones(String(existing.project_id), who.id, readDay(undefined)!).find((item) => item.id === existing.id));
  });

  app.delete("/api/milestones/:id", (c) => {
    const who = actor(c);
    const existing = visibleMilestone(c.req.param("id"), who.id);
    if (!existing || String(existing.owner_id) !== who.id) return c.json({ error: "Not found." }, 404);
    db.prepare("DELETE FROM milestones WHERE id = ?").run(existing.id);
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

  function clientUuid(value: unknown): string | null {
    if (typeof value !== "string") return null;
    return /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(value) ? value : null;
  }

  function assigneeAllowed(projectId: string | null, actorId: string, assigneeId: string): boolean {
    if (!db.prepare("SELECT id FROM users WHERE id = ?").get(assigneeId)) return false;
    if (assigneeId === actorId) return true;
    if (!projectId) return false;
    const project = db.prepare("SELECT owner_id FROM projects WHERE id = ?").get(projectId) as Row | undefined;
    if (!project) return false;
    if (String(project.owner_id) === assigneeId) return true;
    return Boolean(db.prepare("SELECT 1 AS ok FROM group_shares WHERE project_id = ? AND user_id = ?").get(projectId, assigneeId));
  }

  function loadPeople(ids: Set<string>): Map<string, Row> {
    const people = new Map<string, Row>();
    const list = [...ids].filter(Boolean);
    if (!list.length) return people;
    for (const person of db.prepare(`SELECT id, username, display_name, avatar IS NOT NULL AS has_avatar FROM users WHERE id IN (${list.map(() => "?").join(",")})`).all(...list) as Row[]) {
      people.set(String(person.id), person);
    }
    return people;
  }

  function personName(person: Row): string {
    const display = person.display_name == null || person.display_name === "" ? null : String(person.display_name);
    return display ?? String(person.username);
  }

  function decorateTasks(rows: Row[], userId: string): Task[] {
    const tasks = rows.map(mapTask);
    if (tasks.length === 0) return tasks;
    const ids = tasks.map((task) => task.id);
    const marks = db
      .prepare(`SELECT task_id, user_id FROM task_marks WHERE task_id IN (${ids.map(() => "?").join(",")})`)
      .all(...ids) as Row[];
    const projectIds = [...new Set(rows.map((row) => (row.project_id == null ? "" : String(row.project_id))).filter(Boolean))];
    const groupShares = projectIds.length
      ? (db.prepare(`SELECT project_id, user_id FROM group_shares WHERE project_id IN (${projectIds.map(() => "?").join(",")})`).all(...projectIds) as Row[])
      : [];
    const marksByTask = Map.groupBy(marks, (mark) => String(mark.task_id));
    const sharesByProject = Map.groupBy(groupShares, (share) => String(share.project_id));
    const wanted = new Set<string>();
    for (const row of rows) {
      if (row.owner_id) wanted.add(String(row.owner_id));
      if (row.project_owner_id) wanted.add(String(row.project_owner_id));
    }
    for (const share of groupShares) wanted.add(String(share.user_id));
    const people = loadPeople(wanted);
    return tasks.map((task, index) => {
      const row = rows[index];
      const owner = row.owner_id == null ? "" : String(row.owner_id);
      const memberIds = new Set<string>();
      if (owner) memberIds.add(owner);
      if (row.project_owner_id) memberIds.add(String(row.project_owner_id));
      for (const share of sharesByProject.get(String(row.project_id)) ?? []) memberIds.add(String(share.user_id));
      if (memberIds.size === 0) memberIds.add(userId);
      const marked = new Set(
        (marksByTask.get(task.id) ?? []).map((mark) => String(mark.user_id)),
      );
      const mine = marked.has(userId);
      const any = marked.size > 0 || (task.doneWhen === "anyone" && task.done && marked.size === 0);
      const all = [...memberIds].every((id) => marked.has(id));
      const partners: HabitPartner[] = [...memberIds]
        .filter((id) => id !== userId)
        .flatMap((id) => {
          const person = people.get(id);
          if (!person) return [];
          return [{ id, username: String(person.username), name: personName(person), doneToday: marked.has(id), streak: 0 }];
        });
      return {
        ...task,
        done: rollupDone(task.doneWhen, mine, any, memberIds.size > 0 && all),
        checkedByMe: mine || (task.doneWhen === "anyone" && task.done && marked.size === 0),
        partners,
      };
    });
  }

  function withSubtasks(tasks: Task[], userId: string): Task[] {
    if (tasks.length === 0) return tasks;
    const ids = tasks.map((task) => task.id);
    const rows = db
      .prepare(`${TASK_SELECT} WHERE t.parent_id IN (${ids.map(() => "?").join(",")}) ORDER BY t.position, t.created_at, t.rowid`)
      .all(...ids) as Row[];
    const children = decorateTasks(rows, userId);
    const grouped = new Map<string, Task[]>();
    rows.forEach((row, index) => {
      const parent = String(row.parent_id);
      const list = grouped.get(parent) ?? [];
      list.push(children[index]);
      grouped.set(parent, list);
    });
    return tasks.map((task) => ({ ...task, subtasks: grouped.get(task.id) ?? [] }));
  }

  function taskById(id: string, userId: string): Task | null {
    const see = seeTask("t", userId);
    const row = db.prepare(`${TASK_SELECT} WHERE t.id = ? AND ${see.sql}`).get(id, ...see.params) as Row | undefined;
    if (!row) return null;
    const [task] = decorateTasks([row], userId);
    return row.parent_id == null ? withSubtasks([task], userId)[0] : task;
  }

  function decorateHabits(rows: Row[], day: string, userId: string, calendar = false): Habit[] {
    const habits = rows.map(mapHabit);
    if (habits.length === 0) return habits;
    const ids = habits.map((habit) => habit.id);
    const marks = db
      .prepare(`SELECT habit_id, day, user_id, count FROM habit_marks WHERE habit_id IN (${ids.map(() => "?").join(",")})`)
      .all(...ids) as Row[];
    const projectIds = [...new Set(rows.map((row) => (row.project_id == null ? "" : String(row.project_id))).filter(Boolean))];
    const habitShares = db
      .prepare(`SELECT habit_id, user_id FROM habit_shares WHERE habit_id IN (${ids.map(() => "?").join(",")})`)
      .all(...ids) as Row[];
    const exclusions = db
      .prepare(`SELECT habit_id, user_id FROM habit_share_exclusions WHERE habit_id IN (${ids.map(() => "?").join(",")})`)
      .all(...ids) as Row[];
    const groupShares = projectIds.length
      ? (db.prepare(`SELECT project_id, user_id FROM group_shares WHERE project_id IN (${projectIds.map(() => "?").join(",")})`).all(...projectIds) as Row[])
      : [];
    const marksByHabit = Map.groupBy(marks, (mark) => String(mark.habit_id));
    const sharesByHabit = Map.groupBy(habitShares, (share) => String(share.habit_id));
    const exclusionsByHabit = Map.groupBy(exclusions, (row) => String(row.habit_id));
    const sharesByProject = Map.groupBy(groupShares, (share) => String(share.project_id));
    const wanted = new Set<string>();
    for (const row of rows) {
      if (row.owner_id) wanted.add(String(row.owner_id));
      if (row.project_owner_id) wanted.add(String(row.project_owner_id));
    }
    for (const share of habitShares) wanted.add(String(share.user_id));
    for (const share of groupShares) wanted.add(String(share.user_id));
    const people = loadPeople(wanted);
    return habits.map((habit, index) => {
      const row = rows[index];
      const owner = row.owner_id == null ? "" : String(row.owner_id);
      const projectOwner = row.project_owner_id == null ? "" : String(row.project_owner_id);
      const habitMarks = marksByHabit.get(habit.id) ?? [];
      const marksByUser = Map.groupBy(habitMarks, (mark) => String(mark.user_id));
      const daysFor = (id: string) => (marksByUser.get(id) ?? []).filter((mark) => Number(mark.count) >= habitTarget(habit.repeat)).map((mark) => String(mark.day));
      const direct = new Set((sharesByHabit.get(habit.id) ?? []).map((share) => String(share.user_id)));
      const group = new Set((sharesByProject.get(String(row.project_id)) ?? []).map((share) => String(share.user_id)));
      if (projectOwner) group.add(projectOwner);
      for (const exclusion of exclusionsByHabit.get(habit.id) ?? []) group.delete(String(exclusion.user_id));
      const memberIds = new Set([...direct, ...group]);
      if (owner) memberIds.add(owner);
      if (memberIds.size === 0) memberIds.add(userId);
      const markedToday = new Set(
        habitMarks.filter((mark) => String(mark.day) === day && Number(mark.count) >= habitTarget(habit.repeat) && memberIds.has(String(mark.user_id))).map((mark) => String(mark.user_id)),
      );
      const progressMarks = habitMarks.filter((mark) => String(mark.day) === day && (habit.doneWhen === "anyone" ? memberIds.has(String(mark.user_id)) : String(mark.user_id) === userId));
      const countToday = Math.min(habitTarget(habit.repeat), Math.max(0, ...progressMarks.map((mark) => Number(mark.count))));
      // The board already loaded the marks. Send one effective count per date,
      // never individual partners' histories or another member's private marks.
      const calendarCounts: Record<string, number> = {};
      if (calendar) {
        const target = habitTarget(habit.repeat);
        const completed = new Map<string, number>();
        for (const mark of habitMarks) {
          const date = String(mark.day);
          const member = String(mark.user_id);
          if (date > day || !memberIds.has(member) || (habit.doneWhen === "each" && member !== userId)) continue;
          const count = Math.min(target, Number(mark.count));
          if (habit.doneWhen === "everyone") {
            if (count === target) completed.set(date, (completed.get(date) ?? 0) + 1);
            if (member === userId && count < target) calendarCounts[date] = count;
          } else {
            calendarCounts[date] = Math.max(calendarCounts[date] ?? 0, count);
          }
        }
        for (const [date, count] of completed) if (count === memberIds.size) calendarCounts[date] = target;
      }
      const mineDone = markedToday.has(userId);
      const anyDone = markedToday.size > 0;
      const allDone = [...memberIds].every((id) => markedToday.has(id));
      const partners: HabitPartner[] = [...memberIds]
        .filter((id) => id !== userId)
        .flatMap((id) => {
          const person = people.get(id);
          if (!person) return [];
          return [{
            id,
            username: String(person.username),
            name: personName(person),
            doneToday: markedToday.has(id),
            streak: habitStats(habit.repeat, daysFor(id), day).streak,
            hasAvatar: Number(person.has_avatar) === 1,
            removable: owner === userId && id !== owner,
            viaGroup: group.has(id),
          }];
        });
      return {
        ...habit,
        ...habitStats(habit.repeat, daysFor(userId), day),
        doneToday: rollupDone(habit.doneWhen, mineDone, anyDone, allDone),
        countToday,
        ...(calendar ? { calendarCounts } : {}),
        checkedByMe: mineDone,
        mine: owner === userId,
        partners,
        project: habit.project ? { ...habit.project, mine: projectOwner === userId } : null,
      };
    });
  }

  function habitById(id: string, day: string, userId: string): Habit | null {
    const see = seeHabit("h", userId);
    const row = db.prepare(`${HABIT_SELECT} WHERE h.id = ? AND ${see.sql}`).get(day, userId, id, ...see.params) as Row | undefined;
    return row ? decorateHabits([row], day, userId)[0] : null;
  }

  function syncTaskDone(taskId: string, mode: DoneWhen, memberIds: string[]) {
    const marks = db.prepare("SELECT user_id FROM task_marks WHERE task_id = ?").all(taskId) as Row[];
    const marked = new Set(marks.map((row) => String(row.user_id)));
    const mine = false;
    const any = marked.size > 0;
    const all = memberIds.length > 0 && memberIds.every((id) => marked.has(id));
    const done = mode === "each" ? false : rollupDone(mode, mine, any, all);
    db.prepare("UPDATE tasks SET done = ?, done_at = ?, updated_at = ? WHERE id = ?").run(
      done ? 1 : 0,
      done ? Date.now() : null,
      Date.now(),
      taskId,
    );
  }

  function taskMemberIds(row: Row, userId: string): string[] {
    const owner = row.owner_id == null ? "" : String(row.owner_id);
    const members = new Set<string>();
    if (owner) members.add(owner);
    if (row.project_owner_id) members.add(String(row.project_owner_id));
    if (row.project_id != null) {
      for (const share of db.prepare("SELECT user_id FROM group_shares WHERE project_id = ?").all(String(row.project_id)) as Row[]) {
        members.add(String(share.user_id));
      }
    }
    if (members.size === 0) members.add(userId);
    return [...members];
  }

  function setTaskMark(taskId: string, userId: string, done: boolean) {
    if (done) {
      db.prepare("INSERT INTO task_marks (task_id, user_id, done_at) VALUES (?, ?, ?) ON CONFLICT(task_id, user_id) DO UPDATE SET done_at = excluded.done_at").run(
        taskId,
        userId,
        Date.now(),
      );
    } else {
      db.prepare("DELETE FROM task_marks WHERE task_id = ? AND user_id = ?").run(taskId, userId);
    }
  }

  function projectVisible(id: string, kind: GroupKind, userId: string): boolean {
    const see = seeProject("p", userId);
    return Boolean(db.prepare(`SELECT 1 AS ok FROM projects p WHERE p.id = ? AND p.kind = ? AND ${see.sql}`).get(id, kind, ...see.params));
  }

  function ownedTaskProject(id: string, userId: string): Row | undefined {
    return db.prepare("SELECT id, name, kind, color, icon, position, owner_id FROM projects WHERE id = ? AND owner_id = ? AND kind = 'task'").get(id, userId) as Row | undefined;
  }

  function visibleMilestone(id: string, userId: string): Row | undefined {
    const see = seeProject("p", userId);
    return db.prepare(
      `SELECT m.id, m.project_id, m.name, m.due_on, m.position, p.kind, p.owner_id
       FROM milestones m JOIN projects p ON p.id = m.project_id
       WHERE m.id = ? AND p.kind = 'task' AND ${see.sql}`,
    ).get(id, ...see.params) as Row | undefined;
  }

  function mapMilestoneRef(row: Row): MilestoneRef {
    return {
      id: String(row.id),
      name: String(row.name),
      dueOn: row.due_on == null || row.due_on === "" ? null : String(row.due_on),
      position: Number(row.position) || 0,
    };
  }

  function taskSettled(row: Row, userId: string): boolean {
    if (Number(row.wont_do) === 1) return true;
    const mode = normalizeDoneWhen(row.done_when, "anyone") ?? "anyone";
    if (mode === "each") {
      return Boolean(db.prepare("SELECT 1 AS ok FROM task_marks WHERE task_id = ? AND user_id = ?").get(String(row.id), userId));
    }
    return Number(row.done) === 1;
  }

  function decorateMilestones(projectId: string, userId: string, today: string): Milestone[] {
    const rows = db.prepare("SELECT id, project_id, name, due_on, position FROM milestones WHERE project_id = ? ORDER BY position, name COLLATE NOCASE").all(projectId) as Row[];
    const tasks = db.prepare("SELECT id, milestone_id, done, wont_do, done_when FROM tasks WHERE project_id = ? AND parent_id IS NULL AND milestone_id IS NOT NULL").all(projectId) as Row[];
    const byMilestone = Map.groupBy(tasks, (task) => String(task.milestone_id));
    const drafted = rows.map((row) => {
      const items = byMilestone.get(String(row.id)) ?? [];
      const done = items.filter((task) => taskSettled(task, userId)).length;
      const total = items.length;
      const complete = total > 0 && done === total;
      const dueOn = row.due_on == null || row.due_on === "" ? null : String(row.due_on);
      return {
        ...mapMilestoneRef(row),
        projectId,
        complete,
        current: false,
        behind: !complete && dueOn != null && dueOn < today,
        open: total - done,
        done,
        total,
      };
    });
    const current = drafted.find((item) => !item.complete);
    return drafted.map((item) => ({ ...item, current: current?.id === item.id }));
  }

  function listVisibleMilestones(userId: string, today: string): Milestone[] {
    const see = seeProject("p", userId);
    const projects = db.prepare(`SELECT p.id FROM projects p WHERE p.kind = 'task' AND ${see.sql} ORDER BY p.position, p.name COLLATE NOCASE`).all(...see.params) as Row[];
    return projects.flatMap((project) => decorateMilestones(String(project.id), userId, today));
  }

  function resolvePlacement(
    userId: string,
    projectId: string | null,
    milestoneId: string | null,
  ): { projectId: string | null; milestoneId: string | null } | { error: string } {
    if (milestoneId) {
      const milestone = visibleMilestone(milestoneId, userId);
      if (!milestone) return { error: "Milestone was not found." };
      return { projectId: String(milestone.project_id), milestoneId };
    }
    if (projectId && !projectVisible(projectId, "task", userId)) return { error: "Project was not found." };
    return { projectId, milestoneId: null };
  }

  function syncChildPlacement(parentId: string, projectId: string | null, milestoneId: string | null) {
    db.prepare("UPDATE tasks SET project_id = ?, milestone_id = ? WHERE parent_id = ?").run(projectId, milestoneId, parentId);
  }

  function categoryExists(id: string): boolean {
    return Boolean(db.prepare("SELECT 1 AS ok FROM categories WHERE id = ?").get(id));
  }

  function listTasks(userId: string, today: string, status: string, when = "any", projectId?: string, categoryId?: string) {
    const where =
      status === "wontdo"
        ? ["t.wont_do = 1"]
        : status === "deferred"
          ? ["t.wont_do = 0 AND t.start_on > ?"]
          : status === "done"
            ? [
                `t.wont_do = 0 AND (
                  (ifnull(t.done_when, 'anyone') != 'each' AND t.done = 1)
                  OR (ifnull(t.done_when, 'anyone') = 'each' AND EXISTS (SELECT 1 FROM task_marks tm WHERE tm.task_id = t.id AND tm.user_id = ?))
                )`,
              ]
            : [
                `t.wont_do = 0 AND (t.start_on IS NULL OR t.start_on <= ?) AND (
                  (ifnull(t.done_when, 'anyone') != 'each' AND t.done = 0)
                  OR (ifnull(t.done_when, 'anyone') = 'each' AND NOT EXISTS (SELECT 1 FROM task_marks tm WHERE tm.task_id = t.id AND tm.user_id = ?))
                )`,
              ];
    const params: Array<string | number> =
      status === "deferred" ? [today] : status === "done" ? [userId] : status === "open" ? [today, userId] : [];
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
    where.push("t.parent_id IS NULL");
    const see = seeTask("t", userId);
    where.push(see.sql);
    params.push(...see.params);
    params.push(today);
    const rows = db
      .prepare(
        `${TASK_SELECT} WHERE ${where.join(" AND ")}
         ORDER BY CASE WHEN t.due_on IS NULL THEN 2 WHEN t.due_on < ? THEN 0 ELSE 1 END,
                  t.due_on, t.position, t.priority DESC, t.title COLLATE NOCASE`,
      )
      .all(...params) as Row[];
    return withSubtasks(decorateTasks(rows, userId), userId);
  }

  app.get("/api/tasks", (c) => {
    const who = actor(c);
    const today = readDay(c.req.query("today"));
    if (!today) return c.json({ error: "Date is invalid." }, 400);
    const status = c.req.query("status") ?? "open";
    const when = c.req.query("when") ?? "any";
    if (status !== "open" && status !== "done" && status !== "wontdo" && status !== "deferred") return c.json({ error: "Status is invalid." }, 400);
    if (when !== "any" && when !== "today" && when !== "overdue") return c.json({ error: "Filter is invalid." }, 400);
    return c.json(listTasks(who.id, today, status, when, c.req.query("projectId"), c.req.query("categoryId")));
  });

  app.get("/api/export", (c) => {
    const who = actor(c);
    const taskSee = seeTask("t", who.id);
    const habitSee = seeHabit("habits", who.id);
    const projects = db
      .prepare("SELECT * FROM projects WHERE owner_id = ? OR id IN (SELECT project_id FROM group_shares WHERE user_id = ?)")
      .all(who.id, who.id) as Row[];
    const projectIds = projects.map((row) => String(row.id));
    const milestones = projectIds.length
      ? (db.prepare(`SELECT * FROM milestones WHERE project_id IN (${projectIds.map(() => "?").join(",")}) ORDER BY position, created_at`).all(...projectIds) as Row[])
      : [];
    const tasks = db.prepare(`SELECT t.* FROM tasks t WHERE ${taskSee.sql} ORDER BY t.created_at`).all(...taskSee.params) as Row[];
    const habits = db
      .prepare(`SELECT habits.* FROM (${HABIT_SELECT}) habits WHERE ${habitSee.sql} ORDER BY habits.created_at`)
      .all(readDay(undefined)!, who.id, ...habitSee.params) as Row[];
    const habitIds = habits.map((row) => String(row.id));
    const marks = habitIds.length
      ? (db
          .prepare(`SELECT habit_id, day, user_id, count FROM habit_marks WHERE user_id = ? AND habit_id IN (${habitIds.map(() => "?").join(",")})`)
          .all(who.id, ...habitIds) as Row[])
      : [];
    const categories = db.prepare("SELECT * FROM categories").all() as Row[];
    const taskIds = tasks.map((row) => String(row.id));
    const parts: string[] = [];
    const activityParams: string[] = [];
    if (taskIds.length) {
      parts.push(`(task_id IS NOT NULL AND task_id IN (${taskIds.map(() => "?").join(",")}))`);
      activityParams.push(...taskIds);
    }
    if (habitIds.length) {
      parts.push(`(habit_id IS NOT NULL AND habit_id IN (${habitIds.map(() => "?").join(",")}))`);
      activityParams.push(...habitIds);
    }
    const activity = parts.length
      ? (db.prepare(`SELECT * FROM activity_events WHERE ${parts.join(" OR ")} ORDER BY created_at`).all(...activityParams) as Row[])
      : [];
    return c.json({
      version: 1,
      exportedAt: new Date().toISOString(),
      categories,
      projects,
      milestones,
      tasks,
      habits,
      marks,
      activity,
    });
  });

  app.post("/api/import", async (c) => {
    const who = actor(c);
    const body = await readJson(c);
    if (!body) return c.json({ error: "Nothing to import." }, 400);
    const tables: Array<[string, Row[], boolean]> = [
      ["categories", Array.isArray(body.categories) ? (body.categories as Row[]) : [], false],
      ["projects", Array.isArray(body.projects) ? (body.projects as Row[]) : [], true],
      ["milestones", Array.isArray(body.milestones) ? (body.milestones as Row[]) : [], false],
      ["tasks", Array.isArray(body.tasks) ? (body.tasks as Row[]) : [], true],
      ["habits", Array.isArray(body.habits) ? (body.habits as Row[]) : [], true],
      ["habit_marks", Array.isArray(body.marks) ? (body.marks as Row[]) : [], false],
      ["activity_events", Array.isArray(body.activity) ? (body.activity as Row[]) : [], false],
    ];
    let imported = 0;
    try {
      db.exec("BEGIN");
      for (const [table, rows, owned] of tables) {
        if (rows.length === 0) continue;
        const columns = (db.prepare(`PRAGMA table_info(${table})`).all() as Array<{ name: string }>).map((column) => column.name);
        const usable = rows
          .map((row) => {
            const next: Row = {};
            for (const column of columns) {
              if (!(column in row)) continue;
              next[column] = row[column];
              if (owned && column === "owner_id") next[column] = who.id;
            }
            return next;
          })
          .filter((row) => table === "habit_marks" ? row.habit_id != null && row.day != null : row.id != null);
        if (table === "habit_marks") {
          for (const row of usable) {
            row.user_id = who.id;
            if (row.count == null) row.count = 1;
          }
        }
        if (table === "activity_events") {
          for (const row of usable) {
            if (!row.actor_id) row.actor_id = who.id;
          }
        }
        if (usable.length === 0) continue;
        const names = columns.filter((column) => usable.some((row) => column in row));
        const statement = db.prepare(`INSERT OR REPLACE INTO ${table} (${names.join(", ")}) VALUES (${names.map(() => "?").join(", ")})`);
        for (const row of usable) {
          statement.run(...names.map((column) => (row[column] === undefined ? null : row[column]) as string | number | null));
          imported += 1;
        }
      }
      db.exec("COMMIT");
    } catch (error) {
      db.exec("ROLLBACK");
      return c.json({ error: "That file could not be imported." }, 400);
    }
    return c.json({ imported });
  });

  app.get("/api/stats", (c) => {
    const who = actor(c);
    const today = readDay(c.req.query("today"));
    if (!today) return c.json({ error: "Date is invalid." }, 400);
    const period = c.req.query("period") ?? "month";
    if (!["week", "month", "all"].includes(period)) return c.json({ error: "Period is invalid." }, 400);
    const see = seeTask("t", who.id);
    // A check-off belongs to its actor, even when Everyone is still waiting.
    // Legacy completed tasks without marks belong to their owner.
    const doneRows = db.prepare(`
      SELECT date(COALESCE(tm.done_at, t.done_at) / 1000, 'unixepoch') AS day, COUNT(*) AS count
      FROM tasks t LEFT JOIN task_marks tm ON tm.task_id = t.id AND tm.user_id = ?
      WHERE ${see.sql} AND (tm.done_at IS NOT NULL OR
        (t.owner_id = ? AND t.done = 1 AND t.done_at IS NOT NULL AND NOT EXISTS (SELECT 1 FROM task_marks other WHERE other.task_id = t.id)))
      GROUP BY day ORDER BY day
    `).all(who.id, ...see.params, who.id) as Row[];
    const firstHabit = db.prepare("SELECT MIN(day) AS day FROM habit_marks WHERE user_id = ? AND day <= ?").get(who.id, today) as Row;
    const first = [String(firstHabit.day ?? today), ...doneRows.map((row) => String(row.day)).filter((day) => day <= today)].sort()[0] ?? today;
    const since = period === "all" ? first < addDays(today, -29) ? first : addDays(today, -29) : addDays(today, -29);
    const days: Array<{ day: string; count: number }> = [];
    const counts = new Map(doneRows.map((row) => [String(row.day), Number(row.count) || 0]));
    for (let day = since; day <= today; day = addDays(day, 1)) days.push({ day, count: counts.get(day) ?? 0 });
    const open = db
      .prepare(`SELECT COUNT(*) AS count FROM tasks t WHERE t.done = 0 AND t.wont_do = 0 AND ${see.sql}`)
      .get(...see.params) as Row;
    const overdue = db
      .prepare(
        `SELECT COUNT(*) AS count FROM tasks t WHERE t.done = 0 AND t.wont_do = 0 AND t.due_on IS NOT NULL AND t.due_on < ? AND ${see.sql}`,
      )
      .get(today, ...see.params) as Row;
    const habitSee = seeHabit("habits", who.id);
    const habitRows = db
      .prepare(`SELECT * FROM (${HABIT_SELECT}) habits WHERE ${habitSee.sql} ORDER BY position, title COLLATE NOCASE`)
      .all(today, who.id, ...habitSee.params) as Row[];
    const weekStart = addDays(today, -83);
    const habits = habitRows.map((row) => {
      const habit = mapHabit(row);
      const marks = db.prepare("SELECT day, count FROM habit_marks WHERE habit_id = ? AND user_id = ? AND day <= ? ORDER BY day")
        .all(habit.id, who.id, today) as Row[];
      const allDays = marks.filter((mark) => Number(mark.count) >= habitTarget(habit.repeat)).map((mark) => String(mark.day));
      return {
        id: habit.id, title: habit.title, archived: habit.archived,
        ...habitStats(habit.repeat, allDays, today),
        days: allDays.filter((day) => day >= (period === "all" ? since : weekStart)),
      };
    });
    return c.json({
      today,
      period,
      days,
      open: Number(open.count) || 0,
      overdue: Number(overdue.count) || 0,
      habits,
    });
  });

  app.get("/api/search", (c) => {
    const who = actor(c);
    const q = (c.req.query("q") ?? "").trim();
    if (q.length < 2) return c.json({ tasks: [], habits: [] });
    const needle = `%${q.replace(/[\\%_]/g, (m) => `\\${m}`)}%`;
    const today = readDay(undefined)!;
    const taskSee = seeTask("t", who.id);
    const taskRows = db
      .prepare(
        `${TASK_SELECT}
         WHERE (t.title LIKE ? ESCAPE '\\' OR ifnull(t.notes, '') LIKE ? ESCAPE '\\')
           AND ${taskSee.sql}
         ORDER BY t.done, t.wont_do, t.updated_at DESC
         LIMIT 30`,
      )
      .all(needle, needle, ...taskSee.params) as Row[];
    const habitSee = seeHabit("habits", who.id);
    const habitRows = db
      .prepare(
        `SELECT * FROM (${HABIT_SELECT}) habits
         WHERE (title LIKE ? ESCAPE '\\' OR ifnull(notes, '') LIKE ? ESCAPE '\\') AND ${habitSee.sql}
         ORDER BY archived, position, title COLLATE NOCASE
         LIMIT 20`,
      )
      .all(today, who.id, needle, needle, ...habitSee.params) as Row[];
    return c.json({
      tasks: withSubtasks(decorateTasks(taskRows, who.id), who.id),
      habits: decorateHabits(habitRows, today, who.id),
    });
  });

  app.get("/api/activity", (c) => {
    const who = actor(c);
    const limitRaw = Number(c.req.query("limit") ?? 40);
    const limit = Number.isFinite(limitRaw) ? Math.min(Math.max(Math.floor(limitRaw), 1), 100) : 40;
    const beforeRaw = c.req.query("before");
    const before = beforeRaw == null || beforeRaw === "" ? null : Number(beforeRaw);
    if (before != null && !Number.isFinite(before)) return c.json({ error: "Cursor is invalid." }, 400);
    const taskSee = seeTask("t", who.id);
    const habitSee = seeHabit("h", who.id);
    const params: Array<string | number> = [...taskSee.params, ...habitSee.params];
    let where = `((e.task_id IS NOT NULL AND EXISTS (SELECT 1 FROM tasks t WHERE t.id = e.task_id AND ${taskSee.sql}))
      OR (e.habit_id IS NOT NULL AND EXISTS (SELECT 1 FROM habits h WHERE h.id = e.habit_id AND ${habitSee.sql})))`;
    if (before != null) {
      where += " AND e.created_at < ?";
      params.push(before);
    }
    params.push(limit);
    const rows = db
      .prepare(
        `SELECT e.*,
                u.username AS actor_username,
                u.display_name AS actor_display,
                COALESCE(t.title, h.title) AS item_title
         FROM activity_events e
         LEFT JOIN users u ON u.id = e.actor_id
         LEFT JOIN tasks t ON t.id = e.task_id
         LEFT JOIN habits h ON h.id = e.habit_id
         WHERE ${where}
         ORDER BY e.created_at DESC
         LIMIT ?`,
      )
      .all(...params) as Row[];
    return c.json(rows.map((row) => mapActivity(row, who.id)));
  });

  app.post("/api/activity", async (c) => {
    const who = actor(c);
    const body = await readJson(c);
    const note = cleanText(body?.body, 500);
    if (!note) return c.json({ error: "Write a short note." }, 400);
    const taskId = typeof body?.taskId === "string" ? body.taskId : null;
    const habitId = typeof body?.habitId === "string" ? body.habitId : null;
    if ((taskId == null) === (habitId == null)) return c.json({ error: "Pick a task or a habit." }, 400);
    if (taskId) {
      const task = taskById(taskId, who.id);
      if (!task) return c.json({ error: "Not found." }, 404);
      recordActivity({ kind: "note", actorId: who.id, taskId, projectId: task.project?.id ?? null, body: note });
    } else {
      const today = readDay(undefined)!;
      const habit = habitById(habitId!, today, who.id);
      if (!habit) return c.json({ error: "Not found." }, 404);
      recordActivity({ kind: "note", actorId: who.id, habitId, projectId: habit.project?.id ?? null, body: note });
    }
    const row = db
      .prepare(
        `SELECT e.*,
                u.username AS actor_username,
                u.display_name AS actor_display,
                COALESCE(t.title, h.title) AS item_title
         FROM activity_events e
         LEFT JOIN users u ON u.id = e.actor_id
         LEFT JOIN tasks t ON t.id = e.task_id
         LEFT JOIN habits h ON h.id = e.habit_id
         WHERE e.actor_id = ? AND e.kind = 'note'
         ORDER BY e.created_at DESC
         LIMIT 1`,
      )
      .get(who.id) as Row;
    return c.json(mapActivity(row, who.id), 201);
  });

  app.get("/api/activity/item", (c) => {
    const who = actor(c);
    const taskId = c.req.query("taskId");
    const habitId = c.req.query("habitId");
    if ((taskId == null || taskId === "") === (habitId == null || habitId === "")) {
      return c.json({ error: "Pick a task or a habit." }, 400);
    }
    if (taskId) {
      if (!taskById(taskId, who.id)) return c.json({ error: "Not found." }, 404);
    } else {
      const today = readDay(undefined)!;
      if (!habitById(habitId!, today, who.id)) return c.json({ error: "Not found." }, 404);
    }
    const rows = db
      .prepare(
        `SELECT e.*,
                u.username AS actor_username,
                u.display_name AS actor_display,
                COALESCE(t.title, h.title) AS item_title
         FROM activity_events e
         LEFT JOIN users u ON u.id = e.actor_id
         LEFT JOIN tasks t ON t.id = e.task_id
         LEFT JOIN habits h ON h.id = e.habit_id
         WHERE ${taskId ? "e.task_id = ?" : "e.habit_id = ?"}
         ORDER BY e.created_at DESC
         LIMIT 12`,
      )
      .all(taskId || habitId) as Row[];
    return c.json(rows.map((row) => mapActivity(row, who.id)));
  });

  app.post("/api/tasks", async (c) => {
    const who = actor(c);
    const body = await readJson(c);
    const title = cleanText(body?.title, 200);
    if (!title) return c.json({ error: "Title is required." }, 400);
    let projectId: string | null = null;
    if (body && "projectId" in body && body.projectId != null) {
      if (typeof body.projectId !== "string" || !projectVisible(body.projectId, "task", who.id)) {
        return c.json({ error: "Project was not found." }, 400);
      }
      projectId = body.projectId;
    }
    let milestoneId: string | null = null;
    if (body && "milestoneId" in body && body.milestoneId != null && body.milestoneId !== "") {
      if (typeof body.milestoneId !== "string") return c.json({ error: "Milestone was not found." }, 400);
      milestoneId = body.milestoneId;
    }
    const placed = resolvePlacement(who.id, projectId, milestoneId);
    if ("error" in placed) return c.json({ error: placed.error }, 400);
    projectId = placed.projectId;
    milestoneId = placed.milestoneId;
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
    let startOn: string | null = null;
    if (body && "startOn" in body && body.startOn != null) {
      if (typeof body.startOn !== "string" || !isDate(body.startOn)) return c.json({ error: "Start date is invalid." }, 400);
      startOn = body.startOn;
    }
    const priority = readPriority(body, 0);
    if (priority == null) return c.json({ error: "Priority is invalid." }, 400);
    const notes = readNotes(body, null);
    if (notes === false) return c.json({ error: "Description is invalid." }, 400);
    const repeat = readRepeat(body, null);
    if (repeat === false) return c.json({ error: "Repeat is invalid." }, 400);
    const reminder = readReminder(body, null, null);
    if (reminder === false) return c.json({ error: "Reminder is invalid." }, 400);
    let parentId: string | null = null;
    if (body && body.parentId != null) {
      if (typeof body.parentId !== "string" || !taskById(body.parentId, who.id)) return c.json({ error: "Task was not found." }, 400);
      const parent = db.prepare("SELECT parent_id, project_id, milestone_id FROM tasks WHERE id = ?").get(body.parentId) as Row;
      if (parent.parent_id != null) return c.json({ error: "Subtasks stay on one level." }, 400);
      parentId = body.parentId;
      projectId = parent.project_id == null ? null : String(parent.project_id);
      milestoneId = parent.milestone_id == null ? null : String(parent.milestone_id);
    }
    let assigneeId: string | null = null;
    if (body && "assigneeId" in body && body.assigneeId != null) {
      if (typeof body.assigneeId !== "string" || !assigneeAllowed(projectId, who.id, body.assigneeId)) {
        return c.json({ error: "That person is not on this list." }, 400);
      }
      assigneeId = body.assigneeId;
    }
    const supplied = clientUuid(body?.id);
    if (supplied) {
      const existing = taskById(supplied, who.id);
      if (existing) return c.json(existing);
      if (db.prepare("SELECT 1 AS ok FROM tasks WHERE id = ?").get(supplied)) return c.json({ error: "That task already exists." }, 409);
    }
    const doneWhen = normalizeDoneWhen(body?.doneWhen, "anyone");
    if (!doneWhen) return c.json({ error: "Done when is invalid." }, 400);
    const id = supplied ?? newId();
    const now = Date.now();
    const position = Number((db.prepare("SELECT COALESCE(MAX(position), -1) + 1 AS next FROM tasks WHERE parent_id IS ?").get(parentId) as Row).next);
    db.prepare(
      "INSERT INTO tasks (id, project_id, milestone_id, category_id, title, due_on, start_on, done, done_when, priority, notes, repeat, remind_at, remind_early, owner_id, parent_id, assignee_id, position, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
    ).run(id, projectId, milestoneId, categoryId, title, dueOn, startOn, doneWhen, priority, notes, repeat, reminder.at, reminder.early, who.id, parentId, assigneeId, position, now, now);
    if (!parentId) {
      recordActivity({ kind: "created", actorId: who.id, taskId: id, projectId });
      if (assigneeId) recordActivity({ kind: "assigned", actorId: who.id, taskId: id, projectId });
    }
    return c.json(taskById(id, who.id), 201);
  });

  app.put("/api/tasks/order", async (c) => {
    const body = await readJson(c);
    const ids = Array.isArray(body?.ids) ? body.ids.filter((id): id is string => typeof id === "string") : null;
    if (!ids) return c.json({ error: "Task order is invalid." }, 400);
    const who = actor(c);
    const see = seeTask("t", who.id);
    const rows = db
      .prepare(`SELECT id FROM tasks t WHERE t.done = 0 AND t.parent_id IS NULL AND ${see.sql}`)
      .all(...see.params) as Row[];
    const have = new Set(rows.map((row) => String(row.id)));
    if (ids.length !== have.size || new Set(ids).size !== ids.length || ids.some((id) => !have.has(id))) {
      return c.json({ error: "Task order is invalid." }, 400);
    }
    const update = db.prepare("UPDATE tasks SET position = ? WHERE id = ?");
    db.exec("BEGIN");
    try {
      ids.forEach((id, index) => update.run(index, id));
      db.exec("COMMIT");
    } catch (error) {
      db.exec("ROLLBACK");
      throw error;
    }
    const listedSee = seeTask("t", who.id);
    const listed = db
      .prepare(
        `${TASK_SELECT} WHERE t.done = 0 AND t.parent_id IS NULL AND ${listedSee.sql}
         ORDER BY t.position, t.title COLLATE NOCASE`,
      )
      .all(...listedSee.params) as Row[];
    return c.json(withSubtasks(decorateTasks(listed, who.id), who.id));
  });

  app.put("/api/tasks/:id/subtasks/order", async (c) => {
    const body = await readJson(c);
    const input: unknown[] | null = Array.isArray(body?.ids) ? body.ids : null;
    if (!input || !input.every((id): id is string => typeof id === "string") || new Set(input).size !== input.length) {
      return c.json({ error: "Subtask order is invalid." }, 400);
    }
    const who = actor(c);
    const parent = taskById(c.req.param("id"), who.id);
    if (!parent) return c.json({ error: "Not found." }, 404);
    const siblings = parent.subtasks.map((task) => task.id);
    const moved = new Set(input);
    if (input.some((id) => !siblings.includes(id))) {
      return c.json({ error: "Subtask order is invalid." }, 400);
    }
    const order = [...input].reverse();
    const update = db.prepare("UPDATE tasks SET position = ? WHERE parent_id = ? AND id = ?");
    db.exec("BEGIN");
    try {
      siblings.forEach((id, index) => update.run(index, parent.id, moved.has(id) ? order.pop()! : id));
      db.exec("COMMIT");
    } catch (error) {
      db.exec("ROLLBACK");
      throw error;
    }
    return c.json(taskById(parent.id, who.id));
  });

  app.patch("/api/tasks/:id", async (c) => {
    const who = actor(c);
    const current = taskById(c.req.param("id"), who.id);
    if (!current) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    if (!body) return c.json({ error: "Title is required." }, 400);
    let title = current.title;
    let projectId = current.project?.id ?? null;
    let milestoneId = current.milestone?.id ?? null;
    let categoryId = current.category?.id ?? null;
    let dueOn = current.dueOn;
    let startOn = current.startOn;
    let done = current.done;
    let doneWhen = current.doneWhen;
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
      else if (typeof body.projectId !== "string" || !projectVisible(body.projectId, "task", who.id)) {
        return c.json({ error: "Project was not found." }, 400);
      } else projectId = body.projectId;
      if (milestoneId) {
        const milestone = visibleMilestone(milestoneId, who.id);
        if (!milestone || String(milestone.project_id) !== projectId) milestoneId = null;
      }
    }
    if ("milestoneId" in body) {
      if (body.milestoneId == null || body.milestoneId === "") milestoneId = null;
      else if (typeof body.milestoneId !== "string") return c.json({ error: "Milestone was not found." }, 400);
      else {
        const placed = resolvePlacement(who.id, projectId, body.milestoneId);
        if ("error" in placed) return c.json({ error: placed.error }, 400);
        projectId = placed.projectId;
        milestoneId = placed.milestoneId;
      }
    }
    if (!projectId) milestoneId = null;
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
    if ("startOn" in body) {
      if (body.startOn == null || body.startOn === "") startOn = null;
      else if (typeof body.startOn !== "string" || !isDate(body.startOn)) return c.json({ error: "Start date is invalid." }, 400);
      else startOn = body.startOn;
    }
    if ("doneWhen" in body) {
      const next = normalizeDoneWhen(body.doneWhen, doneWhen);
      if (!next) return c.json({ error: "Done when is invalid." }, 400);
      doneWhen = next;
    }
    if ("done" in body) done = Boolean(body.done);
    const previousDoneAt = (db.prepare("SELECT done_at FROM tasks WHERE id = ?").get(current.id) as Row | undefined)?.done_at ?? null;
    const doneAt = done ? (previousDoneAt ?? Date.now()) : null;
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
    let assigneeId = db.prepare("SELECT assignee_id FROM tasks WHERE id = ?").get(current.id) as Row;
    const previousAssignee = assigneeId.assignee_id == null ? null : String(assigneeId.assignee_id);
    let nextAssignee = previousAssignee;
    if (body && "assigneeId" in body) {
      if (body.assigneeId == null || body.assigneeId === "") nextAssignee = null;
      else if (typeof body.assigneeId !== "string" || !assigneeAllowed(projectId, who.id, body.assigneeId)) {
        return c.json({ error: "That person is not on this list." }, 400);
      } else nextAssignee = body.assigneeId;
    }
    const nextWontDo = "wontDo" in body ? Boolean(body.wontDo) : current.wontDo;
    if (nextWontDo) done = false;
    db.prepare(
      "UPDATE tasks SET project_id = ?, milestone_id = ?, category_id = ?, title = ?, due_on = ?, start_on = ?, done = ?, wont_do = ?, done_when = ?, priority = ?, notes = ?, repeat = ?, remind_at = ?, remind_early = ?, assignee_id = ?, done_at = ?, updated_at = ? WHERE id = ?",
    ).run(projectId, milestoneId, categoryId, title, dueOn, startOn, done ? 1 : 0, nextWontDo ? 1 : 0, doneWhen, priority, notes, repeat, remindAt, remindEarly, nextAssignee, doneAt, Date.now(), current.id);
    if (current.project?.id !== projectId || (current.milestone?.id ?? null) !== milestoneId) {
      syncChildPlacement(current.id, projectId, milestoneId);
    }
    if ("done" in body) {
      if (done) setTaskMark(current.id, who.id, true);
      else if (doneWhen === "anyone") db.prepare("DELETE FROM task_marks WHERE task_id = ?").run(current.id);
      else setTaskMark(current.id, who.id, false);
      const raw = db.prepare("SELECT owner_id, project_id FROM tasks WHERE id = ?").get(current.id) as Row;
      syncTaskDone(current.id, doneWhen, taskMemberIds(raw, who.id));
    }
    if (done !== current.done) {
      recordActivity({ kind: done ? "done" : "undone", actorId: who.id, taskId: current.id, projectId });
    }
    if (nextWontDo !== current.wontDo) {
      recordActivity({ kind: nextWontDo ? "wont_do" : "restored", actorId: who.id, taskId: current.id, projectId });
    }
    if (nextAssignee !== previousAssignee && nextAssignee != null) {
      recordActivity({ kind: "assigned", actorId: who.id, taskId: current.id, projectId });
    }
    if ("done" in body) publishCompletion("task", current.id);
    return c.json(taskById(current.id, who.id));
  });

  app.post("/api/tasks/:id/toggle", async (c) => {
    const who = actor(c);
    const see = seeTask("t", who.id);
    const raw = db.prepare(`${TASK_SELECT} WHERE t.id = ? AND ${see.sql}`).get(c.req.param("id"), ...see.params) as Row | undefined;
    if (!raw) return c.json({ error: "Not found." }, 404);
    const current = decorateTasks([raw], who.id)[0];
    const body = await readJson(c);
    const day = readDay(typeof body?.today === "string" ? body.today : undefined);
    if (!day) return c.json({ error: "Date is invalid." }, 400);
    const checked = current.doneWhen === "anyone" ? current.done : current.checkedByMe;
    const markingDone = typeof body?.done === "boolean" ? body.done : !checked;
    if (markingDone === checked) return c.json(taskById(current.id, who.id));
    if (markingDone) {
      setTaskMark(current.id, who.id, true);
      db.prepare("UPDATE tasks SET wont_do = 0, updated_at = ? WHERE id = ?").run(Date.now(), current.id);
    } else if (current.doneWhen === "anyone") {
      db.prepare("DELETE FROM task_marks WHERE task_id = ?").run(current.id);
    } else {
      setTaskMark(current.id, who.id, false);
    }
    syncTaskDone(current.id, current.doneWhen, taskMemberIds(raw, who.id));
    recordActivity({
      kind: markingDone ? "done" : "undone",
      actorId: who.id,
      taskId: current.id,
      projectId: current.project?.id ?? null,
    });
    const after = taskById(current.id, who.id);
    if (markingDone && current.repeat && after?.done && current.doneWhen !== "each") {
      const dueOn = nextAfter(current.repeat, current.dueOn ?? day);
      const existing = db
        .prepare(
          "SELECT 1 AS ok FROM tasks WHERE done = 0 AND title = ? AND due_on = ? AND ifnull(repeat, '') = ? AND ifnull(project_id, '') = ?",
        )
        .get(current.title, dueOn, current.repeat, current.project?.id ?? "");
      if (!existing) {
        const now = Date.now();
        const owner = db.prepare("SELECT owner_id FROM tasks WHERE id = ?").get(current.id) as Row;
        db.prepare(
          "INSERT INTO tasks (id, project_id, milestone_id, category_id, title, due_on, start_on, done, done_when, priority, notes, repeat, remind_at, remind_early, owner_id, position, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
        ).run(
          newId(),
          current.project?.id ?? null,
          current.milestone?.id ?? null,
          current.category?.id ?? null,
          current.title,
          dueOn,
          current.startOn ? nextAfter(current.repeat, current.startOn) : null,
          current.doneWhen,
          current.priority,
          current.notes,
          current.repeat,
          current.remindAt,
          current.remindEarly,
          String(owner.owner_id ?? who.id),
          current.position,
          now,
          now,
        );
      }
    }
    publishCompletion("task", current.id);
    return c.json(after);
  });

  app.post("/api/tasks/:id/wont", async (c) => {
    const who = actor(c);
    const current = taskById(c.req.param("id"), who.id);
    if (!current) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    const wontDo = typeof body?.wontDo === "boolean" ? body.wontDo : !current.wontDo;
    if (wontDo === current.wontDo) return c.json(taskById(current.id, who.id));
    db.prepare("UPDATE tasks SET wont_do = ?, done = 0, done_at = NULL, updated_at = ? WHERE id = ?").run(wontDo ? 1 : 0, Date.now(), current.id);
    if (wontDo) db.prepare("DELETE FROM task_marks WHERE task_id = ?").run(current.id);
    recordActivity({
      kind: wontDo ? "wont_do" : "restored",
      actorId: who.id,
      taskId: current.id,
      projectId: current.project?.id ?? null,
    });
    return c.json(taskById(current.id, who.id));
  });

  app.delete("/api/tasks/:id", (c) => {
    const who = actor(c);
    const current = taskById(c.req.param("id"), who.id);
    if (!current) return c.json({ error: "Not found." }, 404);
    db.prepare("DELETE FROM tasks WHERE id = ?").run(current.id);
    return c.body(null, 204);
  });

  function listHabits(userId: string, today: string, archived: boolean, projectId?: string, categoryId?: string, calendar = false) {
    const where = archived ? ["archived = 1"] : ["archived = 0"];
    const params: Array<string | number> = [today, userId];
    if (projectId === "none") where.push("project_id IS NULL");
    else if (projectId) {
      where.push("project_id = ?");
      params.push(projectId);
    }
    if (categoryId) {
      where.push("category_id = ?");
      params.push(categoryId);
    }
    const see = seeHabit("habits", userId);
    where.push(see.sql);
    params.push(...see.params);
    const rows = db
      .prepare(
        `SELECT * FROM (${HABIT_SELECT}) habits WHERE ${where.join(" AND ")} ORDER BY position, title COLLATE NOCASE`,
      )
      .all(...params) as Row[];
    return decorateHabits(rows, today, userId, calendar);
  }

  app.get("/api/habits", (c) => {
    const who = actor(c);
    const today = readDay(c.req.query("today"));
    if (!today) return c.json({ error: "Date is invalid." }, 400);
    const archived = c.req.query("archived") === "1";
    const status = c.req.query("status") ?? "open";
    if (!archived && status !== "open" && status !== "done") return c.json({ error: "Status is invalid." }, 400);
    const habits = listHabits(who.id, today, archived, c.req.query("projectId"), c.req.query("categoryId"));
    if (archived) return c.json(habits);
    return c.json(habits.filter((habit) => (status === "done" ? habit.doneToday : !habit.doneToday)));
  });

  // A time picked in Day belongs to this person and this occurrence only.
  app.put("/api/day-time", async (c) => {
    const user = actor(c).id;
    const body = await readJson(c);
    if (!body || (body.kind !== "task" && body.kind !== "habit") || typeof body.id !== "string" ||
        typeof body.day !== "string" || !isDate(body.day) ||
        (body.time !== null && (typeof body.time !== "string" || !normalizeClock(body.time)))) {
      return c.json({ error: "Choose an item, date and time." }, 400);
    }
    const { kind, id, day, time } = body;
    const item = kind === "task" ? taskById(id, user) : habitById(id, day, user);
    if (!item) return c.json({ error: "Item unavailable." }, 404);
    if (time !== null && ("dueOn" in item ? item.wontDo || (item.dueOn && item.dueOn !== day) :
      item.archived || !occursOn(item.repeat, day))) return c.json({ error: "Item is not scheduled on this date." }, 409);
    const table = kind === "task" ? "task_day_times" : "habit_day_times";
    if (time === null) db.prepare(`DELETE FROM ${table} WHERE user_id = ? AND item_id = ? AND day = ?`).run(user, id, day);
    else db.prepare(`INSERT INTO ${table} (user_id, item_id, day, time) VALUES (?, ?, ?, ?)
      ON CONFLICT (user_id, item_id, day) DO UPDATE SET time = excluded.time`).run(user, id, day, normalizeClock(time as string));
    for (const notify of boardListeners.get(user) ?? []) notify();
    return c.json({ ok: true });
  });

  function attachDayTimes(user: string, kind: "task" | "habit", items: (Task | Habit)[]) {
    const byId = new Map(items.map(item => [item.id, item]));
    const rows = db.prepare(`SELECT item_id, day, time FROM ${kind}_day_times WHERE user_id = ?`).all(user);
    for (const row of rows) {
      const item = byId.get(String(row.item_id));
      if (item) (item.dayTimes ??= {})[String(row.day)] = String(row.time);
    }
  }

  app.get("/api/board", (c) => {
    const { id } = actor(c);
    const today = readDay(c.req.query("today"));
    if (!today) return c.json({ error: "Date is invalid." }, 400);
    db.exec("BEGIN");
    try {
      const board = {
        open: listTasks(id, today, "open"),
        done: listTasks(id, today, "done"),
        wont: listTasks(id, today, "wontdo"),
        deferred: listTasks(id, today, "deferred"),
        habits: listHabits(id, today, false, undefined, undefined, true),
        archived: listHabits(id, today, true),
        milestones: listVisibleMilestones(id, today),
      };
      attachDayTimes(id, "task", [...board.open, ...board.done, ...board.deferred]);
      attachDayTimes(id, "habit", board.habits);
      db.exec("COMMIT");
      return c.json(board, 200, { "Cache-Control": "no-store" });
    } catch (error) {
      db.exec("ROLLBACK");
      throw error;
    }
  });

  app.post("/api/habits", async (c) => {
    const who = actor(c);
    const body = await readJson(c);
    const title = cleanText(body?.title, 200);
    if (!title) return c.json({ error: "Title is required." }, 400);
    let projectId: string | null = null;
    if (body && "projectId" in body && body.projectId != null) {
      if (typeof body.projectId !== "string" || !projectVisible(body.projectId, "habit", who.id)) {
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
    const icon = readHabitIcon(body, null);
    if (icon === false) return c.json({ error: "Habit icon is invalid." }, 400);
    const reminder = readReminder(body, null, null);
    if (reminder === false) return c.json({ error: "Reminder is invalid." }, 400);
    const supplied = clientUuid(body?.id);
    const today = readDay(undefined);
    if (supplied) {
      const existing = habitById(supplied, today!, who.id);
      if (existing) return c.json(existing);
      if (db.prepare("SELECT 1 AS ok FROM habits WHERE id = ?").get(supplied)) return c.json({ error: "That habit already exists." }, 409);
    }
    const doneWhen = normalizeDoneWhen(body?.doneWhen, "anyone");
    if (!doneWhen) return c.json({ error: "Done when is invalid." }, 400);
    const id = supplied ?? newId();
    const next = db.prepare("SELECT COALESCE(MAX(position), -1) + 1 AS next FROM habits").get() as Row;
    db.prepare(
      "INSERT INTO habits (id, project_id, category_id, title, priority, notes, icon, repeat, remind_at, remind_early, position, owner_id, done_when, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
    ).run(id, projectId, categoryId, title, priority, notes, icon, repeat || "daily", reminder.at, reminder.early, Number(next.next) || 0, who.id, doneWhen, Date.now());
    recordActivity({ kind: "created", actorId: who.id, habitId: id, projectId });
    return c.json(habitById(id, today!, who.id), 201);
  });

  app.put("/api/habits/order", async (c) => {
    const body = await readJson(c);
    const ids = Array.isArray(body?.ids) ? body.ids.filter((id): id is string => typeof id === "string") : null;
    if (!ids) return c.json({ error: "Habit order is invalid." }, 400);
    const who = actor(c);
    const see = seeHabit("h", who.id);
    const rows = db.prepare(`SELECT id FROM habits h WHERE archived = 0 AND ${see.sql}`).all(...see.params) as Row[];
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
    const listedSee = seeHabit("habits", who.id);
    const listed = db
      .prepare(`SELECT * FROM (${HABIT_SELECT}) habits WHERE archived = 0 AND ${listedSee.sql} ORDER BY position, title COLLATE NOCASE`)
      .all(today, who.id, ...listedSee.params) as Row[];
    return c.json(decorateHabits(listed, today!, who.id));
  });

  app.patch("/api/habits/:id", async (c) => {
    const who = actor(c);
    const today = readDay(c.req.query("today"));
    if (!today) return c.json({ error: "Date is invalid." }, 400);
    const owned = db.prepare("SELECT owner_id FROM habits WHERE id = ?").get(c.req.param("id")) as Row | undefined;
    if (!owned) return c.json({ error: "Not found." }, 404);
    if (String(owned.owner_id) !== who.id) return c.json({ error: "Only the owner can change this habit." }, 403);
    const current = habitById(c.req.param("id"), today, who.id);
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
    let doneWhen = current.doneWhen;
    if ("title" in body) {
      const next = cleanText(body.title, 200);
      if (!next) return c.json({ error: "Title is required." }, 400);
      title = next;
    }
    if ("projectId" in body) {
      if (body.projectId == null) projectId = null;
      else if (typeof body.projectId !== "string" || !projectVisible(body.projectId, "habit", who.id)) {
        return c.json({ error: "Group was not found." }, 400);
      } else projectId = body.projectId;
    }
    if ("categoryId" in body) {
      if (body.categoryId == null) categoryId = null;
      else if (typeof body.categoryId !== "string" || !categoryExists(body.categoryId)) {
        return c.json({ error: "Category was not found." }, 400);
      } else categoryId = body.categoryId;
    }
    if ("doneWhen" in body) {
      const next = normalizeDoneWhen(body.doneWhen, doneWhen);
      if (!next) return c.json({ error: "Done when is invalid." }, 400);
      doneWhen = next;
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
    const icon = readHabitIcon(body, current.icon);
    if (icon === false) return c.json({ error: "Habit icon is invalid." }, 400);
    db.prepare(
      "UPDATE habits SET project_id = ?, category_id = ?, title = ?, priority = ?, notes = ?, icon = ?, repeat = ?, remind_at = ?, remind_early = ?, archived = ?, done_when = ? WHERE id = ?",
    ).run(projectId, categoryId, title, priority, notes, icon, repeat, remindAt, remindEarly, archived ? 1 : 0, doneWhen, current.id);
    return c.json(habitById(current.id, today, who.id));
  });

  function setHabitDone(habit: Habit, day: string, userId: string, done: boolean, count = habitTarget(habit.repeat)) {
    if (done) {
      db.prepare("INSERT INTO habit_marks (habit_id, day, user_id, count) VALUES (?, ?, ?, ?) ON CONFLICT DO UPDATE SET count = excluded.count").run(habit.id, day, userId, count);
    } else {
      const people = habit.doneWhen === "anyone" ? [userId, ...habit.partners.map(({ id }) => id)] : [userId];
      db.prepare(`DELETE FROM habit_marks WHERE habit_id = ? AND day = ? AND user_id IN (${people.map(() => "?").join(",")})`)
        .run(habit.id, day, ...people);
    }
  }

  app.get("/api/habits/:id/partners/:userId/avatar", (c) => {
    c.header("Cache-Control", "no-store");
    const viewer = accountFrom(c.req.header("authorization"));
    if (!viewer) return c.json({ error: "Not signed in." }, 401);
    const partnerId = c.req.param("userId");
    const viewerAccess = seeHabit("h", String(viewer.id));
    const partnerAccess = seeHabit("h", partnerId);
    const photo = db.prepare(`
      SELECT u.avatar, u.avatar_type
      FROM habits h JOIN users u ON u.id = ?
      WHERE h.id = ? AND ${viewerAccess.sql} AND ${partnerAccess.sql}
    `).get(partnerId, c.req.param("id"), ...viewerAccess.params, ...partnerAccess.params) as Row | undefined;
    const avatar = photo && avatarData(photo);
    return avatar ? c.json({ avatar }) : c.json({ error: "Photo not found." }, 404);
  });

  app.get("/api/habits/:id/marks", (c) => {
    const who = actor(c);
    const id = c.req.param("id");
    const today = readDay(undefined);
    const habit = habitById(id, today!, who.id);
    if (!habit) return c.json({ error: "Not found." }, 404);
    const rows = db.prepare("SELECT day, count FROM habit_marks WHERE habit_id = ? AND user_id = ? ORDER BY day").all(id, who.id) as Row[];
    return c.json({ days: rows.filter((row) => Number(row.count) >= habitTarget(habit.repeat)).map((row) => String(row.day)), counts: Object.fromEntries(rows.map((row) => [String(row.day), Number(row.count)])) });
  });

  app.post("/api/habits/:id/toggle", async (c) => {
    const who = actor(c);
    const body = await readJson(c);
    const day = readDay(typeof body?.day === "string" ? body.day : undefined);
    if (!day) return c.json({ error: "Date is invalid." }, 400);
    const current = habitById(c.req.param("id"), day, who.id);
    if (!current) return c.json({ error: "Not found." }, 404);
    const checked = current.doneWhen === "anyone" ? current.doneToday : current.checkedByMe;
    const target = habitTarget(current.repeat);
    if (body?.count !== undefined && (!Number.isInteger(body.count) || Number(body.count) < 0 || Number(body.count) > target)) return c.json({ error: "Check-in count is invalid." }, 400);
    const count = body?.count !== undefined ? Number(body.count) : typeof body?.done === "boolean" ? (body.done ? target : 0) : checked ? 0 : Math.min(target, current.countToday + 1);
    const done = count >= target;
    if (count !== current.countToday) {
      setHabitDone(current, day, who.id, count > 0, count);
      if (done !== checked) recordActivity({
        kind: done ? "habit_done" : "habit_undone",
        actorId: who.id,
        habitId: current.id,
        projectId: current.project?.id ?? null,
      });
      publishCompletion("habit", current.id);
    }
    return c.json(habitById(current.id, day, who.id));
  });

  app.post("/api/habits/:id/done", async (c) => {
    const who = actor(c);
    const body = await readJson(c);
    const day = readDay(typeof body?.day === "string" ? body.day : c.req.query("day"));
    if (!day) return c.json({ error: "Date is invalid." }, 400);
    const current = habitById(c.req.param("id"), day, who.id);
    if (!current) return c.json({ error: "Not found." }, 404);
    if (!(current.doneWhen === "anyone" ? current.doneToday : current.checkedByMe)) {
      setHabitDone(current, day, who.id, true);
      recordActivity({
        kind: "habit_done",
        actorId: who.id,
        habitId: current.id,
        projectId: current.project?.id ?? null,
      });
      publishCompletion("habit", current.id);
    }
    return c.json(habitById(current.id, day, who.id));
  });

  app.delete("/api/habits/:id", (c) => {
    const who = actor(c);
    const result = db.prepare("DELETE FROM habits WHERE id = ? AND owner_id = ?").run(c.req.param("id"), who.id);
    if (result.changes === 0) return c.json({ error: "Not found." }, 404);
    return c.body(null, 204);
  });

  function shareUser(username: unknown): Row | undefined | null {
    const name = usernameOf(username);
    if (!name) return null;
    return db.prepare("SELECT id, username, display_name FROM users WHERE username = ? COLLATE NOCASE").get(name) as Row | undefined;
  }

  function member(row: Row) {
    const display = row.display_name == null || row.display_name === "" ? null : String(row.display_name);
    return { id: String(row.id), username: String(row.username), name: display ?? String(row.username) };
  }

  app.get("/api/projects/:id/share", (c) => {
    const who = actor(c);
    if (!who.account) return c.json({ error: "Create an account to collaborate." }, 401);
    const project = db.prepare("SELECT id FROM projects WHERE id = ? AND owner_id = ?").get(c.req.param("id"), who.id);
    if (!project) return c.json({ error: "Not found." }, 404);
    const rows = db.prepare("SELECT u.id, u.username, u.display_name FROM group_shares s JOIN users u ON u.id = s.user_id WHERE s.project_id = ? ORDER BY u.username COLLATE NOCASE").all(c.req.param("id")) as Row[];
    return c.json(rows.map(member));
  });

  app.get("/api/projects/:id/people", (c) => {
    const who = actor(c);
    const id = c.req.param("id");
    const project = db.prepare("SELECT owner_id FROM projects WHERE id = ?").get(id) as Row | undefined;
    if (!project || !projectVisible(id, "task", who.id) && !projectVisible(id, "habit", who.id)) return c.json({ error: "Not found." }, 404);
    const ids = new Set<string>();
    if (project.owner_id) ids.add(String(project.owner_id));
    for (const row of db.prepare("SELECT user_id FROM group_shares WHERE project_id = ?").all(id) as Row[]) ids.add(String(row.user_id));
    if (who.account) ids.add(who.id);
    const list = [...ids].filter(Boolean);
    if (list.length === 0) return c.json([]);
    const rows = db.prepare(`SELECT id, username, display_name FROM users WHERE id IN (${list.map(() => "?").join(",")})`).all(...list) as Row[];
    return c.json(rows.map(member));
  });

  app.post("/api/projects/:id/share", async (c) => {
    const who = actor(c);
    if (!who.account) return c.json({ error: "Create an account to collaborate." }, 401);
    const project = db.prepare("SELECT id, owner_id FROM projects WHERE id = ?").get(c.req.param("id")) as Row | undefined;
    if (!project || String(project.owner_id) !== who.id) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    const person = shareUser(body?.username);
    if (person === null) return c.json({ error: "Username needs 3 to 20 letters, numbers, or underscores." }, 400);
    if (!person) return c.json({ error: "No account with that username." }, 404);
    if (String(person.id) === who.id) return c.json({ error: "That is your account." }, 400);
    db.prepare("INSERT INTO group_shares (project_id, user_id, created_at) VALUES (?, ?, ?) ON CONFLICT DO NOTHING").run(project.id, person.id, Date.now());
    const rows = db.prepare("SELECT u.id, u.username, u.display_name FROM group_shares s JOIN users u ON u.id = s.user_id WHERE s.project_id = ? ORDER BY u.username COLLATE NOCASE").all(project.id) as Row[];
    return c.json(rows.map(member));
  });

  app.delete("/api/projects/:id/share/:userId", (c) => {
    const who = actor(c);
    if (!who.account) return c.json({ error: "Create an account to collaborate." }, 401);
    const project = db.prepare("SELECT id FROM projects WHERE id = ? AND owner_id = ?").get(c.req.param("id"), who.id);
    if (!project) return c.json({ error: "Not found." }, 404);
    db.prepare("DELETE FROM group_shares WHERE project_id = ? AND user_id = ?").run(c.req.param("id"), c.req.param("userId"));
    return c.body(null, 204);
  });

  app.post("/api/habits/:id/share", async (c) => {
    const who = actor(c);
    if (!who.account) return c.json({ error: "Create an account to collaborate." }, 401);
    const habit = db.prepare("SELECT id, owner_id FROM habits WHERE id = ?").get(c.req.param("id")) as Row | undefined;
    if (!habit || String(habit.owner_id) !== who.id) return c.json({ error: "Not found." }, 404);
    const body = await readJson(c);
    const person = shareUser(body?.username);
    if (person === null) return c.json({ error: "Username needs 3 to 20 letters, numbers, or underscores." }, 400);
    if (!person) return c.json({ error: "No account with that username." }, 404);
    if (String(person.id) === who.id) return c.json({ error: "That is your account." }, 400);
    db.exec("BEGIN");
    try {
      db.prepare("INSERT INTO habit_shares (habit_id, user_id, created_at) VALUES (?, ?, ?) ON CONFLICT DO NOTHING").run(habit.id, person.id, Date.now());
      db.prepare("DELETE FROM habit_share_exclusions WHERE habit_id = ? AND user_id = ?").run(habit.id, person.id);
      db.exec("COMMIT");
    } catch (error) {
      db.exec("ROLLBACK");
      throw error;
    }
    publishCompletion("habit", String(habit.id));
    const today = readDay(undefined);
    return c.json(habitById(String(habit.id), today!, who.id));
  });

  app.delete("/api/habits/:id/share/:userId", (c) => {
    const who = actor(c);
    if (!who.account) return c.json({ error: "Create an account to collaborate." }, 401);
    const id = c.req.param("id");
    const userId = c.req.param("userId");
    const habit = db.prepare("SELECT id FROM habits WHERE id = ? AND owner_id = ?").get(id, who.id);
    if (!habit) return c.json({ error: "Not found." }, 404);
    if (userId === who.id) return c.json({ error: "The habit owner cannot be removed." }, 400);
    db.exec("BEGIN");
    try {
      db.prepare(`INSERT INTO habit_share_exclusions (habit_id, user_id)
        SELECT h.id, ? FROM habits h JOIN projects p ON p.id = h.project_id
        WHERE h.id = ? AND (p.owner_id = ? OR EXISTS (
          SELECT 1 FROM group_shares gs WHERE gs.project_id = p.id AND gs.user_id = ?
        )) ON CONFLICT DO NOTHING`).run(userId, id, userId, userId);
      db.prepare("DELETE FROM habit_shares WHERE habit_id = ? AND user_id = ?").run(id, userId);
      db.exec("COMMIT");
    } catch (error) {
      db.exec("ROLLBACK");
      throw error;
    }
    publishCompletion("habit", id, userId);
    return c.body(null, 204);
  });

  app.get("/api/widget", (c) => {
    const who = actor(c);
    const date = readDay(c.req.query("date"));
    if (!date) return c.json({ error: "Date is invalid." }, 400);
    const taskSee = seeTask("t", who.id);
    const groupOrder = c.req.query("groupBy") === "true"
      ? "CASE WHEN p.id IS NULL THEN 0 ELSE 1 END, p.position, p.name COLLATE NOCASE, p.id,"
      : "";
    const tasks = db
      .prepare(
        `${TASK_SELECT}
         WHERE t.parent_id IS NULL AND t.due_on IS NOT NULL
           AND ((t.done = 0 AND t.wont_do = 0 AND t.due_on <= ? AND (t.start_on IS NULL OR t.start_on <= ?)) OR (t.done = 1 AND t.due_on = ?))
           AND ${taskSee.sql}
         ORDER BY t.done, t.due_on, ${groupOrder} t.position, t.title COLLATE NOCASE, t.id
         LIMIT 24`,
      )
      .all(date, date, date, ...taskSee.params) as Row[];
    const habitSee = seeHabit("habits", who.id);
    const habits = db
      .prepare(
        `SELECT * FROM (${HABIT_SELECT}) habits WHERE archived = 0 AND ${habitSee.sql} ORDER BY position, title COLLATE NOCASE`,
      )
      .all(date, who.id, ...habitSee.params) as Row[];
    const scheduled = habits.filter((row) => occursOn(row.repeat == null ? "daily" : String(row.repeat), date)).slice(0, 24);
    return c.json({
      date,
      tasks: withSubtasks(decorateTasks(tasks, who.id), who.id).map((task) => {
        return {
          id: task.id,
          title: task.title,
          dueOn: task.dueOn,
          overdue: task.dueOn != null && task.dueOn < date,
          project: task.project?.name ?? "",
          category: task.category?.name ?? "",
          color: task.category?.color ?? "",
          done: task.doneWhen === "anyone" ? task.done : task.checkedByMe,
          subtaskChecks: task.subtasks.map((step) => step.done),
        };
      }),
      habits: decorateHabits(scheduled, date, who.id).map((habit) => {
        return {
          id: habit.id,
          title: habit.title,
          done: habit.doneWhen === "anyone" ? habit.doneToday : habit.checkedByMe,
          countToday: habit.countToday,
          dailyTarget: habitTarget(habit.repeat),
          project: habit.project?.name ?? "",
          category: habit.category?.name ?? "",
          color: habit.category?.color ?? "",
        };
      }),
    });
  });

  return app;
}
