import { useEffect, useLayoutEffect, useRef, useState, type ReactNode, type RefObject } from "react";
import type { Project, Task } from "./api";
import { pulse } from "./gestures";
import { CalendarIcon, Caret, GroupTasksIcon, HabitsIcon, InfinityIcon, MoreIcon, PlusIcon, SearchIcon, TasksIcon, ProgressIcon, SettingsIcon } from "./icons";
import { daysBetween, monthName, plusMonth, shortDate, type MeterBand, type View } from "./util";
import { addDays } from "../../shared/schedule.ts";
import { Disclosure, MotionDialog, useExitValue } from "./motion";

export function useDismiss(ref: RefObject<HTMLElement | null>, active: boolean, onClose: () => void) {
  const latest = useRef(onClose);
  latest.current = onClose;
  useEffect(() => {
    if (!active) return;
    const down = (event: PointerEvent) => {
      if (!ref.current?.contains(event.target as Node)) latest.current();
    };
    const key = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        const root = ref.current;
        if (root?.contains(document.activeElement)) root.querySelector<HTMLButtonElement>("button[aria-expanded]")?.focus();
        latest.current();
      }
    };
    window.addEventListener("pointerdown", down);
    window.addEventListener("keydown", key);
    return () => {
      window.removeEventListener("pointerdown", down);
      window.removeEventListener("keydown", key);
    };
  }, [ref, active]);
}

/* ───────────── top bar ───────────── */

export function TopBar({
  focus,
  archive,
  completed,
  overflow,
  showToday,
  onToday,
  onOverflow,
  onCloseOverflow,
  onTimeline,
  onActivity,
  onArchive,
  onSettings,
  onSearch,
}: {
  focus: string;
  archive: boolean;
  completed: boolean;
  overflow: boolean;
  showToday: boolean;
  onToday: () => void;
  onOverflow: () => void;
  onCloseOverflow: () => void;
  onTimeline: () => void;
  onActivity: () => void;
  onArchive: () => void;
  onSettings: () => void;
  onSearch: () => void;
}) {
  const root = useRef<HTMLDivElement>(null);
  useDismiss(root, overflow, onCloseOverflow);
  const showMenu = useExitValue(overflow ? true : null);
  const todayButton = useExitValue(showToday ? true : null);
  const browse = !completed && !archive;
  const item = (label: string, action: () => void) => (
    <button
      type="button"
      role="menuitem"
      key={label}
      onClick={() => {
        pulse();
        onCloseOverflow();
        action();
      }}
    >
      {label}
    </button>
  );
  return (
    <div className="topbar">
      <h1>Tasko<span className="topbar-month"> · {monthName(focus)} {focus.slice(0, 4)}</span></h1>
      <button type="button" className="icon-btn" aria-label="Search" onClick={onSearch}><SearchIcon size={21} /></button>
      <button type="button" className="icon-btn" aria-label="Settings" onClick={onSettings}><SettingsIcon size={21} /></button>
      <div className="today-slot">
      {todayButton && (
        <button
          type="button"
          className="today-action"
          aria-label="Back to today"
          data-closing={!showToday ? "" : undefined}
          inert={!showToday}
          onClick={() => { pulse(); onToday(); }}
        >
          <span><CalendarIcon size={14} />Today</span>
        </button>
      )}
      </div>
      <div className="popwrap" ref={root}>
        <button type="button" className="icon-btn" aria-label="More" aria-haspopup="menu" aria-expanded={overflow} data-on={overflow ? "" : undefined} onClick={onOverflow}>
          <MoreIcon />
        </button>
        {showMenu && (
          <div className="menu right" role="menu" data-closing={!overflow ? "" : undefined} inert={!overflow}>
            {browse && item("Timeline", onTimeline)}
            {browse && item("Activity", onActivity)}
            {item(archive ? "Active habits" : "Archived", onArchive)}
            {item("Settings", onSettings)}
          </div>
        )}
      </div>
    </div>
  );
}

