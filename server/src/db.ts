import { randomUUID } from "node:crypto";
import { mkdirSync } from "node:fs";
import path from "node:path";
import { DatabaseSync } from "node:sqlite";

export type GroupKind = "task" | "habit";
export const groupColors = ["#C05638", "#31436F", "#2F6A4E", "#8A4B3C", "#5C4A78", "#8A6A2A", "#3E5C68", "#6E655C"];
export type Project = { id: string; name: string; kind: GroupKind; color: string; position: number; icon?: string | null; mine?: boolean };
export type MilestoneRef = { id: string; name: string; dueOn: string | null; position: number };
export type Milestone = MilestoneRef & {
  projectId: string;
  complete: boolean;
  current: boolean;
  behind: boolean;
  open: number;
  done: number;
  total: number;
};
export type DoneWhen = "anyone" | "everyone" | "each";
export type HabitPartner = { id: string; username: string; name: string; doneToday: boolean; streak: number; removable?: boolean; viaGroup?: boolean; hasAvatar?: boolean };
export type Category = { id: string; name: string; color: string };
export type Task = {
  dayTimes?: Record<string, string>;
  id: string;
  title: string;
  dueOn: string | null;
  startOn: string | null;
  done: boolean;
  wontDo: boolean;
  doneWhen: DoneWhen;
  checkedByMe: boolean;
  priority: number;
  notes: string | null;
  repeat: string | null;
  remindAt: string | null;
  remindEarly: number | null;
  project: Project | null;
  milestone: MilestoneRef | null;
  category: Category | null;
  assignee: { id: string; username: string; name: string } | null;
  partners: HabitPartner[];
  subtasks: Task[];
  position: number;
};
export type Habit = {
  dayTimes?: Record<string, string>;
  id: string;
  title: string;
  doneToday: boolean;
  countToday: number;
  calendarCounts?: Record<string, number>;
  doneWhen: DoneWhen;
  checkedByMe: boolean;
  icon: string | null;
  priority: number;
  notes: string | null;
  repeat: string | null;
  remindAt: string | null;
  remindEarly: number | null;
  archived: boolean;
  createdAt: number;
  position: number;
  streak: number;
  best: number;
  total: number;
  project: Project | null;
  category: Category | null;
  mine: boolean;
  partners: HabitPartner[];
};

export function normalizeDoneWhen(value: unknown, fallback: DoneWhen = "anyone"): DoneWhen | null {
  if (value == null || value === "") return fallback;
  if (value === "anyone" || value === "everyone" || value === "each") return value;
  return null;
}

const DATE = /^\d{4}-\d{2}-\d{2}$/;
const COLOR = /^#[0-9A-Fa-f]{6}$/;

export function isDate(value: string): boolean {
  if (!DATE.test(value)) return false;
  const [year, month, day] = value.split("-").map(Number);
  const date = new Date(Date.UTC(year, month - 1, day));
  return (
    date.getUTCFullYear() === year &&
    date.getUTCMonth() === month - 1 &&
    date.getUTCDate() === day
  );
}

export function normalizeColor(value: string): string | null {
  if (!COLOR.test(value)) return null;
  return value.toUpperCase();
}

export function cleanText(value: unknown, max: number): string | null {
  if (typeof value !== "string") return null;
  const text = value.trim().replace(/\s+/g, " ");
  if (!text || text.length > max) return null;
  return text;
}

export function cleanNotes(value: unknown): string | null {
  if (typeof value !== "string") return null;
  const text = value.replace(/\r\n/g, "\n").replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/g, "").trim().slice(0, 20000);
  return text || null;
}

export function todayUtc(): string {
  return new Date().toISOString().slice(0, 10);
}

export function newId(): string {
  return randomUUID();
}

