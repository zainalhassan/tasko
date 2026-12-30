import { useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { clockLabel, habitTarget, occursOn } from "../../shared/schedule.ts";
import { api, type Habit, type Task } from "./api";
import { HabitCard, OverdueStrip, TaskCard } from "./board";
import type { Snack } from "./chrome";
import { failure, muteHabitReminder } from "./data";
import type { Reorder } from "./gestures";
import { isChecked } from "./shared-completion";
import { localDay, reducedMotion } from "./util";

type Entry = {
  item: Habit | Task;
  time?: string;
  minute?: number;
  key: string;
  done: boolean;
};

function entry(item: Habit | Task, date: string): Entry {
  const time = item.dayTimes?.[date] ?? item.remindAt ?? undefined;
  const minute = time ? Number(time.slice(0, 2)) * 60 + Number(time.slice(3)) : undefined;
  return { item, key: ("dueOn" in item ? "task-" : "habit-") + item.id, done: isChecked(item), time, minute };
}

function countdown(minutes: number) {
  if (minutes === 0) return "now";
  if (minutes < 60) return `in ${minutes} min`;
  return `in ${Math.floor(minutes / 60)}h${minutes % 60 ? " " + minutes % 60 + "m" : ""}`;
}
const currentMinute = () => new Date().getHours() * 60 + new Date().getMinutes();
const clock = (minute: number) => [Math.floor(minute / 60) % 24, minute % 60].map(n => String(n).padStart(2, "0")).join(":");
const period = (minute?: number) => minute == null ? "Anytime" : minute < 360 ? "Overnight" : minute < 720 ? "Morning" : minute < 1020 ? "Afternoon" : "Evening";
const snap = (minute: number) => Math.min(1425, Math.max(0, Math.round(minute / 15) * 15));

function DayStrip({ rows, now, next, cutoff }: { rows: Entry[]; now?: number; next?: Entry; cutoff: number }) {
  const done = rows.filter(r => r.done).length;
  const anytime = rows.filter(r => !r.done && r.minute == null).length;
  const late = rows.filter(r => !r.done && r.minute != null && r.minute < cutoff).length;
  const upcoming = rows.length - done - anytime - late;
  function jump(row: Entry) {
    const target = document.getElementById("agenda-" + row.key);
    target?.scrollIntoView({ behavior: reducedMotion() ? "instant" : "smooth", block: "center" });
    target?.focus({ preventScroll: true });
  }
  const timed = rows.filter(r => r.minute != null);
  const start = Math.floor(Math.min(360, now ?? 360, timed[0]?.minute ?? 360) / 60) * 60;
  const end = Math.ceil(Math.max(1320, now ?? 0, timed.at(-1)?.minute ?? 0) / 60) * 60;
  const x = (minute: number) => 100 * (minute - start) / (end - start);
  const rail = useRef<HTMLDivElement>(null);
  const [width, setWidth] = useState(320);
  useEffect(() => {
    if (!rail.current) return;
    const observer = new ResizeObserver(([box]) => setWidth(box.contentRect.width));
    observer.observe(rail.current);
    return () => observer.disconnect();
  }, [timed.length > 0]);
  const groups: Entry[][] = [];
  for (const row of timed) {
    const group = groups.at(-1);
    if (group && (x(row.minute!) - x(group[0].minute!)) * width < 4000) group.push(row);
    else groups.push([row]);
  }
  return <figure className="day-strip" data-picture="" aria-label="Day schedule">
    <figcaption>Your day <span>{done} of {rows.length} done</span></figcaption>
    {next ? <button type="button" className="day-next" onClick={() => jump(next)}>
      <span>Up next · {clockLabel(next.time!)}{now != null && <span>{countdown(next.minute! - now)}</span>}</span>
      <strong>{next.item.title}</strong>
    </button> : <p>{!rows.length ? "Nothing scheduled" : done === rows.length ? "All done" :
      late ? "No more upcoming reminders" : "Only anytime items left"}</p>}
    {!!timed.length && <>
      <div className="day-rail" ref={rail}>
        {now != null && <span className="day-now" style={{ left: x(now) + "%" }} aria-label={"Now " + clockLabel(clock(now))}>Now</span>}
        {groups.map(group => {
          const target = group.find(r => r === next) ?? group[0];
          const visible = group.slice(0, 3);
          if (!visible.includes(target)) visible[2] = target;
          const center = (x(group[0].minute!) + x(group[group.length - 1].minute!)) / 2;
          const levels = [-Infinity, -Infinity, -Infinity];
          return <button type="button" key={group[0].key} style={{ left: center + "%" }}
            aria-label={group.map(r => clockLabel(r.time!) + " " + r.item.title +
              (r.done ? ", done" : r.minute! < cutoff ? ", past due" : "")).join(", ")}
            onClick={() => jump(target)}>
            {visible.map(row => {
              const past = !row.done && row.minute! < cutoff;
              const offset = (x(row.minute!) - center) * width / 100;
              const level = levels.findIndex(last => offset - last >= 16);
              levels[level] = offset;
              return <i key={row.key} aria-hidden="true" data-type={"dueOn" in row.item ? "task" : "habit"}
                style={{ transform: `translate(${offset}px, ${[0, -15, 15][level]}px)` }}
                data-checked={row.done || undefined} data-late={past || undefined} data-next={row === next || undefined}>
                {row.done ? "✓" : past ? "!" : ""}
              </i>;
            })}
            {group.length > 3 && <small>+{group.length - 3}</small>}
          </button>;
        })}
      </div>
      <div className="day-ticks">{[0, 1, 2, 3, 4].map(i => <span key={i}>{clockLabel(clock(start + (end - start) * i / 4)).replace(":00", "")}</span>)}</div>
    </>}
    {done < rows.length && <div className="day-counts">
      <span data-late={late > 0 || undefined}>{late} past due</span><span>{upcoming} upcoming</span><span>{anytime} anytime</span>
    </div>}
  </figure>;
}

function TimeControl({ row, enabled, save }: { row: Entry; enabled: boolean; save: (time: string) => void }) {
  const input = useRef<HTMLInputElement>(null);
  return <label className="agenda-time">
    {row.time ? clockLabel(row.time) : enabled ? "Set time" : "Anytime"}
    {enabled && <input type="time" aria-label={"Set time for " + row.item.title} ref={input}
      value={row.time ?? ""} onClick={() => input.current?.showPicker?.()}
      onChange={e => { if (e.target.value) save(e.target.value); }} />}
  </label>;
}

type Props = {
  date: string; today: string; tasks: Task[]; habits: Habit[];
  onTask: (task: Task) => void; onHabit: (habit: Habit) => void;
  openTask: (task: Task) => void; openHabit: (habit: Habit) => void;
  aside: (task: Task) => void; mute: (habit: Habit) => void;
  reload: () => Promise<void>; say: (message: string, action?: Snack["action"]) => void;
};

export function DayAgenda({ date, today, tasks, habits, onTask, onHabit, openTask, openHabit, aside, mute, reload, say }: Props) {
  const [filter, setFilter] = useState("All");
  const [now, setNow] = useState(currentMinute);
  const [preview, setPreview] = useState<number>();
  const drag = useRef<{ row: Entry; y: number; minute: number; start: number } | null>(null);
  const rootRef = useRef<HTMLElement>(null);
  useEffect(() => {
    const root = rootRef.current;
    if (!root) return;
    // Let ordinary vertical scrolling win until the long press has claimed the row.
    function preventScroll(event: TouchEvent) {
      if (drag.current && event.cancelable) event.preventDefault();
    }
    root.addEventListener("touchmove", preventScroll, { passive: false });
    return () => root.removeEventListener("touchmove", preventScroll);
  }, []);
  useEffect(() => {
    const timer = window.setInterval(() => setNow(currentMinute()), 10000);
    return () => window.clearInterval(timer);
  }, []);
  const rows: Entry[] = [];
  const overdue: Task[] = [];
  if (filter !== "Habits") for (const task of new Map(tasks.map(t => [t.id, t])).values()) {
    if (task.wontDo) continue;
    if (task.dueOn === date || (!task.dueOn && (task.dayTimes?.[date] || (date === today && !task.done && !Object.keys(task.dayTimes ?? {}).length)))) rows.push(entry(task, date));
    else if (date === today && task.dueOn && task.dueOn < date && !task.done) overdue.push(task);
  }
  if (filter !== "Tasks") for (const habit of habits) {
    if (habit.archived || !occursOn(habit.repeat, date) || (habit.createdAt && localDay(habit.createdAt) > date && !habit.calendarCounts?.[date])) continue;
    const count = habit.calendarCounts?.[date] ?? 0;
    const checked = count >= habitTarget(habit.repeat);
    rows.push(entry(date === today ? habit : { ...habit, countToday: count, doneToday: checked, checkedByMe: checked }, date));
  }
  rows.sort((a, b) => (a.minute ?? 1440) - (b.minute ?? 1440));
  const cutoff = date < today ? 1440 : date > today ? 0 : now;
  const next = rows.find(row => !row.done && row.minute != null && row.minute >= cutoff);
  async function save(row: Entry, time: string | null, undo = false) {
    const kind = "dueOn" in row.item ? "task" : "habit";
    const before = row.item.dayTimes?.[date] ?? null;
    try {
      await api.setDayTime(kind, row.item.id, date, time);
      if (kind === "habit" && time) muteHabitReminder(row.item.id, date, false);
      await reload();
      if (!undo && time) say("Reminder set for " + clockLabel(time), { label: "Undo", run: () => void save(row, before, true) });
    } catch (error) { say(failure(error)); }
  }
  useEffect(() => {
    if (preview == null) return;
    const timer = window.setInterval(() => {
      const d = drag.current;
      if (!d) return;
      const edge = d.y < 100 ? -1 : d.y > window.innerHeight - 100 ? 1 : 0;
      if (edge) setPreview(snap(d.minute = Math.min(1425, Math.max(0, d.minute + 15 * edge))));
    }, 120);
    return () => window.clearInterval(timer);
  }, [preview != null]);
  function reorder(row: Entry): Reorder {
    return {
      rootRef, draggingId: drag.current?.row.key === row.key ? row.item.id : null, styleOf: () => undefined,
      begin: (_, y) => {
        const minute = row.minute ?? (date === today ? now + 15 : 540);
        drag.current = { row, y, minute, start: y };
        setPreview(snap(minute));
        return true;
      },
      move: y => {
        const d = drag.current;
        if (!d) return;
        d.minute = Math.min(1425, Math.max(0, d.minute + (y - d.y) * 2));
        d.y = y;
        setPreview(snap(d.minute));
      },
      end: commit => {
        const d = drag.current;
        if (commit && d && Math.abs(d.y - d.start) > 4) void save(row, clock(snap(d.minute)));
        drag.current = null;
        setPreview(undefined);
      },
    };
  }
  return <section className="day-agenda" ref={rootRef}>
    <div className="agenda-filters">{["All", "Tasks", "Habits"].map(name =>
      <button type="button" key={name} aria-pressed={name === filter} onClick={() => setFilter(name)}>{name}</button>)}</div>
    <DayStrip rows={rows} cutoff={cutoff} now={date === today ? now : undefined} next={next} />
    {rows.map((row, i) => {
      const item = row.item;
      const enabled = !row.done && date >= today;
      const previous = rows[i - 1]?.minute;
      const handle = enabled ? reorder(row) : undefined;
      return <div key={row.key}>
        {date === today && (row.minute ?? 1440) >= now && (i === 0 || (previous ?? 1440) < now) &&
          <div className="agenda-now">Now · {clockLabel(clock(now))}</div>}
        {(!i || period(previous) !== period(row.minute)) && <h3>{period(row.minute)}</h3>}
        <div className="agenda-entry" id={"agenda-" + row.key} tabIndex={-1} data-next={row === next || undefined}
          data-late={!row.done && date === today && row.minute != null && row.minute < now || undefined}>
          <TimeControl row={row} enabled={enabled} save={time => void save(row, time)} />
          <ul>{"dueOn" in item ?
            <TaskCard task={item} hideTime day={today} reorder={handle} onToggle={() => onTask(item)} onOpen={() => openTask(item)} onWontDo={() => aside(item)} /> :
            <HabitCard habit={item} date={date} hideTime canCheck={date === today} reorder={handle} onToggle={() => onHabit(item)}
              onOpen={() => openHabit(habits.find(h => h.id === item.id) ?? item)} onAside={date >= today ? () => mute(item) : undefined} />}
          </ul>
        </div>
      </div>;
    })}
    {!!overdue.length && <OverdueStrip tasks={overdue} day={today} onDone={onTask} onWont={aside} onOpen={openTask} />}
    {preview != null && createPortal(<div className="time-ruler">
      <strong>{drag.current?.row.item.title}</strong>
      {[-30, -15, 0, 15, 30].map(step => <span key={step} data-active={!step || undefined}>
        {preview + step >= 0 && preview + step < 1440 ? clockLabel(clock(preview + step)) : " "}
      </span>)}
    </div>, document.body)}
  </section>;
}