/* ───────────── overdue ───────────── */

export function OverdueStrip({
  tasks,
  day,
  onDone,
  onPostpone,
  onWont,
  onOpen,
}: {
  tasks: Task[];
  day: string;
  onDone: (task: Task) => void;
  onPostpone: (task: Task) => void;
  onWont: (task: Task) => void;
  onOpen: (task: Task) => void;
}) {
  const [open, setOpen] = useState(false);
  return (
    <section className="overdue" data-open={open || undefined}>
      <button type="button" className="overdue-head" aria-expanded={open} onClick={() => setOpen(!open)}>
        <span>Overdue</span>
        <strong>{tasks.length}</strong>
        <span className="overdue-indicator" aria-hidden="true" />
      </button>
      <Disclosure open={open}>
      <ul>
        {tasks.map((task) => {
          const days = daysBetween(task.dueOn ?? day, day);
          return (
            <li key={task.id}>
              <div className="overdue-line">
                <button type="button" className="overdue-title" onClick={() => onOpen(task)}>
                  {task.title}
                </button>
                <span>{days <= 1 ? "Yesterday" : `${days}d late`}</span>
              </div>
              <div className="overdue-acts">
                <button type="button" onClick={() => { pulse(12); onDone(task); }}>Done</button>
                <button type="button" onClick={() => { pulse(); onPostpone(task); }}>Postpone</button>
                <button type="button" className="quiet" onClick={() => { pulse(); onWont(task); }}>Won't do</button>
              </div>
            </li>
          );
        })}
      </ul>
      </Disclosure>
    </section>
  );
}

export function PostponeDialog({ task, day, onPick, onClose }: { task: Task | null; day: string; onPick: (task: Task, dueOn: string) => void; onClose: () => void }) {
  const [picking, setPicking] = useState(false);
  const [date, setDate] = useState(addDays(day, 1));
  useEffect(() => {
    if (task) {
      setPicking(false);
      setDate(addDays(day, 1));
    }
  }, [task, day]);
  const choices: Array<[string, string]> = [
    ["Tomorrow", addDays(day, 1)],
    ["In 3 days", addDays(day, 3)],
    ["Next week", addDays(day, 7)],
    ["Next month", plusMonth(day, 1)],
  ];
  return (
    <MotionDialog value={task} className="confirm postpone" label="Postpone" onClose={onClose}>
      {(shown) => (
        <div>
          <h2>Postpone till</h2>
          <p className="postpone-task">{shown.title}</p>
          <Disclosure open={!picking}>
            <div>
              {choices.map(([label, due]) => (
                <button key={label} type="button" className="choice" onClick={() => { pulse(12); onPick(shown, due); }}>
                  <span>{label}</span>
                  <span className="when">{shortDate(due)}</span>
                </button>
              ))}
              <button type="button" className="choice pick" onClick={() => setPicking(true)}>Pick a date</button>
            </div>
          </Disclosure>
          <Disclosure open={picking}>
            <div className="pick-row">
              <input className="field" type="date" aria-label="Postpone to" min={addDays(day, 0)} value={date} onChange={(event) => setDate(event.target.value)} />
              <button type="button" className="add-pill" disabled={!date || date < day} onClick={() => onPick(shown, date)}>Set</button>
            </div>
          </Disclosure>
          <button type="button" className="cancel" onClick={() => (picking ? setPicking(false) : onClose())}>{picking ? "Back" : "Cancel"}</button>
        </div>
      )}
    </MotionDialog>
  );
}

/* ───────────── pulse ───────────── */

