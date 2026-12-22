import { RollingCount } from "./chrome";
import { CardDisclosure, InlineTaskDetails, InlineHabitDetails } from "./InlineDetails";
import { StreakIcon } from "./icons";
import { createContext, useContext, useEffect, useId, useRef, useState, type ReactNode, type RefObject } from "react";
import type { Habit, Task } from "./api";
import { useReorder, useRowGesture, type Reorder } from "./gestures";
import { GroupIcon, CheckIcon, PriorityIcon, HabitIcon, InfinityIcon, LateIcon } from "./icons";
import { onPaint, SWIPE_LABEL, type Band, type SwipeAction } from "./util";
import { clockLabel, habitTarget, priorityLabel } from "../../shared/schedule.ts";
import { HabitPartnerAvatars, TaskPartnerAvatars, isChecked, sharedCardProgress } from "./shared-completion";

export const SwipesContext = createContext<{ start: SwipeAction; end: SwipeAction }>({ start: "done", end: "open" });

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

function SwipeRow({ id, index, done, canComplete, tone, nested, reorder, onComplete, onOpen, onWontDo, asideLabel = "Won't do", className, children }: SwipeProps) {
  const swipes = useContext(SwipesContext);
  const allowed = (action: SwipeAction) => (action === "off" ? false : action === "done" ? canComplete : action === "wontdo" ? Boolean(onWontDo) : true);
  const act = (action: SwipeAction) => {
    if (action === "done") onComplete();
    else if (action === "wontdo") onWontDo?.();
    else if (action === "open") onOpen();
  };
  const startOn = allowed(swipes.start);
  const endOn = allowed(swipes.end);
  const gesture = useRowGesture({
    id,
    onStart: startOn ? () => act(swipes.start) : undefined,
    onEnd: endOn ? () => act(swipes.end) : undefined,
    reorder,
  });
  const label = (action: SwipeAction) => (action === "wontdo" ? asideLabel : action === "done" ? (done ? "Undo" : "Done") : SWIPE_LABEL[action]);
  const lifted = reorder?.draggingId === id;
  const shift = reorder?.styleOf(id, index);
  return (
    <li
      data-rid={id}
      data-checked={done || undefined}
      className={["swipe", nested ? "nested" : "card", lifted ? "lifted" : "", shift && !lifted ? "shifted" : "", className ?? ""].filter(Boolean).join(" ")}
      style={{ ...shift, ["--group-tone" as string]: tone, ["--group-ink" as string]: onPaint(tone) }}
    >
      <div className="swipe-surface">
      <div className="swipe-back" aria-hidden="true">
        {gesture.offset > 0 && swipes.start !== "off" && <span style={{ color: tone }}>{label(swipes.start)}</span>}
        {gesture.offset < 0 && swipes.end !== "off" && <span className="end">{label(swipes.end)}</span>}
      </div>
      <div
        className="swipe-front"
        data-noflick={startOn || endOn ? "" : undefined}
        data-drag={reorder ? "" : undefined}
        style={{ transform: gesture.offset ? `translateX(${gesture.offset}px)` : undefined, transition: gesture.settling ? undefined : "none" }}
        {...gesture.bind}
      >
        {children}
      </div></div>
    </li>
  );
}

