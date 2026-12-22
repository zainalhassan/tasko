export type Priority = 0 | 1 | 2 | 3;

const WEEKDAYS = ["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"];
const SHORT = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];

export function parts(iso: string): { y: number; m: number; d: number } {
  const [y, m, d] = iso.split("-").map(Number);
  return { y, m, d };
}

export function weekday(iso: string): number {
  const { y, m, d } = parts(iso);
  return new Date(Date.UTC(y, m - 1, d)).getUTCDay();
}

export function addDays(iso: string, count: number): string {
  const { y, m, d } = parts(iso);
  return new Date(Date.UTC(y, m - 1, d + count)).toISOString().slice(0, 10);
}

function lastDay(year: number, month: number): number {
  return new Date(Date.UTC(year, month, 0)).getUTCDate();
}

function daysBetween(from: string, to: string): number {
  const start = parts(from);
  const end = parts(to);
  return Math.round((Date.UTC(end.y, end.m - 1, end.d) - Date.UTC(start.y, start.m - 1, start.d)) / 86400000);
}

function monthsBetween(from: string, to: string): number {
  const start = parts(from);
  const end = parts(to);
  return (end.y - start.y) * 12 + (end.m - start.m);
}

function validDay(isoDate: string): boolean {
  const { y, m, d } = parts(isoDate);
  return m >= 1 && m <= 12 && d >= 1 && d <= lastDay(y, m);
}

function shiftMonths(anchor: string, count: number): string {
  const { y, m, d } = parts(anchor);
  const cursor = new Date(Date.UTC(y, m - 1 + count, 1));
  const year = cursor.getUTCFullYear();
  const month = cursor.getUTCMonth() + 1;
  return iso(year, month, Math.min(d, lastDay(year, month)));
}

function shiftYears(anchor: string, count: number): string {
  const { y, m, d } = parts(anchor);
  const year = y + count;
  return iso(year, m, Math.min(d, lastDay(year, m)));
}

type Every = { count: number; unit: "day" | "week" | "month" | "year"; anchor: string };

function everyOf(rule: string): Every | null {
  const match = /^every:(\d+):(day|week|month|year):(\d{4}-\d{2}-\d{2})$/.exec(rule);
  if (!match || !validDay(match[3])) return null;
  const count = Number(match[1]);
  if (count < 1 || count > 99) return null;
  return { count, unit: match[2] as Every["unit"], anchor: match[3] };
}

function hitsEvery(every: Every, day: string): boolean {
  if (day < every.anchor) return false;
  if (every.unit === "day" || every.unit === "week") {
    const span = every.unit === "week" ? every.count * 7 : every.count;
    return daysBetween(every.anchor, day) % span === 0;
  }
  if (every.unit === "month") {
    const diff = monthsBetween(every.anchor, day);
    if (diff < 0 || diff % every.count !== 0) return false;
    const { y, m, d } = parts(day);
    return d === Math.min(parts(every.anchor).d, lastDay(y, m));
  }
  const diff = parts(day).y - parts(every.anchor).y;
  if (diff < 0 || diff % every.count !== 0) return false;
  const { y, m, d } = parts(day);
  const want = parts(every.anchor);
  return m === want.m && d === Math.min(want.d, lastDay(y, m));
}

function nextEvery(every: Every, from: string): string {
  if (from < every.anchor) return every.anchor;
  if (every.unit === "day" || every.unit === "week") {
    const span = every.unit === "week" ? every.count * 7 : every.count;
    const steps = Math.floor(daysBetween(every.anchor, from) / span) + 1;
    return addDays(every.anchor, steps * span);
  }
  if (every.unit === "month") {
    const diff = Math.max(0, monthsBetween(every.anchor, from));
    const k = Math.floor(diff / every.count) * every.count;
    let cursor = shiftMonths(every.anchor, k);
    if (cursor <= from) cursor = shiftMonths(every.anchor, k + every.count);
    if (cursor <= from) cursor = shiftMonths(every.anchor, k + every.count * 2);
    return cursor;
  }
  const diff = Math.max(0, parts(from).y - parts(every.anchor).y);
  const k = Math.floor(diff / every.count) * every.count;
  let cursor = shiftYears(every.anchor, k);
  if (cursor <= from) cursor = shiftYears(every.anchor, k + every.count);
  if (cursor <= from) cursor = shiftYears(every.anchor, k + every.count * 2);
  return cursor;
}