export function GroupMeter({ bands }: { bands: MeterBand[] }) {
  const total = Math.max(1, bands.reduce((sum, band) => sum + band.total, 0));
  return (
    <div className="meter" role="img" aria-label="Progress by group">
      {bands.map((band) => {
        const share = Math.min(1, Math.max(0.06, band.total / total));
        const fill = band.color ?? "var(--tone)";
        const progress = band.total === 0 ? 0 : band.done / band.total;
        return (
          <span key={band.id} className="band" style={{ flexGrow: share * 100, ["--fill" as string]: fill }} title={`${band.name}: ${band.done} of ${band.total}`}>
            <i style={{ width: `${Math.round(progress * 100)}%` }} />
          </span>
        );
      })}
    </div>
  );
}

export function RollingCount({ value, animate = true }: { value: number; animate?: boolean }) {
  const last = useRef(value);
  const [from, setFrom] = useState<number>();
  useLayoutEffect(() => {
    const previous = last.current;
    last.current = value;
    if (previous !== value) {
      const reduce = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
      setFrom(animate && !reduce ? previous : undefined);
    }
  }, [value, animate]);

  if (!animate || from === undefined || from === value) return value;
  return (
    <span className="rolling-count" data-direction={value > from ? "up" : "down"} key={`${from}:${value}`}>
      <span className="rolling-count-out" aria-hidden="true">{from}</span>
      <span className="rolling-count-in" onAnimationEnd={() => setFrom(undefined)}>{value}</span>
    </span>
  );
}

export function DayPulse({
  title,
  summary,
  showMeter,
  bands,
  countKey,
  subtitle,
}: {
  title: string;
  summary: string;
  showMeter: boolean;
  bands: MeterBand[];
  countKey?: string;
  subtitle?: string;
}) {
  const total = bands.reduce((sum, band) => sum + band.total, 0);
  const done = bands.reduce((sum, band) => sum + band.done, 0);
  const clear = showMeter && total > 0 && done >= total;
  const caption = !showMeter || total <= 0 ? summary : clear ? "All clear" : null;
  return (
    <div className="pulse">
      <div className="pulse-row">
        <div className="pulse-copy">
          <h2 className="pulse-title" key={title}>{title}</h2>
          {subtitle && <p className="workspace-date">{subtitle}</p>}
          {caption && <div className="pulse-caption"><span data-clear={clear ? "" : undefined}>{caption}</span></div>}
        </div>
        {showMeter && total > 0 && (
          <p className="pulse-count">
            <strong><RollingCount key={countKey} value={done} animate={countKey !== undefined} /></strong>
            <span> / <RollingCount key={countKey} value={total} animate={countKey !== undefined} /></span>
          </p>
        )}
      </div>
      {showMeter && bands.length > 0 && <GroupMeter bands={bands} />}
    </div>
  );
}

/* ───────────── group chip, anytime, mode pills ───────────── */

