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

export function iso(year: number, month: number, day: number): string {
  return `${year}-${String(month).padStart(2, "0")}-${String(day).padStart(2, "0")}`;
}

export function normalizeRepeat(value: unknown): string | null {
  if (typeof value !== "string") return null;
  const text = value.trim().toLowerCase();
  if (text === "daily" || text === "weekdays") return text;
  const monthly = /^monthly:(\d{1,2})$/.exec(text);
  if (monthly) {
    const day = Number(monthly[1]);
    if (day >= 1 && day <= 31) return `monthly:${day}`;
    return null;
  }
  const days = /^days:([0-6](?:,[0-6])*)$/.exec(text);
  if (!days) return null;
  const list = [...new Set(days[1].split(",").map(Number))].sort((a, b) => a - b);
  if (list.length === 7) return "daily";
  if (list.join(",") === "1,2,3,4,5") return "weekdays";
  return `days:${list.join(",")}`;
}

export function repeatLabel(repeat: string | null): string {
  const rule = normalizeRepeat(repeat ?? "") ?? "daily";
  if (rule === "daily") return "Every day";
  if (rule === "weekdays") return "Weekdays";
  if (rule.startsWith("monthly:")) return "Every month";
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
  if (rule === "daily") return true;
  const current = weekday(day);
  if (rule === "weekdays") return current >= 1 && current <= 5;
  if (rule.startsWith("days:")) return rule.slice(5).split(",").map(Number).includes(current);
  if (rule.startsWith("monthly:")) {
    const want = Number(rule.slice(8));
    const { y, m, d } = parts(day);
    return d === Math.min(want, lastDay(y, m));
  }
  return true;
}

export function nextAfter(repeat: string, from: string): string {
  const rule = normalizeRepeat(repeat) ?? "daily";
  if (rule === "daily") return addDays(from, 1);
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
  if (rule === "daily") return [0, 1, 2, 3, 4, 5, 6];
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