export function openDatabase(file: string): DatabaseSync {
  if (file !== ":memory:") {
    mkdirSync(path.dirname(path.resolve(file)), { recursive: true });
  }
  const db = new DatabaseSync(file);
  db.exec("PRAGMA busy_timeout = 5000");
  if (file !== ":memory:") db.exec("PRAGMA journal_mode = WAL");
  db.exec("PRAGMA foreign_keys = ON");
  db.exec(`
    CREATE TABLE IF NOT EXISTS projects (
      id TEXT PRIMARY KEY,
      name TEXT NOT NULL,
      kind TEXT NOT NULL DEFAULT 'task',
      color TEXT NOT NULL DEFAULT '#6B6560',
      position INTEGER NOT NULL DEFAULT 0,
      created_at INTEGER NOT NULL
    );
    CREATE TABLE IF NOT EXISTS milestones (
      id TEXT PRIMARY KEY,
      project_id TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
      name TEXT NOT NULL,
      due_on TEXT,
      position INTEGER NOT NULL DEFAULT 0,
      created_at INTEGER NOT NULL
    );
    CREATE TABLE IF NOT EXISTS categories (
      id TEXT PRIMARY KEY,
      name TEXT NOT NULL,
      color TEXT NOT NULL,
      created_at INTEGER NOT NULL
    );
    CREATE TABLE IF NOT EXISTS tasks (
      id TEXT PRIMARY KEY,
      project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
      category_id TEXT REFERENCES categories(id) ON DELETE SET NULL,
      title TEXT NOT NULL,
      due_on TEXT,
      done INTEGER NOT NULL DEFAULT 0,
      priority INTEGER NOT NULL DEFAULT 0,
      notes TEXT,
      repeat TEXT,
      remind_at TEXT,
      remind_early INTEGER,
      created_at INTEGER NOT NULL,
      updated_at INTEGER NOT NULL
    );
    CREATE TABLE IF NOT EXISTS habits (
      id TEXT PRIMARY KEY,
      project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
      category_id TEXT REFERENCES categories(id) ON DELETE SET NULL,
      title TEXT NOT NULL,
      priority INTEGER NOT NULL DEFAULT 0,
      notes TEXT,
      icon TEXT,
      repeat TEXT NOT NULL DEFAULT 'daily',
      remind_at TEXT,
      remind_early INTEGER,
      archived INTEGER NOT NULL DEFAULT 0,
      position INTEGER NOT NULL DEFAULT 0,
      created_at INTEGER NOT NULL
    );
    CREATE TABLE IF NOT EXISTS task_day_times (
      user_id TEXT NOT NULL, item_id TEXT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
      day TEXT NOT NULL, time TEXT NOT NULL, PRIMARY KEY (user_id, item_id, day)
    );
    CREATE TABLE IF NOT EXISTS habit_day_times (
      user_id TEXT NOT NULL, item_id TEXT NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
      day TEXT NOT NULL, time TEXT NOT NULL, PRIMARY KEY (user_id, item_id, day)
    );
    CREATE TABLE IF NOT EXISTS habit_marks (
      habit_id TEXT NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
      day TEXT NOT NULL,
      user_id TEXT NOT NULL DEFAULT '',
      PRIMARY KEY (habit_id, day, user_id)
    );
    CREATE TABLE IF NOT EXISTS home (
      id INTEGER PRIMARY KEY CHECK (id = 1),
      user_id TEXT NOT NULL REFERENCES users(id)
    );
    CREATE TABLE IF NOT EXISTS group_shares (
      project_id TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
      user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      created_at INTEGER NOT NULL,
      PRIMARY KEY (project_id, user_id)
    );
    CREATE TABLE IF NOT EXISTS habit_shares (
      habit_id TEXT NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
      user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      created_at INTEGER NOT NULL,
      PRIMARY KEY (habit_id, user_id)
    );
    CREATE TABLE IF NOT EXISTS habit_share_exclusions (
      habit_id TEXT NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
      user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      PRIMARY KEY (habit_id, user_id)
    );
    CREATE INDEX IF NOT EXISTS tasks_due ON tasks (done, due_on);
    CREATE TABLE IF NOT EXISTS users (
      id TEXT PRIMARY KEY,
      username TEXT NOT NULL COLLATE NOCASE UNIQUE,
      email TEXT NOT NULL COLLATE NOCASE UNIQUE,
      password_hash TEXT NOT NULL,
      display_name TEXT,
      avatar BLOB,
      avatar_type TEXT,
      created_at INTEGER NOT NULL
    );
    CREATE TABLE IF NOT EXISTS sessions (
      token_hash TEXT PRIMARY KEY,
      user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      created_at INTEGER NOT NULL
    );
  `);
  loosenTasks(db);
  ensureUsers(db);
  ensureOwner(db, "projects");
  ensureOwner(db, "tasks");
  ensureOwner(db, "habits");
  ensureMarks(db);
  ensureColumn(db, "habit_marks", "count", "count INTEGER NOT NULL DEFAULT 1");
  ensureColumn(db, "tasks", "priority", "priority INTEGER NOT NULL DEFAULT 0");
  ensureColumn(db, "tasks", "notes", "notes TEXT");
  ensureColumn(db, "tasks", "repeat", "repeat TEXT");
  ensureColumn(db, "tasks", "remind_at", "remind_at TEXT");
  ensureColumn(db, "tasks", "remind_early", "remind_early INTEGER");
  ensureColumn(db, "tasks", "parent_id", "parent_id TEXT REFERENCES tasks(id) ON DELETE CASCADE");
  ensureColumn(db, "tasks", "assignee_id", "assignee_id TEXT REFERENCES users(id) ON DELETE SET NULL");
  ensureColumn(db, "tasks", "position", "position INTEGER NOT NULL DEFAULT 0");
  ensureColumn(db, "tasks", "wont_do", "wont_do INTEGER NOT NULL DEFAULT 0");
  ensureColumn(db, "tasks", "start_on", "start_on TEXT");
  ensureColumn(db, "tasks", "done_at", "done_at INTEGER");
  ensureColumn(db, "tasks", "done_when", "done_when TEXT NOT NULL DEFAULT 'anyone'");
  db.exec(`
    CREATE TABLE IF NOT EXISTS milestones (
      id TEXT PRIMARY KEY,
      project_id TEXT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
      name TEXT NOT NULL,
      due_on TEXT,
      position INTEGER NOT NULL DEFAULT 0,
      created_at INTEGER NOT NULL
    );
  `);
  ensureColumn(db, "tasks", "milestone_id", "milestone_id TEXT REFERENCES milestones(id) ON DELETE SET NULL");
  ensureColumn(db, "habits", "done_when", "done_when TEXT NOT NULL DEFAULT 'anyone'");
  db.exec("UPDATE tasks SET done_at = updated_at WHERE done = 1 AND done_at IS NULL");
  db.exec(`
    CREATE TABLE IF NOT EXISTS task_marks (
      task_id TEXT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
      user_id TEXT NOT NULL,
      done_at INTEGER NOT NULL,
      PRIMARY KEY (task_id, user_id)
    );
  `);
  seedTaskMarks(db);
  migrateSharedHabitsToEach(db);
  db.exec(`
    CREATE TABLE IF NOT EXISTS activity_events (
      id TEXT PRIMARY KEY,
      kind TEXT NOT NULL,
      actor_id TEXT NOT NULL DEFAULT '',
      task_id TEXT REFERENCES tasks(id) ON DELETE CASCADE,
      habit_id TEXT REFERENCES habits(id) ON DELETE CASCADE,
      project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
      body TEXT,
      created_at INTEGER NOT NULL
    );
    CREATE INDEX IF NOT EXISTS activity_events_created ON activity_events(created_at DESC);
  `);
  ensureColumn(db, "habits", "priority", "priority INTEGER NOT NULL DEFAULT 0");
  ensureColumn(db, "habits", "notes", "notes TEXT");
  ensureColumn(db, "habits", "icon", "icon TEXT");
  ensureColumn(db, "habits", "repeat", "repeat TEXT NOT NULL DEFAULT 'daily'");
  ensureColumn(db, "habits", "remind_at", "remind_at TEXT");
  ensureColumn(db, "habits", "remind_early", "remind_early INTEGER");
  ensureColumn(db, "habits", "archived", "archived INTEGER NOT NULL DEFAULT 0");
  ensureColumn(db, "habits", "position", "position INTEGER NOT NULL DEFAULT 0");
  seedHabitOrder(db);
  const paint = ensureProjectColumns(db);
  separateGroups(db);
  if (paint) assignProjectStyle(db);
  return db;
}

