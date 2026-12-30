import { addDays, weekday } from "../../shared/schedule.ts";
import type { Project } from "./api";

export const NAME_KEY = "tasko.name";
export const VIEW_KEY = "tasko.view";
export const TASK_GROUP_KEY = "tasko.group.task";
export const HABIT_GROUP_KEY = "tasko.group.habit";
export const LEGACY_GROUP_KEY = "tasko.group";
export const ANYTIME_KEY = "tasko.anytime";
export const SWIPE_START_KEY = "tasko.swipe.start";
export const SWIPE_END_KEY = "tasko.swipe.end";

export type View = "day" | "tasks" | "projects" | "habits";
export type SwipeAction = "done" | "actions" | "wontdo" | "open" | "off";
export const SWIPE_ACTIONS: SwipeAction[] = ["done", "actions", "wontdo", "open", "off"];
export const SWIPE_LABEL: Record<SwipeAction, string> = { done: "Done", actions: "Actions", wontdo: "Won't do", open: "Open", off: "Off" };

export function reducedMotion(): boolean {
  return typeof window !== "undefined" && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}

export function readName(): string | null {
  const value = localStorage.getItem(NAME_KEY)?.trim();
  return value ? value : null;
}

export function readView(): View {
  const saved = localStorage.getItem(VIEW_KEY);
  return saved === "day" || saved === "habits" || saved === "projects" ? saved : "tasks";
}

export function readSwipe(key: string, fallback: SwipeAction): SwipeAction {
  const value = localStorage.getItem(key);
  return SWIPE_ACTIONS.includes(value as SwipeAction) ? (value as SwipeAction) : fallback;
}

export function dayName(focus: string, day: string): string {
  if (focus === day) return "Today";
  if (focus === addDays(day, 1)) return "Tomorrow";
  if (focus === addDays(day, -1)) return "Yesterday";
  return new Date(`${focus}T00:00:00`).toLocaleDateString("en-US", { weekday: "long", month: "short", day: "numeric" });
}

export function shortDate(iso: string): string {
  return new Date(`${iso}T00:00:00`).toLocaleDateString("en-US", { weekday: "short", day: "numeric", month: "short" });
}

export function weekdayLetter(iso: string): string {
  return ["S", "M", "T", "W", "T", "F", "S"][weekday(iso)];
}

/** Monday-based offset into the week. */
export function weekOffset(iso: string): number {
  return (weekday(iso) + 6) % 7;
}

export function weekStart(iso: string): string {
  return addDays(iso, -weekOffset(iso));
}

export function daysBetween(from: string, to: string): number {
  const a = from.split("-").map(Number);
  const b = to.split("-").map(Number);
  return Math.round((Date.UTC(b[0], b[1] - 1, b[2]) - Date.UTC(a[0], a[1] - 1, a[2])) / 86400000);
}

export function monthName(iso: string, style: "long" | "short" = "long"): string {
  return new Date(`${iso}T00:00:00`).toLocaleDateString("en-US", { month: style });
}

export function monthTitle(start: string): string {
  const end = addDays(start, 6);
  if (start.slice(0, 7) === end.slice(0, 7)) return monthName(start);
  return `${monthName(start, "short")} – ${monthName(end, "short")}`;
}

export function monthCells(month: string): Array<string | null> {
  const first = `${month}-01`;
  const lead = weekOffset(first);
  const total = new Date(Date.UTC(Number(month.slice(0, 4)), Number(month.slice(5, 7)), 0)).getUTCDate();
  const cells: Array<string | null> = Array.from({ length: lead }, () => null);
  for (let day = 1; day <= total; day++) cells.push(`${month}-${String(day).padStart(2, "0")}`);
  while (cells.length % 7 !== 0) cells.push(null);
  return cells;
}

export function shiftMonth(month: string, delta: number): string {
  const date = new Date(Date.UTC(Number(month.slice(0, 4)), Number(month.slice(5, 7)) - 1 + delta, 1));
  return date.toISOString().slice(0, 7);
}

export function plusMonth(iso: string, delta: number): string {
  const y = Number(iso.slice(0, 4));
  const m = Number(iso.slice(5, 7));
  const d = Number(iso.slice(8, 10));
  const last = new Date(Date.UTC(y, m - 1 + delta + 1, 0)).getUTCDate();
  const date = new Date(Date.UTC(y, m - 1 + delta, Math.min(d, last)));
  return date.toISOString().slice(0, 10);
}

