import { addDays, iso, normalizeClock, normalizeEarly, normalizeRepeat, parts, weekday, type Priority } from "./schedule.ts";

export type Kind = "task" | "habit";
export type MarkField = "date" | "priority" | "repeat" | "group" | "notes" | "kind" | "remind";
export type Mark = { start: number; end: number; field: MarkField };

export type Draft = {
  title: string;
  notes: string;
  dueOn: string | null;
  priority: Priority;
  repeat: string | null;
  group: string | null;
  remindAt: string | null;
  remindEarly: number | null;
  heard: { date: boolean; priority: boolean; repeat: boolean; group: boolean; notes: boolean; kind: boolean; remind: boolean };
  kind: Kind;
  marks: Mark[];
};

const DAY =
  "(?:sun(?:day)?|mon(?:day)?|tue(?:s(?:day)?)?|wed(?:nesday)?|thu(?:rs(?:day)?)?|fri(?:day)?|sat(?:urday)?)";
const MONTH =
  "jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?";

const DAY_INDEX: Record<string, number> = {
  sun: 0, sunday: 0, mon: 1, monday: 1, tue: 2, tues: 2, tuesday: 2, wed: 3, wednesday: 3,
  thu: 4, thurs: 4, thursday: 4, fri: 5, friday: 5, sat: 6, saturday: 6,
};

const MONTH_INDEX: Record<string, number> = {
  jan: 0, january: 0, feb: 1, february: 1, mar: 2, march: 2, apr: 3, april: 3, may: 4,
  jun: 5, june: 5, jul: 6, july: 6, aug: 7, august: 7, sep: 8, sept: 8, september: 8,
  oct: 9, october: 9, nov: 10, november: 10, dec: 11, december: 11,
};

const META = new Set([
  "today", "tonight", "tomorrow", "tmr", "tmrw", "daily", "everyday", "every", "each",
  "weekdays", "weekly", "monthly", "weekend", "week", "month", "habit", "priority",
  "high", "medium", "low", "urgent", "important", "inbox",
  ...Object.keys(DAY_INDEX),
]);

type Hit = { start: number; end: number; field: MarkField; rank: number; role?: "time" | "early"; apply: (draft: Work) => void };
type Work = {
  dueOn: string | null;
  priority: Priority;
  repeat: string | null;
  group: string | null;
  inbox: boolean;
  asHabit: boolean;
  remindAt: string | null;
  remindEarly: number | null;
  heard: Draft["heard"];
};

export function parse(text: string, options: { today: string; groups?: string[]; prefer?: Kind | "auto" }): Draft {
  const prefer = options.prefer ?? "auto";
  const groups = [...(options.groups ?? [])].sort((a, b) => b.length - a.length);
  const newline = text.indexOf("\n");
  const head = newline === -1 ? text : text.slice(0, newline);
  let notes = newline === -1 ? "" : text.slice(newline + 1).trim();
  const work: Work = {
    dueOn: null,
    priority: 0,
    repeat: null,
    group: null,
    inbox: false,
    asHabit: false,
    remindAt: null,
    remindEarly: null,
    heard: { date: false, priority: false, repeat: false, group: false, notes: false, kind: false, remind: false },
  };
  const occupied = new Array<boolean>(text.length).fill(false);
  const colon = findColon(head);
  if (colon > 0 && head.slice(colon + 1).trim()) {
    const extra = head.slice(colon + 1).trim();
    notes = notes ? `${extra}\n${notes}` : extra;
    occupy(occupied, colon, head.length);
    work.heard.notes = true;
  }
  if (newline !== -1 && text.slice(newline + 1).trim()) {
    occupy(occupied, newline, text.length);
    work.heard.notes = true;
  }

  const hits: Hit[] = [];
  if (colon === -1) collect(head, hits, options.today, groups);
  else collect(head.slice(0, colon), hits, options.today, groups);
  let chosen = choose(hits, occupied);
  if (!chosen.some((hit) => hit.role === "time")) chosen = chosen.filter((hit) => hit.role !== "early");
  for (const field of ["date", "repeat", "priority", "group", "kind", "remind"] as const) {
    for (const hit of chosen.filter((item) => item.field === field)) hit.apply(work);
  }
  if (work.remindAt && work.remindEarly == null) work.remindEarly = 0;
  if (!work.remindAt) work.remindEarly = null;

  const marks: Mark[] = chosen.map((hit) => ({ start: hit.start, end: hit.end, field: hit.field }));
  if (work.heard.notes && colon > 0) marks.push({ start: colon, end: head.length, field: "notes" });

  const kind: Kind = work.asHabit || prefer === "habit" ? "habit" : "task";
  return {
    title: titleFrom(text, marks),
    notes,
    dueOn: work.dueOn,
    priority: work.priority,
    repeat: work.repeat,
    group: work.inbox ? null : work.group,
    remindAt: work.remindAt,
    remindEarly: work.remindEarly,
    heard: work.heard,
    kind,
    marks,
  };
}