function ensureProjectColumns(db: DatabaseSync): boolean {
  const columns = db.prepare("PRAGMA table_info(projects)").all() as Array<{ name: string }>;
  if (!columns.some((column) => column.name === "icon")) db.exec("ALTER TABLE projects ADD COLUMN icon TEXT");
  const missingColor = !columns.some((column) => column.name === "color");
  if (missingColor) db.exec("ALTER TABLE projects ADD COLUMN color TEXT NOT NULL DEFAULT '#6B6560'");
  if (!columns.some((column) => column.name === "position")) {
    db.exec("ALTER TABLE projects ADD COLUMN position INTEGER NOT NULL DEFAULT 0");
  }
  return missingColor;
}

function assignProjectStyle(db: DatabaseSync) {
  const rows = db.prepare("SELECT id, kind FROM projects ORDER BY name COLLATE NOCASE").all() as Array<{ id: string; kind: string }>;
  const index = { task: 0, habit: 0 };
  const update = db.prepare("UPDATE projects SET color = ?, position = ? WHERE id = ?");
  for (const row of rows) {
    const kind = row.kind === "habit" ? "habit" : "task";
    const place = index[kind];
    index[kind] += 1;
    update.run(groupColors[place % groupColors.length], place, row.id);
  }
}

function separateGroups(db: DatabaseSync) {
  const columns = db.prepare("PRAGMA table_info(projects)").all() as Array<{ name: string }>;
  if (!columns.some((column) => column.name === "kind")) {
    db.exec("ALTER TABLE projects ADD COLUMN kind TEXT NOT NULL DEFAULT 'task'");
  }
  const shared = db
    .prepare(
      `SELECT id, name FROM projects
       WHERE id IN (SELECT project_id FROM habits WHERE project_id IS NOT NULL)
         AND id IN (SELECT project_id FROM tasks WHERE project_id IS NOT NULL)`,
    )
    .all() as Array<{ id: string; name: string }>;
  for (const project of shared) {
    const copy = newId();
    db.prepare("INSERT INTO projects (id, name, kind, created_at) VALUES (?, ?, 'habit', ?)").run(copy, project.name, Date.now());
    db.prepare("UPDATE habits SET project_id = ? WHERE project_id = ?").run(copy, project.id);
  }
  db.prepare(
    `UPDATE projects SET kind = 'habit'
     WHERE ifnull(kind, 'task') = 'task'
       AND id IN (SELECT project_id FROM habits WHERE project_id IS NOT NULL)
       AND id NOT IN (SELECT project_id FROM tasks WHERE project_id IS NOT NULL)`,
  ).run();
}

