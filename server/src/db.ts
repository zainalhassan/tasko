import { randomUUID } from "node:crypto";
import { mkdirSync } from "node:fs";
import path from "node:path";
import { DatabaseSync } from "node:sqlite";

export type GroupKind = "task" | "habit";
export const groupColors = ["#C4552A", "#2F5D9F", "#6B4C9A", "#A33B62", "#8A6A1F", "#3D6B45", "#2F6F78", "#6B6560"];
export type Project = { id: string; name: string; kind: GroupKind; color: string; position: number };
export type Category = { id: string; name: string; color: string };
export type Task = {
  id: string;
  title: string;
  dueOn: string | null;
  done: boolean;
  priority: number;
  notes: string | null;
  repeat: string | null;
  remindAt: string | null;
  remindEarly: number | null;
  project: Project | null;
  category: Category | null;
};
export type Habit = {
  id: string;
  title: string;
  doneToday: boolean;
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
};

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
  const text = value
    .replace(/\r\n/g, "\n")
    .split("\n")
    .map((line) => line.replace(/[ \t]+/g, " ").trim())
    .join("\n")
    .trim()
    .slice(0, 2000);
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
      repeat TEXT NOT NULL DEFAULT 'daily',
      remind_at TEXT,
      remind_early INTEGER,
      archived INTEGER NOT NULL DEFAULT 0,
      position INTEGER NOT NULL DEFAULT 0,
      created_at INTEGER NOT NULL
    );
    CREATE TABLE IF NOT EXISTS habit_marks (
      habit_id TEXT NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
      day TEXT NOT NULL,
      PRIMARY KEY (habit_id, day)
    );
    CREATE INDEX IF NOT EXISTS tasks_due ON tasks (done, due_on);
  `);
  loosenTasks(db);
  ensureColumn(db, "tasks", "priority", "priority INTEGER NOT NULL DEFAULT 0");
  ensureColumn(db, "tasks", "notes", "notes TEXT");
  ensureColumn(db, "tasks", "repeat", "repeat TEXT");
  ensureColumn(db, "tasks", "remind_at", "remind_at TEXT");
  ensureColumn(db, "tasks", "remind_early", "remind_early INTEGER");
  ensureColumn(db, "habits", "priority", "priority INTEGER NOT NULL DEFAULT 0");
  ensureColumn(db, "habits", "notes", "notes TEXT");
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

function ensureColumn(db: DatabaseSync, table: "tasks" | "habits", name: string, definition: string) {
  const columns = db.prepare(`PRAGMA table_info(${table})`).all() as Array<{ name: string }>;
  if (columns.some((column) => column.name === name)) return;
  db.exec(`ALTER TABLE ${table} ADD COLUMN ${definition}`);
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