export function omit(text: string, marks: Mark[], fields: MarkField | MarkField[]): string {
  const wanted = new Set(Array.isArray(fields) ? fields : [fields]);
  const drop = marks.filter((mark) => wanted.has(mark.field)).sort((a, b) => a.start - b.start);
  if (drop.length === 0) return text;
  let out = "";
  let cursor = 0;
  for (const mark of drop) {
    out += text.slice(cursor, mark.start);
    cursor = Math.max(cursor, mark.end);
  }
  out += text.slice(cursor);
  return out
    .split("\n")
    .map((line) => line.replace(/[ \t]{2,}/g, " ").replace(/^[ \t]+|[ \t]+$/g, ""))
    .join("\n")
    .trim();
}

function collect(head: string, hits: Hit[], today: string, groups: string[]) {
  const add = (start: number, end: number, field: MarkField, rank: number, apply: (draft: Work) => void, role?: "time" | "early") => {
    if (end > start) hits.push({ start, end, field, rank, role, apply });
  };
  const patterns: Array<{ re: RegExp; field: MarkField; rank: number; apply: (match: RegExpExecArray, draft: Work) => void }> = [
    { re: /\b(?:twice\s+(?:(?:a|per|each)\s+day|daily)|2\s+times\s+(?:a|per)\s+day)\b/gi, field: "repeat", rank: 6, apply: (_match, draft) => setRepeat(draft, "daily:2", true) },
    { re: /\b(?:every\s+single\s+day|every\s+day|each\s+day|everyday|every\s+morning|every\s+evening|every\s+night|daily)\b/gi, field: "repeat", rank: 4, apply: (_match, draft) => setRepeat(draft, "daily", true) },
    { re: /\b(?:every\s+weekday|each\s+weekday|weekdays|every\s+workday|on\s+weekdays)\b/gi, field: "repeat", rank: 4, apply: (_match, draft) => setRepeat(draft, "weekdays", true) },
    { re: new RegExp(`\\bevery\\s+(${DAY}(?:\\s*(?:,|and|&)\\s*${DAY})*)\\b`, "gi"), field: "repeat", rank: 5, apply: (match, draft) => setRepeat(draft, daysRule(match[1]), true) },
    { re: /\bevery\s+(\d+)\s+(day|week|month|year)s?\b/gi, field: "repeat", rank: 5, apply: (match, draft) => setRepeat(draft, `every:${Number(match[1])}:${match[2].toLowerCase()}:${draft.dueOn ?? today}`, false) },
    { re: /\bevery\s+other\s+(day|week|month|year)\b/gi, field: "repeat", rank: 5, apply: (match, draft) => setRepeat(draft, `every:2:${match[1].toLowerCase()}:${draft.dueOn ?? today}`, false) },
    { re: /\b(?:every\s+week|each\s+week|weekly)\b/gi, field: "repeat", rank: 3, apply: (_match, draft) => setRepeat(draft, `days:${weekday(draft.dueOn ?? today)}`, false) },
    { re: /\b(?:every\s+month|each\s+month|monthly)\b/gi, field: "repeat", rank: 3, apply: (_match, draft) => setRepeat(draft, `monthly:${Number((draft.dueOn ?? today).slice(8))}`, false) },
    { re: /\b(?:today|tonight)\b/gi, field: "date", rank: 3, apply: (_match, draft) => setDate(draft, today) },
    { re: /\b(?:tomorrow|tmrw|tmr|tomm?orow)\b/gi, field: "date", rank: 3, apply: (_match, draft) => setDate(draft, addDays(today, 1)) },
    { re: /\bnext\s+week\b/gi, field: "date", rank: 3, apply: (_match, draft) => setDate(draft, addDays(today, 7)) },
    { re: /\bin\s+a\s+day\b/gi, field: "date", rank: 3, apply: (_match, draft) => setDate(draft, addDays(today, 1)) },
    { re: /\bin\s+a\s+week\b/gi, field: "date", rank: 3, apply: (_match, draft) => setDate(draft, addDays(today, 7)) },
    { re: /\bin\s+(\d+)\s+days?\b/gi, field: "date", rank: 4, apply: (match, draft) => setDate(draft, addDays(today, Number(match[1]))) },
    { re: /\bin\s+(\d+)\s+weeks?\b/gi, field: "date", rank: 4, apply: (match, draft) => setDate(draft, addDays(today, Number(match[1]) * 7)) },
    { re: /\b(?:this\s+)?weekend\b/gi, field: "date", rank: 3, apply: (_match, draft) => setDate(draft, weekend(today)) },
    { re: new RegExp(`\\bnext\\s+(${DAY})\\b`, "gi"), field: "date", rank: 4, apply: (match, draft) => setDate(draft, namedDay(today, DAY_INDEX[match[1].toLowerCase()], true)) },
    { re: new RegExp(`\\bthis\\s+(${DAY})\\b`, "gi"), field: "date", rank: 4, apply: (match, draft) => setDate(draft, namedDay(today, DAY_INDEX[match[1].toLowerCase()], false)) },
    { re: new RegExp(`\\b(${DAY})\\b`, "gi"), field: "date", rank: 3, apply: (match, draft) => setDate(draft, namedDay(today, DAY_INDEX[match[1].toLowerCase()], false)) },
    { re: new RegExp(`\\b(${MONTH})\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,?\\s*(\\d{4}))?\\b`, "gi"), field: "date", rank: 5, apply: (match, draft) => setDate(draft, monthDay(today, MONTH_INDEX[match[1].toLowerCase()], Number(match[2]), match[3])) },
    { re: new RegExp(`\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(${MONTH})(?:,?\\s*(\\d{4}))?\\b`, "gi"), field: "date", rank: 5, apply: (match, draft) => setDate(draft, monthDay(today, MONTH_INDEX[match[2].toLowerCase()], Number(match[1]), match[3])) },
    { re: /\b(\d{1,2})\/(\d{1,2})(?:\/(\d{2,4}))?\b/g, field: "date", rank: 4, apply: (match, draft) => setDate(draft, slashDay(today, Number(match[1]), Number(match[2]), match[3])) },
    { re: /\b(?:on\s+)?the\s+(\d{1,2})(?:st|nd|rd|th)\b/gi, field: "date", rank: 3, apply: (match, draft) => setDate(draft, dayOfMonth(today, Number(match[1]))) },
    { re: /\b(?:priority\s+(high|medium|low|urgent|important)|(high|medium|low|urgent|important)\s+priority)\b/gi, field: "priority", rank: 4, apply: (match, draft) => setPriority(draft, match[1] || match[2]) },
    { re: /\bp([1-4])\b/gi, field: "priority", rank: 4, apply: (match, draft) => setPriority(draft, `p${match[1]}`) },
    { re: /!(?:!+|high|urgent|medium|low|[1-3])\b/gi, field: "priority", rank: 4, apply: (match, draft) => setPriority(draft, match[0]) },
    { re: /\b(?:as\s+a\s+habit|habit)\b/gi, field: "kind", rank: 2, apply: (match, draft) => {
      if (match.index == null) return;
      const trailing = head.slice(match.index).trim().toLowerCase() === match[0].toLowerCase();
      if (!trailing && match[0].toLowerCase() !== "as a habit") return;
      draft.asHabit = true;
      draft.heard.kind = true;
    } },
  ];

  for (const pattern of patterns) {
    pattern.re.lastIndex = 0;
    let match = pattern.re.exec(head);
    while (match) {
      const found = match;
      const start = found.index;
      const end = start + found[0].length;
      const trailing = head.slice(start).trim().toLowerCase() === found[0].toLowerCase();
      if (pattern.field !== "kind" || found[0].toLowerCase() === "as a habit" || trailing) {
        add(start, end, pattern.field, pattern.rank, (draft) => pattern.apply(found, draft));
      }
      match = pattern.re.exec(head);
    }
  }

  collectBarePriority(head, hits, groups);
  collectGroups(head, hits, groups);
  collectTimes(head, hits);
}

