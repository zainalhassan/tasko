import { Disclosure } from "./motion";
import { RollingCount, useDismiss } from "./chrome";
import { CardDisclosure, InlineHabitDetails } from "./InlineDetails";
import { StreakIcon } from "./icons";
import { createContext, useContext, useEffect, useId, useRef, useState, type ReactNode, type RefObject } from "react";
import type { Habit, Task } from "./api";
import { useReorder, useRowGesture, type Reorder } from "./gestures";
import { Chevron, GroupIcon, CheckIcon, PriorityIcon, HabitIcon, InfinityIcon, LateIcon } from "./icons";
import { daysBetween, onPaint, type Band, type SwipeAction } from "./util";
import { clockLabel, habitTarget, priorityLabel } from "../../shared/schedule.ts";
import { HabitPartnerAvatars, TaskPartnerAvatars, isChecked, sharedCardProgress } from "./shared-completion";

export const SwipesContext = createContext<{ start: SwipeAction; end: SwipeAction; postpone?: (task: Task) => void }>({ start: "done", end: "actions" });

const FALLBACK_TASK = "#8FA3D1";
const FALLBACK_HABIT = "#7DC4A8";

export function useJustCompleted(done: boolean, ms = 520) {
  const [burst, setBurst] = useState(false);
  const ready = useRef(false);
  useEffect(() => {
    if (!ready.current) {
      ready.current = true;
      return;
    }
    if (!done || window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    setBurst(true);
    const id = window.setTimeout(() => setBurst(false), ms);
    return () => window.clearTimeout(id);
  }, [done, ms]);
  return burst;
}

export function SectionMark({ label, tone }: { label: string; tone?: string }) {
  return (
    <h2 className="section-mark" style={tone ? { color: tone } : undefined}>
      {label}
    </h2>
  );
}

function Check({ done, tone, onTone, label, burst, segments = [], progressLabel = "subtasks complete", waiting = false, fraction, onToggle }: {
  fraction?: number; waiting?: boolean; done: boolean; tone: string; onTone: string; label: string; burst: boolean; segments?: boolean[]; progressLabel?: string; onToggle: () => void;
}) {
  const total = segments.length;
  const completed = segments.filter(Boolean).length;
  const segment = 100 / total;
  const gap = total === 1 ? 0 : Math.min(2.2, segment / 3);
  return (
    <button
      type="button"
      className={burst ? "check burst" : "check"}
      data-waiting={waiting || undefined}
      data-partial={(fraction !== undefined && fraction > 0 && fraction < 1) || undefined}
      aria-pressed={done}
      aria-label={total ? `${label}, ${completed} of ${total} ${progressLabel}` : label}
      style={{ ["--tone" as string]: tone, ["--on" as string]: onTone, ["--fill" as string]: `${(fraction ?? 0) * 100}%` }}
      onClick={onToggle}
    >
      <span className="ring" />
      {total > 0 && (
        <svg className="check-progress" viewBox="0 0 32 32" aria-hidden="true">
          {segments.map((checked, index) => (
            <circle key={index} cx="16" cy="16" r="15" pathLength="100"
              strokeOpacity={checked ? 1 : 0.25}
              strokeDasharray={`${segment - gap} ${100 - segment + gap}`}
              strokeDashoffset={-index * segment - gap / 2} />
          ))}
        </svg>
      )}
      <span className="disc">
        {waiting ? <span className="partial-check-line" aria-hidden="true" /> : done ? <CheckIcon size={12} /> : null}
      </span>
    </button>
  );
}

function Strike({ text, done }: { text: string; done: boolean }) {
  return <span className={done ? "strike done" : "strike"}>{text}</span>;
}


type SwipeProps = {
  title: string;
  onPostpone?: () => void;
  id: string;
  index: number;
  done: boolean;
  canComplete: boolean;
  tone: string;
  nested: boolean;
  reorder?: Reorder | null;
  onComplete: () => void;
  onOpen: () => void;
  onWontDo?: () => void;
  asideLabel?: string;
  className?: string;
  children: ReactNode;
  time?: string | null;
};

function SwipeRow({ title, id, index, done, canComplete, tone, nested, reorder, onComplete, onOpen, onWontDo, onPostpone, asideLabel = "Won't do", className, children }: SwipeProps) {
  const swipes = useContext(SwipesContext);
  const root = useRef<HTMLLIElement>(null);
  const [side, setSide] = useState<number | "menu">(0);
  const more = useRef<HTMLButtonElement>(null);
  const dismiss = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    if (side === "menu") dismiss.current?.focus({ preventScroll: true });
  }, [side]);
  function close() {
    if (root.current?.contains(document.activeElement)) more.current?.focus({ preventScroll: true });
    setSide(0);
  }
  useDismiss(root, !!side, close);
  const actions = [
    { label: "Done", kind: "done", run: canComplete ? onComplete : undefined },
    { label: "Postpone", kind: "postpone", run: onPostpone },
    { label: "Open", kind: "open", run: onOpen },
    { label: asideLabel, kind: "wontdo", run: onWontDo },
  ].filter((item) => item.run);
  const buttons = (setting: SwipeAction) => actions.filter(({ kind }) =>
    setting === "actions" ? kind === "wontdo" || kind === (onPostpone ? "postpone" : "open") : kind === setting);
  const start = buttons(swipes.start);
  const end = buttons(side === "menu" ? "actions" : swipes.end);
  const buttonWidth = 96;
  const startWidth = start.length * buttonWidth;
  const endWidth = end.length * buttonWidth;
  const gesture = useRowGesture({
    id, startWidth, endWidth, reorder,
    resting: side === 1 ? startWidth : side ? -endWidth : 0,
    reveal: setSide,
  });
  const visible = gesture.offset > 0 ? start : end;
  const lifted = reorder?.draggingId === id;
  const shift = reorder?.styleOf(id, index);
  return (
    <li
      ref={root}
      data-rid={id}
      data-checked={done || undefined}
      className={["swipe", nested ? "nested" : "card", lifted ? "lifted" : "", shift && !lifted ? "shifted" : "", className ?? ""].filter(Boolean).join(" ")}
      style={{ ...shift, ["--group-tone" as string]: tone, ["--group-ink" as string]: onPaint(tone) }}
    >
      <div className="swipe-surface">
        <div
          className="swipe-front"
          data-noflick=""
          data-drag={reorder ? "" : undefined}
          style={{ transform: gesture.offset ? `translateX(${gesture.offset}px)` : undefined, transition: gesture.settling ? undefined : "none" }}
          {...gesture.bind}
        >
          <div className="swipe-content" inert={!!side}>{children}</div>
          {onWontDo && <button ref={more} type="button" className="swipe-more" aria-label={`More actions for ${title}`} aria-expanded={!!side} tabIndex={side ? -1 : 0}
            onClick={() => setSide(side ? 0 : "menu")}>•••</button>}
          {!!side && <button ref={dismiss} type="button" className="swipe-close" aria-label={`Close actions for ${title}`} onClick={close}
            style={side === 1 ? { right: startWidth } : { left: endWidth }}>
            <span>{title}</span><span aria-hidden="true">×</span>
          </button>}
        </div>
        {!!gesture.offset && <div className="swipe-back" data-end={gesture.offset < 0 || undefined} data-noflick="">
          {visible.map(({ label, kind, run }) => (
            <button type="button" key={kind} style={{ width: buttonWidth }} data-action={kind} disabled={!side}
              onClick={() => { close(); run?.(); }}>{kind === "done" && done ? "Undo" : label}</button>
          ))}
        </div>}
      </div>
    </li>
  );
}