function previousEvery(every: Every, from: string): string | null {
  if (from <= every.anchor) return null;
  if (every.unit === "day" || every.unit === "week") {
    const span = every.unit === "week" ? every.count * 7 : every.count;
    const steps = Math.floor((daysBetween(every.anchor, from) - 1) / span);
    return addDays(every.anchor, steps * span);
  }
  if (every.unit === "month") {
    const diff = monthsBetween(every.anchor, from);
    const k = Math.floor(diff / every.count) * every.count;
    let cursor = shiftMonths(every.anchor, k);
    if (cursor >= from) cursor = shiftMonths(every.anchor, k - every.count);
    return cursor < every.anchor ? null : cursor;
  }
  const diff = parts(from).y - parts(every.anchor).y;
  const k = Math.floor(diff / every.count) * every.count;
  let cursor = shiftYears(every.anchor, k);
  if (cursor >= from) cursor = shiftYears(every.anchor, k - every.count);
  return cursor < every.anchor ? null : cursor;
}

export function iso(year: number, month: number, day: number): string {
  return `${year}-${String(month).padStart(2, "0")}-${String(day).padStart(2, "0")}`;
}

export function normalizeRepeat(value: unknown): string | null {
  if (typeof value !== "string") return null;
  const text = value.trim().toLowerCase();
  if (text === "daily" || text === "daily:2" || text === "weekdays") return text;
  const monthly = /^monthly:(\d{1,2})$/.exec(text);
  if (monthly) {
    const day = Number(monthly[1]);
    if (day >= 1 && day <= 31) return `monthly:${day}`;
    return null;
  }
  const every = /^every:(\d+):(day|week|month|year):(\d{4}-\d{2}-\d{2})$/.exec(text);
  if (every) return everyOf(text) ? text : null;
  const days = /^days:([0-6](?:,[0-6])*)$/.exec(text);
  if (!days) return null;
  const list = [...new Set(days[1].split(",").map(Number))].sort((a, b) => a - b);
  if (list.length === 7) return "daily";
  if (list.join(",") === "1,2,3,4,5") return "weekdays";
  return `days:${list.join(",")}`;
}

export function habitTarget(repeat: string | null): number {
  return repeat === "daily:2" ? 2 : 1;
}

export function repeatLabel(repeat: string | null): string {
  const rule = normalizeRepeat(repeat ?? "") ?? "daily";
  if (rule === "daily:2") return "Twice a day";
  if (rule === "daily") return "Every day";
  if (rule === "weekdays") return "Weekdays";
  if (rule.startsWith("monthly:")) return "Every month";
  const every = everyOf(rule);
  if (every) {
    const noun = every.unit;
    if (every.count === 1) return `Every ${noun}`;
    return `Every ${every.count} ${noun}s`;
  }
  const nums = rule.slice(5).split(",").map(Number);
  if (nums.length === 1) return `Every ${WEEKDAYS[nums[0]]}`;
  if (nums.length === 2) return `Every ${SHORT[nums[0]]} and ${SHORT[nums[1]]}`;
  return `Every ${nums.slice(0, -1).map((day) => SHORT[day]).join(", ")} and ${SHORT[nums[nums.length - 1]]}`;
}

export function priorityLabel(priority: number): string | null {
  if (priority >= 3) return "High";
  if (priority === 2) return "Medium";
  if (priority === 1) return "Low";
  return null;
}

export function occursOn(repeat: string | null, day: string): boolean {
  const rule = normalizeRepeat(repeat ?? "") ?? "daily";
  if (rule === "daily" || rule === "daily:2") return true;
  const current = weekday(day);
  if (rule === "weekdays") return current >= 1 && current <= 5;
  if (rule.startsWith("days:")) return rule.slice(5).split(",").map(Number).includes(current);
  if (rule.startsWith("monthly:")) {
    const want = Number(rule.slice(8));
    const { y, m, d } = parts(day);
    return d === Math.min(want, lastDay(y, m));
  }
  const every = everyOf(rule);
  if (every) return hitsEvery(every, day);
  return true;
}

export function nextAfter(repeat: string, from: string): string {
  const rule = normalizeRepeat(repeat) ?? "daily";
  if (rule === "daily" || rule === "daily:2") return addDays(from, 1);
  if (rule === "weekdays" || rule.startsWith("days:")) {
    const allowed = rule === "weekdays" ? new Set([1, 2, 3, 4, 5]) : new Set(rule.slice(5).split(",").map(Number));
    let cursor = addDays(from, 1);
    for (let step = 0; step < 7; step += 1) {
      if (allowed.has(weekday(cursor))) return cursor;
      cursor = addDays(cursor, 1);
    }
    return cursor;
  }
  if (rule.startsWith("monthly:")) {
    const want = Number(rule.slice(8));
    let { y, m, d } = parts(from);
    const target = Math.min(want, lastDay(y, m));
    if (target > d) return iso(y, m, target);
    m += 1;
    if (m > 12) {
      m = 1;
      y += 1;
    }
    return iso(y, m, Math.min(want, lastDay(y, m)));
  }
  const every = everyOf(rule);
  if (every) return nextEvery(every, from);
  return addDays(from, 1);
}