function collectBarePriority(head: string, hits: Hit[], groups: string[]) {
  const re = /\b(high|medium|low|urgent|important)\b/gi;
  let match = re.exec(head);
  while (match) {
    const start = match.index;
    const end = start + match[0].length;
    const previous = head.slice(0, start).match(/([a-z]+)\s*$/i)?.[1]?.toLowerCase();
    const blocked = previous === "very" || previous === "too" || previous === "so" || previous === "a" || previous === "the" || previous === "really";
    const word = match[1];
    const whole = head.trim().toLowerCase() === word.toLowerCase();
    if (!blocked && !whole && priorityCanStand(head, end, groups)) {
      hits.push({ start, end, field: "priority", rank: 2, apply: (draft) => setPriority(draft, word) });
    }
    match = re.exec(head);
  }
}

function priorityCanStand(head: string, end: number, groups: string[]): boolean {
  const rest = head.slice(end);
  if (!rest.trim()) return true;
  const next = rest.match(/^\s+([a-z0-9]+)/i)?.[1]?.toLowerCase();
  if (!next || META.has(next)) return Boolean(next);
  if (next !== "in" && next !== "for" && next !== "on") return false;
  const after = rest.replace(/^\s+(?:in|for|on)\s+/i, "");
  if (/^inbox\b/i.test(after)) return true;
  return groups.some((name) => new RegExp(`^${name.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")}\\b`, "i").test(after));
}