type TaskCardProps = {
  hideTime?: boolean;
  task: Task;
  day: string;
  showGroup?: boolean;
  groupCaption?: boolean;
  late?: boolean;
  anytime?: boolean;
  nested?: boolean;
  index?: number;
  reorder?: Reorder | null;
  onToggle: () => void;
  onOpen: () => void;
  onWontDo?: () => void;
};

export function TaskCard({ hideTime, task, day, showGroup = false, groupCaption = false, late = false, anytime = false, nested = false, index = 0, reorder, onToggle, onOpen, onWontDo }: TaskCardProps) {
  const shownTime = task.dayTimes?.[task.dueOn ?? day] ?? task.remindAt;
  const { postpone } = useContext(SwipesContext);
  const lateDays = late ? daysBetween(task.dueOn ?? day, day) : 0;
  const aside = task.done || task.wontDo ? undefined : onWontDo;
  const checked = isChecked(task), burst = useJustCompleted(checked);
  const tone = task.project?.color ?? FALLBACK_TASK;
  const priority = priorityLabel(task.priority);
  const startsLater = task.startOn != null && task.startOn > day;
  const status = task.assignee ? `Assigned to ${task.assignee.name}` : task.doneWhen === "everyone" && checked && !task.done ? "Waiting for group" : null;
  return <SwipeRow title={task.title} id={task.id} time={shownTime} index={index} done={checked} canComplete tone={tone} nested={nested} reorder={reorder} onComplete={onToggle} onOpen={onOpen} onWontDo={aside} onPostpone={aside && postpone ? () => postpone(task) : undefined} className={`task${late ? " late" : ""}`}>
    <div className="card-row progress-card-row" data-group-caption={groupCaption || undefined}>
      <Check done={checked} tone={tone} onTone={onPaint(tone)} burst={burst} waiting={task.doneWhen === "everyone" && checked && !task.done} label={checked ? "Remove check" : "Check off"} segments={task.subtasks?.map(isChecked)} onToggle={onToggle} />

      <button type="button" className="card-body" aria-label={`Edit ${task.title}`} onClick={onOpen}>
        <span className="card-text"><span className="card-title"><Strike text={task.title} done={task.done} /></span><span className="habit-footer">
          {(!nested || !!task.subtasks?.length) && <span className="task-group-meta">
            {!nested && <span className="card-status meta-group"><GroupIcon id={task.project?.icon} size={11} /><span className="task-group-name">{task.project?.name ?? "Inbox"}</span></span>}
            {!!task.subtasks?.length && <span className="card-status task-subtask-count">{task.subtasks.filter(isChecked).length}/{task.subtasks.length}</span>}
          </span>}
          {(showGroup || groupCaption) && <span className="visually-hidden">Group: {task.project?.name ?? "Inbox"}</span>}
          {late && <span className="card-status" style={{ color: "var(--danger)" }}><LateIcon size={11} />{lateDays === 1 ? "Yesterday" : lateDays > 1 ? `${lateDays}d late` : "Overdue"}</span>}
          {startsLater && <span className="card-status">Starts later</span>}
          {anytime && !shownTime && <span className="visually-hidden">Anytime</span>}
          {status && <span className="card-status">{status}</span>}
          <span className="card-meta">
        {!hideTime && (shownTime
          ? <span className="card-status">{clockLabel(shownTime)}</span>
          : <span className="card-status" title="Anytime" aria-label="Anytime"><InfinityIcon size={12} /></span>)}
        {priority && task.priority !== 0 && <span title={`${priority} priority`} style={{ color: task.priority === 3 ? "var(--danger)" : "var(--muted)" }}><PriorityIcon level={task.priority} size={11} /></span>}
      </span>
        </span></span>
      </button>
      <TaskPartnerAvatars task={task} />

    </div>
  </SwipeRow>;
}

