import { memo, useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";
import { dateProgress, type DateProgress } from "./calendarProgress";
import type { Habit, Task } from "./api";
import { Chevron } from "./icons";
import { pulse } from "./gestures";
import { Disclosure } from "./motion";
import { daysBetween, monthCells, reducedMotion, shiftMonth, weekOffset, weekStart, weekdayLetter } from "./util";
import { addDays, occursOn, priorityLabel } from "../../shared/schedule.ts";

type Mark = { task: boolean; priority: number; late: boolean; habit: boolean };

export function useMarks(open: Task[], done: Task[], habits: Habit[], day: string): (date: string) => Mark {
  return useMemo(() => {
    const priorities = new Map<string, number>();
    for (const task of open) {
      if (!task.dueOn) continue;
      priorities.set(task.dueOn, Math.max(priorities.get(task.dueOn) ?? 0, task.priority));
    }
    const finished = new Set(done.map((task) => task.dueOn));
    const cache = new Map<string, boolean>();
    const habit = (date: string) => {
      let hit = cache.get(date);
      if (hit === undefined) {
        hit = habits.some((item) => occursOn(item.repeat, date));
        cache.set(date, hit);
      }
      return hit;
    };
    return (date: string) => ({
      task: priorities.has(date) || finished.has(date),
      priority: priorities.get(date) ?? 0,
      late: date < day && priorities.has(date),
      habit: habit(date),
    });
  }, [open, done, habits, day]);
}

function dayLabel(date: string, mark: Mark) {
  const label = new Date(`${date}T00:00:00`).toLocaleDateString("en-US", { weekday: "long", month: "long", day: "numeric" });
  const priority = priorityLabel(mark.priority);
  return [
    label,
    priority ? `${priority} priority` : mark.task && !mark.late ? "tasks" : "",
    mark.late ? "overdue" : "",
    mark.habit ? "habits" : "",
  ].filter(Boolean).join(", ");
}

function PriorityBars({ level }: { level: number }) {
  return (
    <span className="priority-bars" data-level={Math.min(level, 3)} aria-hidden="true">
      {Array.from({ length: Math.min(level, 3) }, (_, index) => <i key={index} />)}
    </span>
  );
}

function DateMarks({ mark }: { mark: Mark }) {
  return (
    <span className="marks" aria-hidden="true">
      {mark.priority > 0 ? <PriorityBars level={mark.priority} /> : mark.task && !mark.late && <i className="pip task" />}
      {mark.late && <i className="pip late" />}
      {mark.habit && <i className="pip habit" />}
    </span>
  );
}

type ProgressLookup = (date: string) => DateProgress | undefined;

export function useWeekProgress(
  focus: string, today: string, mode: "tasks" | "habits" | "day",
  open: Task[], done: Task[], deferred: Task[], habits: Habit[], loaded: boolean, account: string,
): ProgressLookup {
  const start = weekStart(focus);
  const key = `tasko.week.${account}.${mode}`;
  const progress = useMemo(() => {
    const dates: Record<string, DateProgress> = {};
    if (!loaded) {
      try { return JSON.parse(localStorage.getItem(key) ?? "{}") ?? dates; } catch { return dates; }
    }
    const tasks = mode === "habits" ? [] : [...open, ...done, ...deferred];
    const active = mode === "tasks" ? [] : habits;
    // Include neighbouring pages so the rings are ready during a horizontal swipe.
    for (let offset = -7; offset < 14; offset++) {
      const date = addDays(start, offset);
      dates[date] = dateProgress(date, today, tasks, active);
    }
    return dates;
  }, [key, start, today, mode, open, done, deferred, habits, loaded]);
  useEffect(() => {
    if (!loaded) return;
    // Persist only aggregate counts, scoped to this account.
    try { localStorage.setItem(key, JSON.stringify(progress)); } catch { /* Storage is optional. */ }
  }, [loaded, key, progress]);
  return useMemo(() => date => progress[date], [progress]);
}

function progressLabel(date: string, progress?: DateProgress) {
  const name = new Date(`${date}T00:00:00`).toLocaleDateString("en-US", { dateStyle: "full" });
  if (!progress) return name;
  const { total, known, earned, overdue } = progress;
  if (!total) return `${name}, nothing scheduled`;
  if (!known) return `${name}, ${total} scheduled, progress unavailable`;
  return `${name}, ${Number(earned.toFixed(2))} of ${total} complete${overdue ? ", overdue" : ""}`;
}

function CalendarNumber({ date, progress }: { date: string; progress?: DateProgress }) {
  const fraction = progress?.total ? progress.earned / progress.total : 0;
  return (
    <span className="calendar-number" aria-hidden="true">
      {progress?.known && progress.total > 0 && (
        <svg viewBox="0 0 34 34" fill="none" strokeWidth="3"
          data-state={progress.overdue ? "overdue" : fraction === 1 ? "complete" : "open"}>
          <circle cx="17" cy="17" r="15.5" className="date-track" />
          <circle cx="17" cy="17" r="15.5" pathLength="1" transform="rotate(-90 17 17)"
            className="date-arc" strokeDasharray="1" strokeDashoffset={1 - fraction}
            strokeLinecap={fraction ? "round" : "butt"} />
        </svg>
      )}
      <span className="num">{Number(date.slice(8))}</span>
    </span>
  );
}

const PAGES = 104;
const BACK = 52;

const WeekRail = memo(function WeekRail({ focus, day, progress, onPick, active }: { focus: string; day: string; progress: ProgressLookup; onPick: (date: string) => void; active: boolean }) {
  const anchor = useMemo(() => addDays(weekStart(day), -7 * BACK), [day]);
  const pageOf = (iso: string) => Math.max(0, Math.min(PAGES - 1, Math.floor(daysBetween(anchor, weekStart(iso)) / 7)));
  const ref = useRef<HTMLDivElement>(null);
  const [page, setPage] = useState(() => pageOf(focus));
  const mounted = useRef(false);
  const quiet = useRef(false);
  const settle = useRef<number | undefined>(undefined);
  const release = useRef<number | undefined>(undefined);
  const latest = useRef({ focus, onPick, anchor, active });
  latest.current = { focus, onPick, anchor, active };

  useLayoutEffect(() => {
    const element = ref.current;
    window.clearTimeout(settle.current);
    if (!active || !element || element.clientWidth === 0) return;
    const next = pageOf(focus);
    setPage(next);
    const target = next * element.clientWidth;
    if (!quiet.current && Math.abs(element.scrollLeft - target) < 2) {
      mounted.current = true;
      return;
    }
    quiet.current = true;
    const animate = mounted.current && focus !== day && !reducedMotion() && Math.abs(element.scrollLeft - target) <= element.clientWidth;
    element.scrollTo({ left: target, behavior: animate ? "smooth" : "instant" });
    window.clearTimeout(release.current);
    release.current = window.setTimeout(() => {
      quiet.current = false;
    }, animate ? 480 : 60);
    mounted.current = true;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [focus, active]);

  useEffect(
    () => () => {
      window.clearTimeout(settle.current);
      window.clearTimeout(release.current);
    },
    [],
  );

  function onScroll() {
    const element = ref.current;
    if (!active || !element || quiet.current || element.clientWidth === 0) return;
    const current = Math.round(element.scrollLeft / element.clientWidth);
    setPage((value) => (value === current ? value : current));
    window.clearTimeout(settle.current);
    settle.current = window.setTimeout(() => {
      if (!latest.current.active) return;
      const settled = Math.max(0, Math.min(PAGES - 1, Math.round(element.scrollLeft / Math.max(1, element.clientWidth))));
      const start = addDays(latest.current.anchor, settled * 7);
      const focused = latest.current.focus;
      if (focused < start || focused >= addDays(start, 7)) latest.current.onPick(addDays(start, weekOffset(focused)));
    }, 120);
  }

  return (
    <div className="rail-wrap">
      <div className="rail" ref={ref} onScroll={onScroll} role="group" aria-label="Weeks">
        {Array.from({ length: PAGES }, (_, index) => {
          const start = addDays(anchor, index * 7);
          return (
            <div className="week-page" key={start} aria-hidden={index !== page}>
              {Array.from({ length: 7 }, (_unused, offset) => {
                const date = addDays(start, offset);
                const value = progress(date);
                const selected = date === focus;
                return (
                  <button
                    key={date}
                    type="button"
                    className="week-day"
                    aria-pressed={selected}
                    aria-label={progressLabel(date, value)}
                    data-today={date === day ? "" : undefined}
                    tabIndex={index === page ? 0 : -1}
                    onClick={() => {
                      pulse();
                      onPick(date);
                    }}
                  >
                    <span className="pill-day">
                      <span className="dow">{weekdayLetter(date)}</span>
                      <CalendarNumber date={date} progress={value} />
                    </span>
                  </button>
                );
              })}
            </div>
          );
        })}
      </div>
    </div>
  );
});

function MonthPanel({ month, focus, day, marks, onMonth, onPick }: { month: string; focus: string; day: string; marks: (date: string) => Mark; onMonth: (month: string) => void; onPick: (date: string) => void }) {
  const cells = useMemo(() => monthCells(month), [month]);
  const title = new Date(`${month}-01T00:00:00`).toLocaleDateString("en-US", { month: "long", year: "numeric" });
  return (
    <div className="cal-month">
      <div className="cal-month-head">
        <strong>{title}</strong>
        <button type="button" aria-label="Previous month" onClick={() => { pulse(); onMonth(shiftMonth(month, -1)); }}>‹</button>
        <button type="button" aria-label="Next month" onClick={() => { pulse(); onMonth(shiftMonth(month, 1)); }}>›</button>
      </div>
      <div className="cal-letters" aria-hidden="true">
        {["M", "T", "W", "T", "F", "S", "S"].map((letter, index) => (
          <span key={index}>{letter}</span>
        ))}
      </div>
      <div className="cal-grid" role="grid" aria-label={title}>
        {cells.map((date, index) => {
          if (!date) return <span key={`gap-${index}`} />;
          const mark = marks(date);
          const selected = date === focus;
          return (
            <button
              key={date}
              type="button"
              className="cal-day"
              aria-pressed={selected}
              aria-label={dayLabel(date, mark)}
              data-today={date === day ? "" : undefined}
              onClick={() => {
                pulse();
                onPick(date);
              }}
            >
              <span className="num">{Number(date.slice(8))}</span>
              <DateMarks mark={mark} />
            </button>
          );
        })}
      </div>
      <div className="priority-legend" role="group" aria-label="Task priority">
        {[1, 2, 3].map((level) => <span key={level}><PriorityBars level={level} />{priorityLabel(level)}</span>)}
      </div>
    </div>
  );
}

export function DayCalendar({
  focus,
  day,
  marks,
  progress,
  monthOpen,
  onMonthOpen,
  onMonthClose,
  onFocus,
}: {
  focus: string;
  day: string;
  marks: (date: string) => Mark;
  progress: ProgressLookup;
  monthOpen: boolean;
  onMonthOpen: () => void;
  onMonthClose: () => void;
  onFocus: (date: string) => void;
}) {
  const [month, setMonth] = useState(focus.slice(0, 7));
  const wasOpen = useRef(monthOpen);
  useLayoutEffect(() => {
    if (monthOpen && !wasOpen.current) setMonth(focus.slice(0, 7));
    wasOpen.current = monthOpen;
  }, [focus, monthOpen]);
  useEffect(() => {
    if (!monthOpen) return;
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") onMonthClose();
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [monthOpen, onMonthClose]);
  return (
    <div className="calendar" data-open={monthOpen}>
      <Disclosure open={monthOpen}>
        <MonthPanel month={month} focus={focus} day={day} marks={marks} onMonth={setMonth} onPick={onFocus} />
      </Disclosure>
      <Disclosure open={!monthOpen}>
        <WeekRail focus={focus} day={day} progress={progress} onPick={onFocus} active={!monthOpen} />
      </Disclosure>
      <button
        type="button"
        className="cal-toggle"
        aria-expanded={monthOpen}
        aria-label={monthOpen ? "Show the week" : "Show the month"}
        onClick={() => {
          pulse();
          if (monthOpen) onMonthClose();
          else {
            setMonth(focus.slice(0, 7));
            onMonthOpen();
          }
        }}
      >
        <Chevron open={monthOpen} />
      </button>
    </div>
  );
}