function collectTimes(head: string, hits: Hit[]) {
  const add = (start: number, end: number, role: "time" | "early", rank: number, apply: (draft: Work) => void) => {
    hits.push({ start, end, field: "remind", rank, role, apply });
  };
  const clocks: Array<{ re: RegExp; rank: number; apply: (match: RegExpExecArray) => string | null }> = [
    { re: /\b(?:at\s+|by\s+|@\s*)?(noon|midnight)\b/gi, rank: 5, apply: (match) => (match[1].toLowerCase() === "noon" ? "12:00" : "00:00") },
    { re: /\b(?:at\s+|by\s+|@\s*)?(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)\b/gi, rank: 6, apply: (match) => clockFrom(Number(match[1]), match[2] ? Number(match[2]) : 0, match[3]) },
    { re: /\b(?:at\s+|by\s+|@\s*)?(\d{1,2}):(\d{2})\b/g, rank: 5, apply: (match) => clockFrom(Number(match[1]), Number(match[2])) },
    { re: /\bat\s+(\d{1,2})\b/gi, rank: 3, apply: (match) => clockFrom(Number(match[1]), 0) },
  ];
  for (const clock of clocks) {
    clock.re.lastIndex = 0;
    let match = clock.re.exec(head);
    while (match) {
      const found = match;
      const time = clock.apply(found);
      if (time) add(found.index, found.index + found[0].length, "time", clock.rank, (draft) => setTime(draft, time));
      match = clock.re.exec(head);
    }
  }
  const early: Array<{ re: RegExp; minutes: (match: RegExpExecArray) => number | null }> = [
    { re: /\b(\d+)\s*(?:minutes?|mins?)\s+early\b/gi, minutes: (match) => Number(match[1]) },
    { re: /\bhalf\s+an\s+hour\s+early\b/gi, minutes: () => 30 },
    { re: /\b(?:an|one|1)\s+hour\s+early\b/gi, minutes: () => 60 },
    { re: /\b(\d+)\s+hours?\s+early\b/gi, minutes: (match) => Number(match[1]) * 60 },
    { re: /\b(?:a|one|1)\s+day\s+early\b/gi, minutes: () => 1440 },
  ];
  for (const pattern of early) {
    pattern.re.lastIndex = 0;
    let match = pattern.re.exec(head);
    while (match) {
      const found = match;
      const minutes = normalizeEarly(pattern.minutes(found));
      if (minutes != null) add(found.index, found.index + found[0].length, "early", 4, (draft) => setEarly(draft, minutes));
      match = pattern.re.exec(head);
    }
  }
}

