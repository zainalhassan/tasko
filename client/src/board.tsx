import { createContext, useContext, useEffect, useRef, useState, type CSSProperties, type ReactNode, type RefObject } from "react";
import type { Habit, Task } from "./api";
import { useReorder, useRowGesture, type Reorder } from "./gestures";
import { BellIcon, CalendarIcon, CheckIcon, FlagIcon, HabitIcon, InfinityIcon, LateIcon } from "./icons";
import { glance, onPaint, SWIPE_LABEL, type Band, type SwipeAction } from "./util";
import { clockLabel, priorityLabel, remindLabel } from "../../shared/schedule.ts";
import { isChecked, SharedBadge } from "./shared-completion";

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

function Chip({ text, dot, tone, fill }: { text: string; dot?: string | null; tone?: string; fill?: string }) {
  const style: CSSProperties = {};
  if (tone) style.color = tone;
  if (fill) style.background = fill;
  return (
    <span className="chip" style={style}>
      {dot && <i className="dot" style={{ background: dot }} />}
      <span>{text}</span>
    </span>
  );
}

function Check({ done, tone, onTone, label, burst, steps, onToggle }: { done: boolean; tone: string; onTone: string; label: string; burst: boolean; steps?: Task[]; onToggle: () => void }) {
  const total = steps?.length ?? 0;
  const completed = steps?.filter((step) => step.done).length ?? 0;
  const segment = 100 / total;
  const gap = total === 1 ? 0 : Math.min(2.2, segment / 3);
  return (
    <button
      type="button"
      className={burst ? "check burst" : "check"}
      aria-pressed={done}
      aria-label={total ? `${label}, ${completed} of ${total} subtasks complete` : label}
      style={{ ["--tone" as string]: tone, ["--on" as string]: onTone }}
      onClick={onToggle}
    >
      <span className="ring" />
      {total > 0 && (
        <svg className="subtask-progress" viewBox="0 0 32 32" aria-hidden="true">
          {steps?.map((step, index) => (
            <circle key={step.id} cx="16" cy="16" r="15" pathLength="100"
              strokeOpacity={step.done ? 1 : 0.25}
              strokeDasharray={`${segment - gap} ${100 - segment + gap}`}
              strokeDashoffset={-index * segment - gap / 2} />
          ))}
        </svg>
      )}
      <span className="disc">
        <CheckIcon size={12} />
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
      className={["swipe", nested ? "nested" : "card", lifted ? "lifted" : "", shift && !lifted ? "shifted" : "", className ?? ""].filter(Boolean).join(" ")}
      style={shift}
    >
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
      </div>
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
  const checked = isChecked(task);
  const burst = useJustCompleted(checked);
  const tone = task.project?.color ?? FALLBACK_TASK;
  const reminder = task.remindAt ? remindLabel(task.remindAt, task.remindEarly) : null;
  const priority = priorityLabel(task.priority);
  const startsLater = task.startOn != null && task.startOn > day;
  const note = glance(task.notes);
  const priorityTone = task.priority === 3 ? "var(--danger)" : task.priority === 2 ? "var(--today)" : "var(--task)";
  return (
    <SwipeRow id={task.id} index={index} done={checked} canComplete tone={tone} nested={nested} reorder={reorder} onComplete={onToggle} onOpen={onOpen} onWontDo={onWontDo}>
      <div className="card-row task-card-row" data-group-caption={groupCaption || undefined}>
        <Check done={checked} tone={tone} onTone={onPaint(tone)} burst={burst} label={checked ? "Remove check" : "Check off"} steps={task.subtasks} onToggle={onToggle} />
        <button type="button" className="card-body" onClick={onOpen}>
          <span className="card-text">
            <span className="card-title">
              <Strike text={task.title} done={task.done} />
            </span>
            {groupCaption && (
              <span className="task-group-caption">
                <i aria-hidden="true" style={{ background: tone }} />
                <span>{task.project?.name ?? "Inbox"}</span>
              </span>
            )}
            {note && <span className="card-sub">{note}</span>}
            <SharedBadge item={task} />
            {showGroup && (
              <span className="chips">
                <Chip text={task.project?.name ?? "Inbox"} dot={tone} />
              </span>
            )}
          </span>
          {(priority || late || startsLater || anytime || reminder) && (
            <span className="task-meta">
              {priority && (
                <span role="img" aria-label={`${priority} priority`} title={`${priority} priority`} style={{ color: priorityTone }}>
                  <FlagIcon size={14} />
                </span>
              )}
              {late && <span role="img" aria-label="Late" title="Late" style={{ color: "var(--danger)" }}><LateIcon size={14} /></span>}
              {startsLater && <span role="img" aria-label="Starts later" title="Starts later"><CalendarIcon size={14} /></span>}
              {anytime && <span role="img" aria-label="Anytime" title="Anytime"><InfinityIcon size={14} /></span>}
              {reminder && task.remindAt && (
                <span className="task-reminder" aria-label={`Reminder ${reminder}`} title={`Reminder ${reminder}`}>
                  <BellIcon size={13} />
                  <span>{clockLabel(task.remindAt)}</span>
                </span>
              )}
            </span>
          )}
        </button>
      </div>
    </SwipeRow>
  );
}

type HabitCardProps = {
  habit: Habit;
  canCheck: boolean;
  nested?: boolean;
  index?: number;
  reorder?: Reorder | null;
  onToggle: () => void;
  onOpen: () => void;
  onAside?: () => void;
};

export function HabitCard({ habit, canCheck, nested = false, index = 0, reorder, onToggle, onOpen, onAside }: HabitCardProps) {
  const checked = isChecked(habit);
  const burst = useJustCompleted(checked, 760);
  const tone = habit.project?.color ?? FALLBACK_HABIT;
  const reminder = habit.remindAt ? remindLabel(habit.remindAt, habit.remindEarly) : null;
  const gold = (habit.checkedByMe ?? checked) && habit.streak > 0;
  return (
    <SwipeRow
      id={habit.id}
      index={index}
      done={checked}
      canComplete={canCheck}
      tone={tone}
      nested={nested}
      reorder={reorder}
      onComplete={onToggle}
      onOpen={onOpen}
      onWontDo={onAside}
      asideLabel="Mute reminder"
      className="habit"
    >
      <div className="card-row">
        {canCheck && <Check done={checked} tone={tone} onTone={onPaint(tone)} burst={burst} label={checked ? "Remove check-in" : "Check in"} onToggle={onToggle} />}
        <button type="button" className="card-body" onClick={onOpen} data-solo={canCheck ? undefined : ""}>
          <span className="card-text">
            <span className="card-title habit-title">{habit.icon && <HabitIcon id={habit.icon} />}{habit.title}</span>
            <SharedBadge item={habit} />
          </span>
          {reminder && <span className="reminder">{reminder}</span>}
          <span className={gold ? (burst ? "streak gold shine" : "streak gold") : habit.streak > 0 ? "streak live" : "streak"} aria-label={`${habit.streak} day streak`}>
            {habit.streak}
          </span>
        </button>
      </div>
    </SwipeRow>
  );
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

export function GroupShell({ band, count, children }: { band: { name: string; color: string | null }; count: number; children: ReactNode }) {
  return (
    <section className="shell">
      <header>
        <i className="bar" style={{ background: band.color ?? "var(--faint)" }} />
        <span className="shell-name">{band.name}</span>
        <span className="shell-count">{count}</span>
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
  anytime?: boolean;
  late?: boolean;
  showGroup?: boolean;
  groupCaption?: boolean;
  onToggle: (task: Task) => void;
  onReorder: (ids: string[]) => void;
  onWontDo?: (task: Task) => void;
  onOpen: (task: Task) => void;
};

export function TaskList({ tasks, day, nested, canDrag, anytime, late, showGroup, groupCaption, onToggle, onReorder, onWontDo, onOpen }: TaskListProps) {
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
          anytime={anytime || !task.dueOn}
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
  onToggle,
  onReorder,
  onWontDo,
  onOpen,
}: {
  band: Band<TaskFace>;
  day: string;
  canDrag: boolean;
  onToggle: (task: Task) => void;
  onReorder: (ids: string[]) => void;
  onWontDo?: (task: Task) => void;
  onOpen: (task: Task) => void;
}) {
  const open = band.items.filter((face) => !face.task.done).sort((a, b) => a.task.position - b.task.position);
  const finished = band.items.filter((face) => face.task.done);
  return (
    <GroupShell band={band} count={band.items.length}>
      {open.length > 0 && (
        <TaskList
          tasks={open.map((face) => face.task)}
          day={day}
          nested
          canDrag={canDrag}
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
  canCheck: boolean;
  canDrag: boolean;
  onToggle: (habit: Habit) => void;
  onReorder: (ids: string[]) => void;
  onAside?: (habit: Habit) => void;
  onOpen: (habit: Habit) => void;
};

export function HabitList({ habits, nested, canCheck, canDrag, onToggle, onReorder, onAside, onOpen }: HabitListProps) {
  const reorder = useReorder(habits.map((habit) => habit.id), onReorder);
  const enabled = canDrag && habits.length > 1;
  return (
    <ul className={nested ? "rows nested" : "rows spaced"} ref={reorder.rootRef as RefObject<HTMLUListElement>}>
      {habits.map((habit, index) => (
        <HabitCard
          key={habit.id}
          habit={habit}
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
    <GroupShell band={band} count={band.items.length}>
      <HabitList habits={band.items} nested canCheck={canCheck} canDrag={canDrag} onToggle={onToggle} onReorder={onReorder} onAside={onAside} onOpen={onOpen} />
    </GroupShell>
  );
}