function seedHabitOrder(db: DatabaseSync) {
  const rows = db.prepare("SELECT id, position FROM habits").all() as Array<{ id: string; position: number }>;
  if (rows.length < 2 || rows.some((row) => Number(row.position) !== 0)) return;
  const ordered = db.prepare("SELECT id FROM habits ORDER BY title COLLATE NOCASE, created_at").all() as Array<{ id: string }>;
  const update = db.prepare("UPDATE habits SET position = ? WHERE id = ?");
  db.exec("BEGIN");
  try {
    ordered.forEach((row, index) => update.run(index, row.id));
    db.exec("COMMIT");
  } catch (error) {
    db.exec("ROLLBACK");
    throw error;
  }
}

function ensureOwner(db: DatabaseSync, table: "projects" | "tasks" | "habits") {
  const columns = db.prepare(`PRAGMA table_info(${table})`).all() as Array<{ name: string }>;
  if (columns.some((column) => column.name === "owner_id")) return;
  db.exec(`ALTER TABLE ${table} ADD COLUMN owner_id TEXT NOT NULL DEFAULT ''`);
}

function ensureMarks(db: DatabaseSync) {
  const columns = db.prepare("PRAGMA table_info(habit_marks)").all() as Array<{ name: string }>;
  if (columns.some((column) => column.name === "user_id")) return;
  db.exec("PRAGMA foreign_keys = OFF");
  db.exec(`
    CREATE TABLE habit_marks_next (
      habit_id TEXT NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
      day TEXT NOT NULL,
      user_id TEXT NOT NULL DEFAULT '',
      PRIMARY KEY (habit_id, day, user_id)
    );
    INSERT INTO habit_marks_next (habit_id, day, user_id)
      SELECT habit_id, day, '' FROM habit_marks;
    DROP TABLE habit_marks;
    ALTER TABLE habit_marks_next RENAME TO habit_marks;
  `);
  db.exec("PRAGMA foreign_keys = ON");
}