function collectGroups(head: string, hits: Hit[], groups: string[]) {
  const inbox = [
    /\B#inbox\b/gi,
    /\b(?:in|for)\s+inbox\b/gi,
  ];
  for (const re of inbox) {
    let match = re.exec(head);
    while (match) {
      const start = match.index;
      const end = start + match[0].length;
      hits.push({ start, end, field: "group", rank: 4, apply: (draft) => setGroup(draft, null, true) });
      match = re.exec(head);
    }
  }
  if (new RegExp(`(?:^|\\s)inbox\\s*$`, "i").test(head) && !/\binbox\s*$/i.test(head.slice(0, head.search(/\sinbox\s*$/i)))) {
    const match = head.match(/(?:^|\s)inbox\s*$/i);
    if (match?.index != null && head.trim().toLowerCase() !== "inbox") {
      const start = match.index + (match[0].startsWith(" ") || match[0].startsWith("\t") ? 1 : 0);
      hits.push({ start, end: start + 5, field: "group", rank: 2, apply: (draft) => setGroup(draft, null, true) });
    }
  }
  for (const name of groups) {
    const escaped = name.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
    const forms = [
      new RegExp(`\\B#${escaped}\\b`, "gi"),
      new RegExp(`\\b(?:in|for)\\s+${escaped}\\b`, "gi"),
      new RegExp(`(?:^|\\s)${escaped}\\s*$`, "i"),
    ];
    forms.forEach((re, index) => {
      let match = re.exec(head);
      while (match) {
        let start = match.index;
        let end = start + match[0].length;
        if (index === 2) {
          if (head.trim().toLowerCase() === name.toLowerCase()) break;
          const lead = /^\s/.test(match[0]) ? 1 : 0;
          start += lead;
          end = start + name.length;
        }
        hits.push({ start, end, field: "group", rank: index === 2 ? 2 : 4, apply: (draft) => setGroup(draft, name, false) });
        if (index === 2) break;
        match = re.exec(head);
      }
    });
  }
}

function choose(hits: Hit[], occupied: boolean[]): Hit[] {
  const sorted = [...hits].sort((a, b) => a.start - b.start || b.rank - a.rank || b.end - a.end);
  const taken: Hit[] = [];
  for (const hit of sorted) {
    let blocked = false;
    for (let index = hit.start; index < hit.end; index += 1) {
      if (occupied[index]) blocked = true;
    }
    for (const other of taken) {
      if (hit.start < other.end && other.start < hit.end) blocked = true;
    }
    if (blocked) continue;
    taken.push(hit);
    for (let index = hit.start; index < hit.end; index += 1) occupied[index] = true;
  }
  return taken;
}

function setDate(draft: Work, value: string | null) {
  if (draft.heard.date || !value) return;
  draft.dueOn = value;
  draft.heard.date = true;
}

function setRepeat(draft: Work, rule: string | null, asHabit: boolean) {
  const next = rule ? normalizeRepeat(rule) : null;
  if (draft.heard.repeat || !next) return;
  draft.repeat = next;
  draft.asHabit = asHabit;
  draft.heard.repeat = true;
}

function setPriority(draft: Work, word: string) {
  if (draft.heard.priority) return;
  const value = word.toLowerCase();
  const high = value.includes("high") || value.includes("urgent") || value.includes("important") || value === "p1" || value.startsWith("!!") || value === "!1" || value === "!high" || value === "!urgent";
  const medium = value.includes("medium") || value === "p2" || value === "!2" || value === "!medium";
  const low = value.includes("low") || value === "p3" || value === "!3" || value === "!low";
  draft.priority = high ? 3 : medium ? 2 : low ? 1 : 0;
  draft.heard.priority = true;
}