export function onOrAfter(repeat: string, from: string): string {
  if (occursOn(repeat, from)) return from;
  return nextAfter(repeat, from);
}

export function daysOf(repeat: string | null): number[] {
  if (!repeat) return [];
  const rule = normalizeRepeat(repeat);
  if (!rule) return [];
  if (rule === "daily" || rule === "daily:2") return [0, 1, 2, 3, 4, 5, 6];
  if (rule === "weekdays") return [1, 2, 3, 4, 5];
  if (rule.startsWith("days:")) return rule.slice(5).split(",").map(Number);
  return [];
}

export function repeatFromDays(days: number[]): string | null {
  const list = [...new Set(days)].sort((a, b) => a - b);
  if (list.length === 0) return null;
  return normalizeRepeat(`days:${list.join(",")}`);
}

export const REMIND_EARLY = [0, 5, 15, 30, 60, 1440] as const;

export function normalizeClock(value: unknown): string | null {
  if (typeof value !== "string") return null;
  const match = /^([01]\d|2[0-3]):([0-5]\d)$/.exec(value.trim());
  if (!match) return null;
  return `${match[1]}:${match[2]}`;
}

export function normalizeEarly(value: unknown): number | null {
  const number = typeof value === "number" ? value : typeof value === "string" && value.trim() !== "" ? Number(value) : Number.NaN;
  if (!Number.isInteger(number) || !REMIND_EARLY.includes(number as (typeof REMIND_EARLY)[number])) return null;
  return number;
}

export function clockLabel(time: string): string {
  const [hour, minute] = time.split(":").map(Number);
  const suffix = hour >= 12 ? "PM" : "AM";
  const shown = hour % 12 || 12;
  return `${shown}:${String(minute).padStart(2, "0")} ${suffix}`;
}

export function earlyLabel(early: number): string {
  if (early === 0) return "On time";
  if (early === 60) return "1 hour early";
  if (early === 1440) return "1 day early";
  return `${early} min early`;
}

export function remindLabel(time: string | null, early: number | null): string | null {
  if (!time || early == null) return null;
  if (early === 0) return clockLabel(time);
  return `${clockLabel(time)} · ${earlyLabel(early)}`;
}

export function fireAt(anchor: string, time: string, early: number): { day: string; time: string } {
  const [hour, minute] = time.split(":").map(Number);
  let total = hour * 60 + minute - early;
  let day = anchor;
  while (total < 0) {
    total += 1440;
    day = addDays(day, -1);
  }
  return {
    day,
    time: `${String(Math.floor(total / 60)).padStart(2, "0")}:${String(total % 60).padStart(2, "0")}`,
  };
}

function previousScheduled(repeat: string | null, day: string): string {
  const every = everyOf(normalizeRepeat(repeat ?? "") ?? "");
  if (every) return previousEvery(every, day) ?? day;
  let cursor = addDays(day, -1);
  for (let step = 0; step < 400; step += 1) {
    if (occursOn(repeat, cursor)) return cursor;
    cursor = addDays(cursor, -1);
  }
  return cursor;
}

export function habitStats(repeat: string | null, marks: string[], today: string): { streak: number; best: number; total: number } {
  const marked = new Set(marks);
  const start = occursOn(repeat, today) && marked.has(today) ? today : previousScheduled(repeat, today);
  let streak = 0;
  let cursor = start;
  for (let step = 0; step < 2000; step += 1) {
    if (!marked.has(cursor)) break;
    streak += 1;
    const earlier = previousScheduled(repeat, cursor);
    if (earlier >= cursor) break;
    cursor = earlier;
  }
  let best = 0;
  if (marks.length > 0) {
    let run = 0;
    let walk = [...marks].sort()[0];
    while (walk <= today) {
      if (occursOn(repeat, walk)) {
        if (marked.has(walk)) run += 1;
        else if (walk !== today) run = 0;
        if (run > best) best = run;
      }
      walk = addDays(walk, 1);
    }
  }
  if (streak > best) best = streak;
  return { streak, best, total: marks.length };
}