function ensureUsers(db: DatabaseSync) {
  const columns = db.prepare("PRAGMA table_info(users)").all() as Array<{ name: string }>;
  if (columns.some((column) => column.name === "username")) return;
  db.exec("PRAGMA foreign_keys = OFF");
  db.exec("DROP TABLE IF EXISTS sessions");
  db.exec("DROP TABLE IF EXISTS users");
  db.exec(`
    CREATE TABLE users (
      id TEXT PRIMARY KEY,
      username TEXT NOT NULL COLLATE NOCASE UNIQUE,
      email TEXT NOT NULL COLLATE NOCASE UNIQUE,
      password_hash TEXT NOT NULL,
      display_name TEXT,
      avatar BLOB,
      avatar_type TEXT,
      created_at INTEGER NOT NULL
    );
    CREATE TABLE sessions (
      token_hash TEXT PRIMARY KEY,
      user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      created_at INTEGER NOT NULL
    );
  `);
  db.exec("PRAGMA foreign_keys = ON");
}

function ensureColumn(db: DatabaseSync, table: "tasks" | "habits" | "habit_marks", name: string, definition: string) {
  const columns = db.prepare(`PRAGMA table_info(${table})`).all() as Array<{ name: string }>;
  if (columns.some((column) => column.name === name)) return;
  db.exec(`ALTER TABLE ${table} ADD COLUMN ${definition}`);
}

function seedTaskMarks(db: DatabaseSync) {
  db.exec(`
    INSERT OR IGNORE INTO task_marks (task_id, user_id, done_at)
    SELECT id, owner_id, COALESCE(done_at, updated_at, created_at)
    FROM tasks
    WHERE done = 1 AND ifnull(owner_id, '') != ''
  `);
}

/** Existing shared habits were always personal marks — keep that until someone changes Done when. */
function migrateSharedHabitsToEach(db: DatabaseSync) {
  db.exec(`
    UPDATE habits SET done_when = 'each'
    WHERE ifnull(done_when, 'anyone') = 'anyone'
      AND (
        id IN (SELECT habit_id FROM habit_shares)
        OR project_id IN (SELECT project_id FROM group_shares)
      )
  `);
}

function loosenTasks(db: DatabaseSync) {
  const columns = db.prepare("PRAGMA table_info(tasks)").all() as Array<{ name: string; notnull: number }>;
  const project = columns.find((column) => column.name === "project_id");
  if (!project || Number(project.notnull) === 0) return;
  db.exec("PRAGMA foreign_keys = OFF");
  db.exec(`
    CREATE TABLE tasks_next (
      id TEXT PRIMARY KEY,
      project_id TEXT REFERENCES projects(id) ON DELETE SET NULL,
      category_id TEXT REFERENCES categories(id) ON DELETE SET NULL,
      title TEXT NOT NULL,
      due_on TEXT,
      done INTEGER NOT NULL DEFAULT 0,
      created_at INTEGER NOT NULL,
      updated_at INTEGER NOT NULL
    );
    INSERT INTO tasks_next (id, project_id, category_id, title, due_on, done, created_at, updated_at)
      SELECT id, project_id, category_id, title, due_on, done, created_at, updated_at FROM tasks;
    DROP TABLE tasks;
    ALTER TABLE tasks_next RENAME TO tasks;
    CREATE INDEX IF NOT EXISTS tasks_due ON tasks (done, due_on);
  `);
  db.exec("PRAGMA foreign_keys = ON");
}