function setTime(draft: Work, value: string | null) {
  const clock = value ? normalizeClock(value) : null;
  if (!clock || draft.remindAt) return;
  draft.remindAt = clock;
  draft.heard.remind = true;
}

function setEarly(draft: Work, minutes: number) {
  const early = normalizeEarly(minutes);
  if (early == null) return;
  draft.remindEarly = early;
}

function clockFrom(hour: number, minute: number, meridian?: string): string | null {
  if (!Number.isInteger(hour) || !Number.isInteger(minute) || minute < 0 || minute > 59) return null;
  let next = hour;
  if (meridian) {
    const pm = /^p/i.test(meridian.replace(/\./g, ""));
    if (hour < 1 || hour > 12) return null;
    next = hour % 12;
    if (pm) next += 12;
  } else if (hour < 0 || hour > 23) return null;
  return `${String(next).padStart(2, "0")}:${String(minute).padStart(2, "0")}`;
}

function setGroup(draft: Work, name: string | null, inbox: boolean) {
  if (draft.heard.group) return;
  draft.group = name;
  draft.inbox = inbox;
  draft.heard.group = true;
}

function titleFrom(text: string, marks: Mark[]): string {
  const chars = [...text];
  for (const mark of marks) {
    for (let index = mark.start; index < mark.end && index < chars.length; index += 1) chars[index] = " ";
  }
  return chars.join("").split("\n")[0].replace(/\s+/g, " ").replace(/^[\s,;:.!-]+|[\s,;:.!-]+$/g, "").trim();
}

function occupy(occupied: boolean[], start: number, end: number) {
  for (let index = start; index < end && index < occupied.length; index += 1) occupied[index] = true;
}

function findColon(head: string): number {
  for (let index = 0; index < head.length; index += 1) {
    if (head[index] !== ":") continue;
    const before = head[index - 1];
    const after = head[index + 1];
    if (before && /\d/.test(before) && after && /\d/.test(after)) continue;
    return index;
  }
  return -1;
}

function daysRule(list: string): string | null {
  const days = list.toLowerCase().split(/\s*(?:,|and|&)\s*/).map((word) => DAY_INDEX[word]).filter((day) => day != null);
  if (days.length === 0) return null;
  return `days:${[...new Set(days)].sort((a, b) => a - b).join(",")}`;
}

function namedDay(today: string, target: number, forceNext: boolean): string {
  let delta = (target - weekday(today) + 7) % 7;
  if (forceNext && delta === 0) delta = 7;
  return addDays(today, delta);
}

function weekend(today: string): string {
  const current = weekday(today);
  if (current === 6 || current === 0) return today;
  return addDays(today, 6 - current);
}

function monthDay(today: string, month: number, day: number, yearText?: string): string | null {
  if (day < 1 || day > 31) return null;
  const year = yearText ? Number(yearText.length === 2 ? `20${yearText}` : yearText) : parts(today).y;
  const date = safeDate(year, month + 1, day);
  if (!date) return null;
  if (!yearText && date < today) return safeDate(year + 1, month + 1, day);
  return date;
}

function slashDay(today: string, month: number, day: number, yearText?: string): string | null {
  if (month < 1 || month > 12) return null;
  return monthDay(today, month - 1, day, yearText);
}

function dayOfMonth(today: string, day: number): string | null {
  if (day < 1 || day > 31) return null;
  const { y, m, d } = parts(today);
  if (day === d) return today;
  if (day > d) return safeDate(y, m, day) ?? safeDate(y, m + 1, day);
  return safeDate(y, m + 1, day) ?? safeDate(y + 1, 1, day);
}

function safeDate(year: number, month: number, day: number): string | null {
  let y = year;
  let m = month;
  while (m > 12) {
    m -= 12;
    y += 1;
  }
  while (m < 1) {
    m += 12;
    y -= 1;
  }
  const last = new Date(Date.UTC(y, m, 0)).getUTCDate();
  if (day > last) return null;
  const value = iso(y, m, day);
  return value;
}