type HabitCardProps = {
  hideTime?: boolean;
  date?: string;
  habit: Habit;
  canCheck: boolean;
  nested?: boolean;
  groupCaption?: boolean;
  index?: number;
  reorder?: Reorder | null;
  onToggle: () => void;
  onOpen: () => void;
  onAside?: () => void;
};

export function HabitCard({ hideTime, date, habit, canCheck, groupCaption = false, nested = false, index = 0, reorder, onToggle, onOpen, onAside }: HabitCardProps) {
  const shownTime = (date && habit.dayTimes?.[date]) ?? habit.remindAt;
  const [expanded, setExpanded] = useState(false);
  const detailsId = useId();
  const checked = isChecked(habit), burst = useJustCompleted(checked, 760);
  const target = habitTarget(habit.repeat);
  const count = habit.countToday ?? (checked ? target : 0);
  const gold = habit.streak > 0 && habit.streak >= habit.best;
  const tone = habit.project?.color ?? FALLBACK_HABIT;
  const progress = canCheck ? sharedCardProgress(habit) : null;
  const priority = priorityLabel(habit.priority);
  return <SwipeRow title={habit.title} id={habit.id} time={shownTime} index={index} done={checked} canComplete={canCheck} tone={tone} nested={nested} reorder={reorder} onComplete={onToggle} onOpen={onOpen} onWontDo={onAside} asideLabel="Mute reminder" className={`habit${expanded ? " expanded" : ""}`}>
    <div className="card-row progress-card-row" data-group-caption={groupCaption || undefined}>
      {canCheck && <Check done={checked} tone={tone} onTone={onPaint(tone)} burst={burst} label={target > 1 ? `${checked ? "Clear check-ins" : "Check in"}, ${count} of ${target} today` : checked ? "Remove check-in" : "Check in"} fraction={target > 1 ? count / target : undefined} waiting={habit.doneWhen === "everyone" && checked && !habit.doneToday} segments={progress?.checks} progressLabel="people checked in" onToggle={onToggle} />}

      <button type="button" className="card-body" aria-expanded={expanded} aria-controls={`habit-inline-${habit.id}-${detailsId}`} onClick={() => setExpanded(value => !value)} onKeyDown={event => { if (event.key === "Escape") setExpanded(false); }}>
        <span className="card-text"><span className="card-title">{habit.title}</span><span className="habit-footer">
          {!nested && <span className="card-status meta-group">{habit.icon ? <HabitIcon id={habit.icon} /> : <GroupIcon id={habit.project?.icon} size={11} />}{habit.project?.name ?? "Inbox"}</span>}
          {target > 1 && <span className="card-status">{count}/{target} check-ins</span>}
          {habit.doneWhen === "everyone" && checked && !habit.doneToday && <span className="card-status">Waiting</span>}
        </span></span>
      </button>
      <span className="card-meta">
        {!hideTime && (shownTime
          ? <span className="card-status">{clockLabel(shownTime)}</span>
          : <span className="card-status" title="Anytime" aria-label="Anytime"><InfinityIcon size={12} /></span>)}
        {priority && habit.priority !== 0 && <span title={`${priority} priority`} style={{ color: habit.priority === 3 ? "var(--danger)" : "var(--muted)" }}><PriorityIcon level={habit.priority} size={11} /></span>}
      </span>
      {canCheck && !!habit.partners?.length && <HabitPartnerAvatars habit={habit} />}
      <span className={`streak${gold ? " gold" : habit.streak > 0 ? " live" : ""}${gold && burst ? " shine" : ""}`} aria-label={`${habit.streak} day streak${gold ? ", personal best" : ""}`}><StreakIcon size={12} /><RollingCount value={habit.streak} animate /></span>

    </div>
    <CardDisclosure onClose={() => setExpanded(false)} open={expanded} id={`habit-inline-${habit.id}-${detailsId}`}><InlineHabitDetails habit={habit} active={expanded} onOpen={onOpen} /></CardDisclosure>
  </SwipeRow>;
}