type TaskCardProps = {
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

export function TaskCard({ task, day, showGroup = false, groupCaption = false, late = false, anytime = false, nested = false, index = 0, reorder, onToggle, onOpen, onWontDo }: TaskCardProps) {
  const [expanded, setExpanded] = useState(false);
  const detailsId = useId();
  const checked = isChecked(task), burst = useJustCompleted(checked);
  const tone = task.project?.color ?? FALLBACK_TASK;
  const priority = priorityLabel(task.priority);
  const startsLater = task.startOn != null && task.startOn > day;
  const status = task.assignee ? `Assigned to ${task.assignee.name}` : task.doneWhen === "everyone" && checked && !task.done ? "Waiting for group" : null;
  return <SwipeRow id={task.id} time={task.remindAt} index={index} done={checked} canComplete tone={tone} nested={nested} reorder={reorder} onComplete={onToggle} onOpen={onOpen} onWontDo={onWontDo} className={`task${late ? " late" : ""}${expanded ? " expanded" : ""}`}>
    <div className="card-row progress-card-row" data-group-caption={groupCaption || undefined}>
      <Check done={checked} tone={tone} onTone={onPaint(tone)} burst={burst} waiting={task.doneWhen === "everyone" && checked && !task.done} label={checked ? "Remove check" : "Check off"} segments={task.subtasks?.map(isChecked)} onToggle={onToggle} />

      <button type="button" className="card-body" aria-expanded={expanded} aria-controls={`task-inline-${task.id}-${detailsId}`} onClick={() => setExpanded(value => !value)} onKeyDown={event => { if (event.key === "Escape") setExpanded(false); }}>
        <span className="card-text"><span className="card-title"><Strike text={task.title} done={task.done} /></span><span className="habit-footer">
          {!nested && <span className="card-status meta-group"><GroupIcon id={task.project?.icon} size={11} />{task.project?.name ?? "Inbox"}</span>}
          {(showGroup || groupCaption) && <span className="visually-hidden">Group: {task.project?.name ?? "Inbox"}</span>}
          {late && <span className="card-status" style={{ color: "var(--danger)" }}><LateIcon size={11} />Overdue</span>}
          {startsLater && <span className="card-status">Starts later</span>}
          {anytime && !task.remindAt && <span className="visually-hidden">Anytime</span>}
          {!!task.subtasks?.length && <span className="card-status">{task.subtasks.filter(isChecked).length}/{task.subtasks.length}</span>}
          {status && <span className="card-status">{status}</span>}
        </span></span>
      </button>
      <span className="card-meta">
        {task.remindAt
          ? <span className="card-status">{clockLabel(task.remindAt)}</span>
          : <span className="card-status" title="Anytime" aria-label="Anytime"><InfinityIcon size={12} /></span>}
        {priority && task.priority !== 0 && <span title={`${priority} priority`} style={{ color: task.priority === 3 ? "var(--danger)" : "var(--muted)" }}><PriorityIcon level={task.priority} size={11} /></span>}
      </span>
      <TaskPartnerAvatars task={task} />

    </div>
    <CardDisclosure onClose={() => setExpanded(false)} open={expanded} id={`task-inline-${task.id}-${detailsId}`}><InlineTaskDetails task={task} onOpen={onOpen} /></CardDisclosure>
  </SwipeRow>;
}

type HabitCardProps = {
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

export function HabitCard({ habit, canCheck, groupCaption = false, nested = false, index = 0, reorder, onToggle, onOpen, onAside }: HabitCardProps) {
  const [expanded, setExpanded] = useState(false);
  const detailsId = useId();
  const checked = isChecked(habit), burst = useJustCompleted(checked, 760);
  const target = habitTarget(habit.repeat);
  const count = habit.countToday ?? (checked ? target : 0);
  const gold = habit.streak > 0 && habit.streak >= habit.best;
  const tone = habit.project?.color ?? FALLBACK_HABIT;
  const progress = canCheck ? sharedCardProgress(habit) : null;
  const priority = priorityLabel(habit.priority);
  return <SwipeRow id={habit.id} time={habit.remindAt} index={index} done={checked} canComplete={canCheck} tone={tone} nested={nested} reorder={reorder} onComplete={onToggle} onOpen={onOpen} onWontDo={onAside} asideLabel="Mute reminder" className={`habit${expanded ? " expanded" : ""}`}>
    <div className="card-row progress-card-row" data-group-caption={groupCaption || undefined}>
      {canCheck && <Check done={checked} tone={tone} onTone={onPaint(tone)} burst={burst} label={target > 1 ? `${checked ? "Clear check-ins" : "Check in"}, ${count} of ${target} today` : checked ? "Remove check-in" : "Check in"} fraction={target > 1 ? count / target : undefined} waiting={habit.doneWhen === "everyone" && checked && !habit.doneToday} segments={progress?.checks} progressLabel="people checked in" onToggle={onToggle} />}

      <button type="button" className="card-body" aria-expanded={expanded} aria-controls={`habit-inline-${habit.id}-${detailsId}`} onClick={() => setExpanded(value => !value)} onKeyDown={event => { if (event.key === "Escape") setExpanded(false); }}>
        <span className="card-text"><span className="card-title">{habit.title}</span><span className="habit-footer">
          {!nested && <span className="card-status meta-group">{habit.icon ? <HabitIcon id={habit.icon} /> : <GroupIcon id={habit.project?.icon} size={11} />}{habit.project?.name ?? "Inbox"}</span>}
          {target > 1 && <span className="card-status">{count}/{target} today</span>}
          {habit.doneWhen === "everyone" && checked && !habit.doneToday && <span className="card-status">Waiting</span>}
        </span></span>
      </button>
      <span className="card-meta">
        {habit.remindAt
          ? <span className="card-status">{clockLabel(habit.remindAt)}</span>
          : <span className="card-status" title="Anytime" aria-label="Anytime"><InfinityIcon size={12} /></span>}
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

export function HabitList({ habits, nested, groupCaption, canCheck, canDrag, onToggle, onReorder, onAside, onOpen }: HabitListProps) {
  const reorder = useReorder(habits.map((habit) => habit.id), onReorder);
  const enabled = canDrag && habits.length > 1;
  return (
    <ul className={nested ? "rows nested" : "rows spaced"} ref={reorder.rootRef as RefObject<HTMLUListElement>}>
      {habits.map((habit, index) => (
        <HabitCard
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

export function HabitBand({ band, canCheck, canDrag, onToggle, onReorder, onAside, onOpen }: Omit<HabitListProps, "habits" | "nested"> & { band: Band<Habit> }) {
  return (
    <GroupShell band={band} count={band.items.length} checked={band.items.filter(isChecked).length}>
      <HabitList habits={band.items} nested canCheck={canCheck} canDrag={canDrag} onToggle={onToggle} onReorder={onReorder} onAside={onAside} onOpen={onOpen} />
    </GroupShell>
  );
}