export function relativeTime(at: number): string {
  if (at <= 0) return "";
  const minutes = Math.max(0, Math.floor((Date.now() - at) / 60000));
  if (minutes < 1) return "now";
  if (minutes < 60) return `${minutes}m`;
  if (minutes < 60 * 24) return `${Math.floor(minutes / 60)}h`;
  return `${Math.floor(minutes / (60 * 24))}d`;
}

export function localDay(ms: number): string {
  const date = new Date(ms);
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
}

export function activityVerb(kind: string): string {
  switch (kind) {
    case "created": return "created";
    case "done": return "finished";
    case "undone": return "reopened";
    case "wont_do": return "set aside";
    case "restored": return "restored";
    case "assigned": return "assigned";
    case "habit_done": return "checked";
    case "habit_undone": return "unchecked";
    case "note": return "noted";
    default: return kind.replace(/_/g, " ");
  }
}

export function onPaint(hex: string): string {
  const match = /^#?([0-9a-f]{6})$/i.exec(hex.trim());
  if (!match) return "#10141C";
  const n = parseInt(match[1], 16);
  const luma = (0.299 * ((n >> 16) & 255) + 0.587 * ((n >> 8) & 255) + 0.114 * (n & 255)) / 255;
  return luma > 0.62 ? "#10141C" : "#FFFFFF";
}

export function matches(project: Project | null, selected: string): boolean {
  if (selected === "all") return true;
  if (selected === "inbox") return project == null;
  return project?.id === selected;
}

export type Band<T> = { id: string; name: string; color: string | null; icon?: string | null; items: T[] };

/** Inbox first, then groups in their saved order, then anything unknown. */
export function stackBands<T>(items: T[], projects: Project[], habit: boolean, projectOf: (item: T) => Project | null): Array<Band<T>> {
  const known = projects.filter((project) => (habit ? project.kind === "habit" : project.kind !== "habit")).sort((a, b) => a.position - b.position);
  const buckets = new Map<string, T[]>();
  for (const item of items) {
    const id = projectOf(item)?.id ?? "inbox";
    const list = buckets.get(id);
    if (list) list.push(item);
    else buckets.set(id, [item]);
  }
  const used = new Set<string>();
  const out: Array<Band<T>> = [];
  const take = (id: string, name: string, color: string | null) => {
    const list = buckets.get(id);
    if (!list) return;
    used.add(id);
    out.push({ id, name, color, icon: known.find((project) => project.id === id)?.icon, items: list });
  };
  take("inbox", "Inbox", null);
  for (const project of known) take(project.id, project.name, project.color);
  for (const [id, list] of buckets) {
    if (used.has(id)) continue;
    const project = list.map(projectOf).find(Boolean) ?? null;
    out.push({ id, name: project?.name ?? "Inbox", color: project?.color ?? null, icon: project?.icon, items: list });
  }
  return out;
}

export type MeterBand = { id: string; name: string; color: string | null; done: number; total: number };

export function meterBandsFor<T>(items: T[], projects: Project[], habit: boolean, of: (item: T) => [Project | null, boolean]): MeterBand[] {
  if (items.length === 0) return [];
  const known = projects.filter((project) => (habit ? project.kind === "habit" : project.kind !== "habit")).sort((a, b) => a.position - b.position);
  const buckets = new Map<string, boolean[]>();
  const names = new Map<string, string>();
  const tones = new Map<string, string | null>();
  for (const item of items) {
    const [project, done] = of(item);
    const id = project?.id ?? "inbox";
    if (!buckets.has(id)) buckets.set(id, []);
    buckets.get(id)!.push(done);
    names.set(id, project?.name ?? "Inbox");
    tones.set(id, project?.color ?? null);
  }
  const order: string[] = [];
  if (buckets.has("inbox")) order.push("inbox");
  for (const project of known) if (buckets.has(project.id)) order.push(project.id);
  for (const id of buckets.keys()) if (!order.includes(id)) order.push(id);
  return order.map((id) => {
    const marks = buckets.get(id)!;
    return { id, name: names.get(id)!, color: tones.get(id) ?? null, done: marks.filter(Boolean).length, total: marks.length };
  });
}

export function byPosition<T extends { position?: number; title: string }>(a: T, b: T): number {
  return (a.position ?? 0) - (b.position ?? 0) || a.title.toLowerCase().localeCompare(b.title.toLowerCase());
}