export function WontDoRow({ task, onRestore }: { task: Task; onRestore: () => void }) {
  return (
    <li className="wont">
      <button type="button" onClick={onRestore}>
        <span className="wont-title">{task.title}</span>
        <span className="wont-act">Restore</span>
      </button>
    </li>
  );
}

export function GroupShell({ band, count, checked = 0, children }: { band: { name: string; color: string | null; icon?: string | null }; count: number; checked?: number; children: ReactNode }) {
  return (
    <section className="shell">
      <header>
        {band.icon ? <span style={{ color: band.color ?? "var(--faint)", display: "flex" }}><GroupIcon id={band.icon} size={18} /></span> : <i className="bar" style={{ background: band.color ?? "var(--faint)" }} />}
        <span className="shell-name">{band.name}</span>
        <span className="shell-count" aria-label={`${checked} of ${count} checked`}>{checked} / {count}</span>
      </header>
      {children}
    </section>
  );
}

type TaskListProps = {
  tasks: Task[];
  day: string;
  nested: boolean;
  canDrag: boolean;
  anytimeSection?: boolean;
  late?: boolean;
  showGroup?: boolean;
  groupCaption?: boolean;
  onToggle: (task: Task) => void;
  onReorder: (ids: string[]) => void;
  onWontDo?: (task: Task) => void;
  onOpen: (task: Task) => void;
};

export function TaskList({ tasks, day, nested, canDrag, anytimeSection, late, showGroup, groupCaption, onToggle, onReorder, onWontDo, onOpen }: TaskListProps) {
  const reorder = useReorder(tasks.map((task) => task.id), onReorder);
  const enabled = canDrag && tasks.length > 1;
  return (
    <ul className={nested ? "rows nested" : "rows spaced"} ref={reorder.rootRef as RefObject<HTMLUListElement>}>
      {tasks.map((task, index) => (
        <TaskCard
          key={task.id}
          task={task}
          day={day}
          index={index}
          nested={nested}
          anytime={!anytimeSection && !task.dueOn}
          late={late}
          showGroup={showGroup}
          groupCaption={groupCaption}
          reorder={enabled ? reorder : null}
          onToggle={() => onToggle(task)}
          onOpen={() => onOpen(task)}
          onWontDo={onWontDo ? () => onWontDo(task) : undefined}
        />
      ))}
    </ul>
  );
}

export type TaskFace = { task: Task; late: boolean; anytime: boolean };