export function GroupChip({
  group,
  groups,
  open,
  countFor,
  onToggle,
  onClose,
  onSelect,
}: {
  group: string;
  groups: Project[];
  open: boolean;
  countFor: (id: string) => number;
  onToggle: () => void;
  onClose: () => void;
  onSelect: (id: string) => void;
}) {
  const root = useRef<HTMLDivElement>(null);
  useDismiss(root, open, onClose);
  const showMenu = useExitValue(open ? true : null);
  const current = groups.find((project) => project.id === group);
  const label = group === "inbox" ? "Inbox" : current?.name ?? "All";
  const options: Array<{ id: string; label: string; color?: string }> = [
    { id: "all", label: "All" },
    { id: "inbox", label: "Inbox" },
    ...groups.slice().sort((a, b) => a.position - b.position).map((project) => ({ id: project.id, label: project.name, color: project.color })),
  ];
  return (
    <div className="popwrap" ref={root}>
      <button type="button" className="group-chip" aria-expanded={open} aria-haspopup="listbox" onClick={() => { pulse(); onToggle(); }}>
        {current && <i className="dot" style={{ background: current.color }} />}
        <span className="name">{label}</span>
        <Caret />
      </button>
      {showMenu && (
        <div className="menu left wide" role="listbox" aria-label="Groups" data-closing={!open ? "" : undefined} inert={!open}>
          {options.map((option) => (
            <button
              key={option.id}
              type="button"
              role="option"
              aria-selected={group === option.id}
              onClick={() => {
                pulse();
                onSelect(option.id);
              }}
            >
              {option.color && <i className="dot" style={{ background: option.color }} />}
              <span className="name">{option.label}</span>
              <span className="n">{countFor(option.id)}</span>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}

export function AnytimeToggle({ on, onToggle }: { on: boolean; onToggle: () => void }) {
  return (
    <button type="button" className="board-toggle" aria-pressed={on} aria-label="Show anytime tasks" onClick={() => { pulse(); onToggle(); }}>
      <InfinityIcon size={20} />
    </button>
  );
}

export function GroupTasksToggle({ on, onToggle }: { on: boolean; onToggle: () => void }) {
  return (
    <button type="button" className="board-toggle" aria-pressed={on} aria-label="Group by project" onClick={() => { pulse(); onToggle(); }}>
      <GroupTasksIcon size={20} />
    </button>
  );
}

export function BoardNavigation({ view, onView, onUpcoming, onProgress, upcomingButton }: {
  view: View;
  onView: (view: View) => void;
  onUpcoming: () => void;
  upcomingButton: RefObject<HTMLButtonElement | null>;
  onProgress: () => void;
}) {
  return (
    <nav className="board-nav" aria-label="Main">
      <button type="button" aria-label="Tasks" aria-current={view === "tasks" ? "page" : undefined} onClick={() => { if (view !== "tasks") pulse(); onView("tasks"); }}>
        <span className="dock-icon"><TasksIcon size={16} /></span><span className="dock-label">Tasks</span>
      </button>
      <button type="button" aria-label="Habits" aria-current={view === "habits" ? "page" : undefined} onClick={() => { if (view !== "habits") pulse(); onView("habits"); }}>
        <span className="dock-icon"><HabitsIcon size={16} /></span><span className="dock-label">Habits</span>
      </button>
      <button type="button" ref={upcomingButton} aria-label="Upcoming" aria-haspopup="dialog" onClick={() => { pulse(); onUpcoming(); }}>
        <span className="dock-icon"><CalendarIcon size={16} /></span><span className="dock-label">Upcoming</span>
      </button>
      <button type="button" aria-label="Progress" onClick={onProgress}><span className="dock-icon"><ProgressIcon size={20} /></span><span className="dock-label">Progress</span></button>
    </nav>
  );
}

/* ───────────── add bar ───────────── */

export function AddBar({
  view,
  projects,
  onAdd,
  onPlace,
}: {
  view: View;
  projects: Project[];
  onAdd: () => void;
  onPlace: (groupId: string | null) => void;
}) {
  const [aiming, setAiming] = useState(false);
  const showPicker = useExitValue(aiming ? true : null);
  const [hover, setHover] = useState<string | null>(null);
  const press = useRef<{ x: number; y: number; timer: number | null; long: boolean } | null>(null);
  const suppress = useRef(false);
  const kind = view === "habits" ? "habit" : "task";
  const groups = projects.filter((project) => project.kind === kind).sort((a, b) => a.position - b.position);
  const label = !aiming
    ? view === "habits" ? "Add habit" : "Add task"
    : hover == null
      ? "Release to cancel"
      : hover === "inbox"
        ? "Add to Inbox"
        : `Add to ${groups.find((project) => project.id === hover)?.name ?? "group"}`;

  useEffect(() => () => {
    if (press.current?.timer != null) window.clearTimeout(press.current.timer);
  }, []);

  function reset() {
    if (press.current?.timer != null) window.clearTimeout(press.current.timer);
    press.current = null;
    setAiming(false);
    setHover(null);
  }

  function pick(event: { clientX: number; clientY: number }): string | null {
    const element = document.elementFromPoint(event.clientX, event.clientY)?.closest<HTMLElement>("[data-aim]");
    return element?.dataset.aim ?? null;
  }

  return (
    <div className="addwrap">
      {showPicker && (
        <>
          <div className="aim-scrim" data-closing={!aiming ? "" : undefined} />
          <div className="aim" role="listbox" aria-label="Add to group" data-closing={!aiming ? "" : undefined} inert={!aiming}>
            <p>Release on a group</p>
            <div className="aim-list">
              {groups.map((project) => (
                <div key={project.id} className="aim-row" data-aim={project.id} data-hover={hover === project.id ? "" : undefined}>
                  <i className="dot" style={{ background: project.color }} />
                  <span>{project.name}</span>
                </div>
              ))}
              <div className="aim-row" data-aim="inbox" data-hover={hover === "inbox" ? "" : undefined}>
                <i className="dot hollow" />
                <span>Inbox</span>
              </div>
            </div>
          </div>
        </>
      )}
      <button
        type="button"
        className="addbar"
        aria-label={label}
        title={label}
        data-aiming={aiming ? "" : undefined}
        onClick={() => {
          if (suppress.current) {
            suppress.current = false;
            return;
          }
          pulse(12);
          onAdd();
        }}
        onContextMenu={(event) => event.preventDefault()}
        onPointerDown={(event) => {
          if (event.button !== 0) return;
          reset();
          const entry = { x: event.clientX, y: event.clientY, timer: null as number | null, long: false };
          entry.timer = window.setTimeout(() => {
            entry.long = true;
            pulse(16);
            setAiming(true);
          }, 450);
          press.current = entry;
        }}
        onPointerMove={(event) => {
          const entry = press.current;
          if (!entry) return;
          if (entry.long) setHover(pick(event));
          else if (Math.hypot(event.clientX - entry.x, event.clientY - entry.y) > 12 && entry.timer != null) {
            window.clearTimeout(entry.timer);
            entry.timer = null;
          }
        }}
        onPointerUp={(event) => {
          const entry = press.current;
          if (!entry) return;
          if (entry.long) {
            suppress.current = true;
            window.setTimeout(() => {
              suppress.current = false;
            }, 80);
            const target = pick(event);
            reset();
            if (target) onPlace(target === "inbox" ? null : target);
          } else reset();
        }}
        onPointerCancel={reset}
      >
        <PlusIcon />

      </button>
    </div>
  );
}

/* ───────────── snackbar ───────────── */

export type Snack = { id: number; message: string; action?: { label: string; run: () => void } };

export function Snackbar({ snack, onDismiss }: { snack: Snack | null; onDismiss: () => void }) {
  useEffect(() => {
    if (!snack) return;
    const timer = window.setTimeout(onDismiss, 4200);
    return () => window.clearTimeout(timer);
  }, [snack, onDismiss]);
  const shown = useExitValue(snack);
  if (!shown) return null;
  return (
    <div className="snack" role="status" key={shown.id} data-closing={!snack ? "" : undefined} inert={!snack}>
      <span>{shown.message}</span>
      {shown.action && (
        <button
          type="button"
          onClick={() => {
            const run = shown.action!.run;
            onDismiss();
            run();
          }}
        >
          {shown.action.label}
        </button>
      )}
    </div>
  );
}

export function Page({ title, caption, onClose, children, focusClose = false }: {
  title: string; caption: string; onClose: () => void; children: ReactNode; focusClose?: boolean;
}) {
  useEffect(() => {
    const key = (event: KeyboardEvent) => {
      if (event.key === "Escape" && !document.querySelector("dialog[open]")) onClose();
    };
    window.addEventListener("keydown", key);
    return () => window.removeEventListener("keydown", key);
  }, [onClose]);
  return (
    <div className="page" role="dialog" aria-label={title}>
      <div className="page-head">
        <div>
          <h1>{title}</h1>
          <p>{caption}</p>
        </div>
        <button type="button" className="page-close" autoFocus={focusClose} onClick={onClose}>Close</button>
      </div>
      <div className="page-body">{children}</div>
    </div>
  );
}