export function TaskBand({
  band,
  day,
  canDrag,
  anytimeSection,
  onToggle,
  onReorder,
  onWontDo,
  onOpen,
}: {
  band: Band<TaskFace>;
  day: string;
  canDrag: boolean;
  anytimeSection?: boolean;
  onToggle: (task: Task) => void;
  onReorder: (ids: string[]) => void;
  onWontDo?: (task: Task) => void;
  onOpen: (task: Task) => void;
}) {
  const open = band.items.filter((face) => !face.task.done).sort((a, b) => a.task.position - b.task.position);
  const finished = band.items.filter((face) => face.task.done);
  return (
    <GroupShell band={band} count={band.items.length} checked={band.items.filter((face) => isChecked(face.task)).length}>
      {open.length > 0 && (
        <TaskList
          tasks={open.map((face) => face.task)}
          day={day}
          nested
          canDrag={canDrag}
          anytimeSection={anytimeSection}
          onToggle={onToggle}
          onReorder={onReorder}
          onWontDo={onWontDo}
          onOpen={onOpen}
        />
      )}
      {finished.length > 0 && (
        <ul className="rows nested">
          {finished.map((face, index) => (
            <TaskCard key={face.task.id} task={face.task} day={day} index={index} nested late={face.late} anytime={face.anytime} onToggle={() => onToggle(face.task)} onOpen={() => onOpen(face.task)} onWontDo={onWontDo ? () => onWontDo(face.task) : undefined} />
          ))}
        </ul>
      )}
    </GroupShell>
  );
}

type HabitListProps = {
  date?: string;
  habits: Habit[];
  nested: boolean;
  groupCaption?: boolean;
  canCheck: boolean;
  canDrag: boolean;
  onToggle: (habit: Habit) => void;
  onReorder: (ids: string[]) => void;
  onAside?: (habit: Habit) => void;
  onOpen: (habit: Habit) => void;
};

export function HabitList({ date, habits, nested, groupCaption, canCheck, canDrag, onToggle, onReorder, onAside, onOpen }: HabitListProps) {
  const reorder = useReorder(habits.map((habit) => habit.id), onReorder);
  const enabled = canDrag && habits.length > 1;
  return (
    <ul className={nested ? "rows nested" : "rows spaced"} ref={reorder.rootRef as RefObject<HTMLUListElement>}>
      {habits.map((habit, index) => (
        <HabitCard
          date={date}
          key={habit.id}
          habit={habit}
          groupCaption={groupCaption}
          index={index}
          nested={nested}
          canCheck={canCheck}
          reorder={enabled ? reorder : null}
          onToggle={() => onToggle(habit)}
          onOpen={() => onOpen(habit)}
          onAside={onAside ? () => onAside(habit) : undefined}
        />
      ))}
    </ul>
  );
}

export function HabitBand({ date, band, canCheck, canDrag, onToggle, onReorder, onAside, onOpen }: Omit<HabitListProps, "habits" | "nested"> & { band: Band<Habit> }) {
  return (
    <GroupShell band={band} count={band.items.length} checked={band.items.filter(isChecked).length}>
      <HabitList date={date} habits={band.items} nested canCheck={canCheck} canDrag={canDrag} onToggle={onToggle} onReorder={onReorder} onAside={onAside} onOpen={onOpen} />
    </GroupShell>
  );
}

export function OverdueStrip({
  tasks,
  day,
  onDone,
  onWont,
  onOpen,
}: {
  tasks: Task[];
  day: string;
  onDone: (task: Task) => void;
  onWont: (task: Task) => void;
  onOpen: (task: Task) => void;
}) {
  const [open, setOpen] = useState(false);
  return (
    <section className="board-section board-accordion overdue" aria-label="Overdue">
      <h2 className="board-section-heading board-disclosure">
        <button type="button" aria-expanded={open} onClick={() => setOpen(!open)}>
          <span className="accordion-icon"><LateIcon size={17} /></span>
          <span className="accordion-title">Overdue</span>
          <span className="accordion-count"><RollingCount value={tasks.length} animate /></span>
          <span className="accordion-chevron"><Chevron open={open} /></span>
        </button>
      </h2>
      <Disclosure open={open}>
        <ul className="accordion-body">
          {tasks.map((task) => (
            <TaskCard key={task.id} task={task} day={day} nested late onToggle={() => onDone(task)}
              onWontDo={() => onWont(task)} onOpen={() => onOpen(task)} />
          ))}
        </ul>
      </Disclosure>
    </section>
  );
}
