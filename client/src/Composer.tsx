import { useEffect, useRef, useState, type CSSProperties } from "react";
import { api, today, type Habit, type Priority, type Project, type Task } from "./api";
import { omit, parse, type Kind, type MarkField } from "../../shared/parse.ts";
import { addDays, daysOf, earlyLabel, onOrAfter, priorityLabel, REMIND_EARLY, remindLabel, repeatFromDays, repeatLabel } from "../../shared/schedule.ts";
import { habitIcons } from "../../shared/habit-icons.ts";
import { Caret, CheckIcon, HabitIcon, PriorityIcon } from "./icons";
import { isChecked, SharedPanel } from "./shared-completion";
import { Disclosure } from "./motion";

type Hold = {
  date?: string | null;
  priority?: Priority;
  group?: string | null;
  repeat?: string | null;
  kind?: Kind;
  notes?: string;
  remindAt?: string | null;
  remindEarly?: number | null;
};

const WEEK: Array<[number, string, string]> = [
  [1, "M", "Monday"],
  [2, "T", "Tuesday"],
  [3, "W", "Wednesday"],
  [4, "T", "Thursday"],
  [5, "F", "Friday"],
  [6, "S", "Saturday"],
  [0, "S", "Sunday"],
];

export function Composer({
  task,
  habit,
  projects,
  prefer,
  dueByDefault,
  anchorDay,
  defaultProjectId,
  onClose,
  onSaved,
}: {
  task?: Task;
  habit?: Habit;
  projects: Project[];
  prefer: Kind | "auto";
  dueByDefault: boolean;
  anchorDay?: string;
  defaultProjectId: string | null;
  onClose: () => void;
  onSaved: () => Promise<void>;
}) {
  const day = today();
  const [text, setText] = useState(task?.title ?? habit?.title ?? "");
  const [hold, setHold] = useState<Hold>({});
  const [details, setDetails] = useState(false);
  const [panel, setPanel] = useState<"date" | "priority" | "group" | "remind" | "icon" | null>(null);
  const [icon, setIcon] = useState<string | null | undefined>(undefined);
  const [message, setMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const [pendingChecks, setPendingChecks] = useState<Record<string, boolean>>({});
  const [pendingOrder, setPendingOrder] = useState<string[] | null>(null);
  const savedSteps = task?.subtasks ?? [];
  const steps = pendingOrder
    ? [...savedSteps].sort((a, b) => pendingOrder.indexOf(a.id) - pendingOrder.indexOf(b.id))
    : savedSteps;
  const taskId = task?.id;
  const nextStepId = steps.find((step) => !(pendingChecks[step.id] ?? isChecked(step)))?.id;
  const nextStepRef = useRef<HTMLLIElement>(null);
  const revealedTask = useRef<string | undefined>(undefined);
  useEffect(() => {
    if (!taskId || !nextStepId || revealedTask.current === taskId) return;
    const frame = requestAnimationFrame(() => {
      const step = nextStepRef.current;
      const scroller = step?.closest(".composer-body");
      if (!step || !scroller) return;
      const stepBounds = step.getBoundingClientRect();
      const visible = scroller.getBoundingClientRect();
      if (stepBounds.bottom > visible.bottom) scroller.scrollTop += stepBounds.bottom - visible.bottom + 8;
      revealedTask.current = taskId;
    });
    return () => cancelAnimationFrame(frame);
  }, [taskId, nextStepId]);
  const kept = (key: keyof Hold) => Object.prototype.hasOwnProperty.call(hold, key);
  const leaning = parse(text, { today: day, prefer: task ? "task" : habit ? "habit" : prefer });
  const kind: Kind = kept("kind") ? hold.kind! : leaning.kind;
  const draft = parse(text, {
    today: day,
    groups: projects.filter((project) => project.kind === kind).map((project) => project.name),
    prefer: task ? "task" : habit ? "habit" : prefer,
  });
  const priority: Priority = kept("priority")
    ? hold.priority!
    : draft.heard.priority
      ? draft.priority
      : ((task?.priority ?? habit?.priority ?? 0) as Priority);
  const allowed = projects.filter((project) => project.kind === kind);
  const belongs = (id: string | null) => id == null || allowed.some((project) => project.id === id);
  const savedGroup = task ? task.project?.id ?? null : habit ? habit.project?.id ?? null : defaultProjectId;
  const projectId = kept("group")
    ? belongs(hold.group!) ? hold.group! : null
    : draft.heard.group
      ? draft.group
        ? allowed.find((project) => project.name.toLowerCase() === draft.group?.toLowerCase())?.id ?? null
        : null
      : belongs(savedGroup)
        ? savedGroup
        : null;
  const repeat = kept("repeat") ? hold.repeat! : draft.heard.repeat ? draft.repeat : task?.repeat ?? habit?.repeat ?? null;
  const dueOn = kept("date")
    ? hold.date!
    : draft.heard.date
      ? draft.dueOn
      : task?.dueOn ?? (habit ? null : dueByDefault || draft.heard.remind ? (anchorDay ?? day) : null);
  const notes = kept("notes") ? hold.notes! : draft.heard.notes ? draft.notes : task?.notes ?? habit?.notes ?? "";
  const remindAt = kept("remindAt") ? hold.remindAt ?? null : draft.heard.remind ? draft.remindAt : task?.remindAt ?? habit?.remindAt ?? null;
  const remindEarly = kept("remindEarly") ? hold.remindEarly ?? null : draft.heard.remind ? draft.remindEarly : task?.remindEarly ?? habit?.remindEarly ?? null;
  const schedule = kind === "habit" ? repeat ?? "daily" : repeat;
  const title = draft.title;
  const project = allowed.find((item) => item.id === projectId) ?? null;
  const activeIcon = icon === undefined ? habit?.icon ?? null : icon;

  function keep(patch: Hold, fields: MarkField[] = []) {
    if (fields.length) setText(omit(text, draft.marks, fields));
    setHold((current) => ({ ...current, ...patch }));
    setMessage("");
  }

  function toggleDay(index: number) {
    const base = schedule && !schedule.startsWith("monthly:") ? daysOf(schedule) : [];
    const next = base.includes(index) ? base.filter((dayIndex) => dayIndex !== index) : [...base, index];
    const rule = repeatFromDays(next);
    keep({ repeat: rule, kind: rule ? kind : "task" }, ["repeat"]);
  }

  async function toggleSubtask(step: Task) {
    if (pendingChecks[step.id] !== undefined) return;
    const checked = !isChecked(step);
    setPendingChecks((current) => ({ ...current, [step.id]: checked }));
    try {
      await api.toggleTask(step.id, checked);
      await onSaved();
    } catch (reason) {
      setMessage(reason instanceof Error ? reason.message : "Couldn't update the subtask.");
    } finally {
      setPendingChecks((current) => {
        const next = { ...current };
        delete next[step.id];
        return next;
      });
    }
  }

  async function moveSubtask(index: number, direction: number) {
    if (!task || pendingOrder) return;
    const ids = steps.map((step) => step.id);
    ids.splice(index + direction, 0, ids.splice(index, 1)[0]);
    setPendingOrder(ids);
    setMessage("");
    try {
      await api.orderSubtasks(task.id, ids);
      await onSaved();
    } catch (reason) {
      setMessage(reason instanceof Error ? reason.message : "Couldn't reorder the subtasks.");
    } finally {
      setPendingOrder(null);
    }
  }

  async function save() {
    if (!title || busy) return;
    setBusy(true);
    setMessage("");
    try {
      if (kind === "habit") {
        const body = {
          title,
          projectId,
          categoryId: habit?.category?.id ?? null,
          priority,
          notes: notes.trim() ? notes.trim() : null,
          icon,
          repeat: schedule ?? "daily",
          remindAt,
          remindEarly,
        };
        if (habit) await api.updateHabit(habit.id, body);
        else await api.createHabit(body);
      } else {
        const due = remindAt && !dueOn ? day : repeat && !dueOn ? onOrAfter(repeat, day) : dueOn;
        const body = {
          title,
          projectId,
          categoryId: task?.category?.id ?? null,
          dueOn: due,
          priority,
          notes: notes.trim() ? notes.trim() : null,
          repeat,
          remindAt,
          remindEarly,
        };
        if (task) await api.updateTask(task.id, body);
        else await api.createTask(body);
      }
      void onSaved();
      onClose();
    } catch (reason) {
      setMessage(reason instanceof Error ? reason.message : "Can't reach Tasko.");
      setBusy(false);
    }
  }

  const dateText = dateSummary(kind, dueOn, schedule, day);
  const priorityText = priorityLabel(priority);
  const remindText = remindLabel(remindAt, remindEarly);
  const open = (next: NonNullable<typeof panel>) => setPanel(panel === next ? null : next);

  function chooseReminder(early: number | null) {
    if (early == null) {
      keep({ remindAt: null, remindEarly: null }, ["remind"]);
      return;
    }
    if ("Notification" in window && Notification.permission === "default") void Notification.requestPermission();
    const time = remindAt ?? "09:00";
    keep(kind === "task" && !dueOn ? { remindAt: time, remindEarly: early, date: day } : { remindAt: time, remindEarly: early }, ["remind"]);
  }

  return (
    <form
      data-kind={kind}
      className="composer"
      onSubmit={(event) => {
        event.preventDefault();
        void save();
      }}
    >
      <div className="composer-body">
      <div className="handle" />
      <div className="editor-heading">
        <h2>{task ? "Edit task" : habit ? "Edit habit" : kind === "habit" ? "New habit" : "New task"}</h2>
        <button className="page-close" type="button" onClick={onClose}>Close</button>
      </div>
      <div className="kind-switch" role="tablist" aria-label="Kind">
        <button type="button" role="tab" aria-selected={kind === "task"} onClick={() => keep({ kind: "task" }, ["kind"])}>Task</button>
        <button type="button" role="tab" aria-selected={kind === "habit"} onClick={() => keep({ kind: "habit", repeat: repeat ?? "daily" }, ["kind"])}>Habit</button>
      </div>
      <label className="write">
        <span className="write-mirror" aria-hidden="true">
          {text && <Marked text={text} marks={draft.marks} />}
          {text.endsWith("\n") && "\u200b"}
        </span>
        <textarea
          className="write-input"
          aria-label="What do you want to do?"
          placeholder="Buy milk tomorrow, or shower every day"
          value={text}
          autoFocus={!task && !habit}
          rows={2}
          maxLength={500}
          onChange={(event) => setText(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing) {
              event.preventDefault();
              void save();
            }
          }}
        />
      </label>
      {task && <SharedPanel item={task} />}
      {steps.length > 0 && (
        <ul className="composer-subtasks" aria-label="Subtasks" style={{ "--step-tone": task?.project?.color || "var(--task)" } as CSSProperties}>
          {steps.map((step, index) => (
            <li key={step.id} ref={step.id === nextStepId ? nextStepRef : undefined}>
              <label className="subtask-label">
                <input type="checkbox" checked={pendingChecks[step.id] ?? isChecked(step)} disabled={pendingChecks[step.id] !== undefined} onChange={() => void toggleSubtask(step)} />
                <span className="subtask-check"><CheckIcon size={14} /></span>
                <span className="subtask-title">{step.title}</span>
              </label>
              {steps.length > 1 && (
                <div className="subtask-order">
                  <button type="button" aria-label={`Move ${step.title} up`} disabled={!!pendingOrder || index === 0} onClick={() => void moveSubtask(index, -1)}><Caret /></button>
                  <button type="button" aria-label={`Move ${step.title} down`} disabled={!!pendingOrder || index === steps.length - 1} onClick={() => void moveSubtask(index, 1)}><Caret /></button>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}
      <div className="props">
        <button type="button" className="prop" aria-expanded={panel === "date"} onClick={() => open("date")}>
          <span>When</span>
          <strong data-tone={dateText === "Date" ? undefined : "date"}>{dateText === "Date" ? "Anytime" : dateText}</strong>
        </button>
        <Disclosure open={panel === "date"}>
          <div className="chooser">
            <p className="chooser-label">Date</p>
            <div className="pills">
              <button type="button" className="pill" aria-pressed={kind === "task" && dueOn === day && !schedule} onClick={() => keep({ date: day, repeat: null, kind: "task" }, ["date", "repeat"])}>Today</button>
              <button type="button" className="pill" aria-pressed={dueOn === addDays(day, 1) && !schedule} onClick={() => keep({ date: addDays(day, 1), repeat: null, kind: kind === "habit" ? "task" : kind }, ["date", "repeat"])}>Tomorrow</button>
              <button type="button" className="pill" aria-pressed={dueOn === addDays(day, 7) && !schedule} onClick={() => keep({ date: addDays(day, 7), repeat: null, kind: kind === "habit" ? "task" : kind }, ["date", "repeat"])}>Next week</button>
              <button type="button" className="pill" aria-pressed={!dueOn && !schedule} onClick={() => keep({ date: null, repeat: null, kind: "task" }, ["date", "repeat"])}>No date</button>
            </div>
            <input className="field" type="date" aria-label="Pick a date" value={dueOn ?? ""} onChange={(event) => keep({ date: event.target.value || null, kind: "task" }, ["date"])} />
            <p className="chooser-label">Repeat</p>
            <div className="pills">
              <button type="button" className="pill" aria-pressed={schedule === "daily"} onClick={() => keep({ repeat: "daily", kind: "habit", date: null }, ["repeat", "date"])}>Every day</button>
              <button type="button" className="pill" aria-pressed={schedule === "weekdays"} onClick={() => keep({ repeat: "weekdays", kind: "habit", date: null }, ["repeat", "date"])}>Weekdays</button>
              <button type="button" className="pill" aria-pressed={Boolean(schedule?.startsWith("monthly:"))} onClick={() => keep({ repeat: `monthly:${Number((dueOn ?? day).slice(8))}`, kind }, ["repeat"])}>Every month</button>
              <button type="button" className="pill" aria-pressed={!schedule} onClick={() => keep({ repeat: null, kind: "task" }, ["repeat"])}>Once</button>
            </div>
            <div className="week" role="group" aria-label="Days">
              {WEEK.map(([index, label, name]) => (
                <button
                  key={name}
                  type="button"
                  className="day"
                  aria-label={name}
                  aria-pressed={Boolean(schedule && !schedule.startsWith("monthly:") && daysOf(schedule).includes(index))}
                  onClick={() => toggleDay(index)}
                >
                  {label}
                </button>
              ))}
            </div>
          </div>
        </Disclosure>
        <button type="button" className="prop" aria-expanded={panel === "group"} onClick={() => open("group")}>
          <span>Group</span>
          <strong data-tone="group">
            {project && <i className="dot" style={{ background: project.color }} />}
            {project?.name ?? "Inbox"}
          </strong>
        </button>
        <Disclosure open={panel === "group"}>
          <div className="chooser">
            <div className="pills">
              <button type="button" className="pill" aria-pressed={projectId == null} onClick={() => keep({ group: null }, ["group"])}>Inbox</button>
              {allowed.map((item) => (
                <button key={item.id} type="button" className="pill" aria-pressed={projectId === item.id} onClick={() => keep({ group: item.id }, ["group"])}>
                  <i className="dot" style={{ background: item.color }} />
                  {item.name}
                </button>
              ))}
            </div>
          </div>
        </Disclosure>
        {kind === "habit" && (
          <>
            <button type="button" className="prop" aria-expanded={panel === "icon"} onClick={() => open("icon")}>
              <span>Icon</span>
              <strong>{habitIcons.find((choice) => choice.id === activeIcon)?.label ?? "None"}</strong>
            </button>
            <Disclosure open={panel === "icon"}>
              <div className="habit-icon-picker" role="group" aria-label="Habit icon">
                {habitIcons.map((choice) => (
                  <button key={choice.id ?? "none"} type="button" aria-pressed={choice.id === activeIcon} onClick={() => { setIcon(choice.id); setPanel(null); }}>
                    <HabitIcon id={choice.id} />
                    {choice.label}
                  </button>
                ))}
              </div>
            </Disclosure>
          </>
        )}
      </div>
      <button type="button" className="edit-details" aria-expanded={details} aria-controls="editor-details"
        onClick={() => {
          if (details && (panel === "priority" || panel === "remind")) setPanel(null);
          setDetails(!details);
        }}>
        {details ? "Hide details" : "More details"}
      </button>
      <Disclosure id="editor-details" open={details}>
      <textarea
        className="notes"
        aria-label="Description"
        placeholder="Add a note"
        value={notes}
        rows={2}
        maxLength={2000}
        onChange={(event) => keep({ notes: event.target.value })}
      />
      <div className="props">
        <button type="button" className="prop" aria-expanded={panel === "priority"} onClick={() => open("priority")}>
          <span>Priority</span>
          <strong data-tone={priority ? `pri-${priority}` : undefined}>
            {kind === "task" && priority !== 0 && <PriorityIcon level={priority} size={14} />}
            {priorityText ?? "None"}
          </strong>
        </button>
        <Disclosure open={panel === "priority"}>
          <div className="chooser">
            <div className="pills">
              {([0, 1, 2, 3] as Priority[]).map((value) => (
                <button key={value} type="button" className="pill" data-pri={value} aria-pressed={priority === value} onClick={() => keep({ priority: value }, ["priority"])}>
                  {priorityLabel(value) ?? "None"}
                </button>
              ))}
            </div>
          </div>
        </Disclosure>
        <button type="button" className="prop" aria-expanded={panel === "remind"} onClick={() => open("remind")}>
          <span>Remind</span>
          <strong data-tone={remindText ? "remind" : undefined}>{remindText ?? "None"}</strong>
        </button>
        <Disclosure open={panel === "remind"}>
          <div className="chooser">
            <input
              className="field"
              type="time"
              aria-label="Reminder time"
              value={remindAt ?? ""}
              onChange={(event) => {
                const time = event.target.value;
                if (!time) chooseReminder(null);
                else {
                  if ("Notification" in window && Notification.permission === "default") void Notification.requestPermission();
                  keep(kind === "task" && !dueOn ? { remindAt: time, remindEarly: remindEarly ?? 0, date: day } : { remindAt: time, remindEarly: remindEarly ?? 0 }, ["remind"]);
                }
              }}
            />
            <div className="pills">
              {REMIND_EARLY.map((early) => (
                <button key={early} type="button" className="pill" aria-pressed={remindAt != null && remindEarly === early} onClick={() => chooseReminder(early)}>
                  {earlyLabel(early)}
                </button>
              ))}
              <button type="button" className="pill" aria-pressed={remindAt == null} onClick={() => chooseReminder(null)}>None</button>
            </div>
            <p className="note">Notifies while Tasko is open.</p>
          </div>
        </Disclosure>
      </div>
      </Disclosure>
      {message && <p className="sheet-error" role="status">{message}</p>}
      </div>
      <div className="composer-foot">
        <button className="add-pill" type="submit" disabled={!title || busy}>{busy ? (task || habit ? "Saving" : "Adding") : task || habit ? "Save" : "Add"}</button>
        {(task || habit) && (
          <button
            className="composer-delete"
            type="button"
            onClick={() => {
              const remove = task ? api.deleteTask(task.id) : api.deleteHabit(habit!.id);
              void remove.then(() => {
                void onSaved();
                onClose();
              }).catch((reason) => setMessage(reason instanceof Error ? reason.message : "Couldn’t delete this entry."));
            }}
          >
            Delete
          </button>
        )}
      </div>
    </form>
  );
}

function Marked({ text, marks }: { text: string; marks: Array<{ start: number; end: number }> }) {
  const ranges = [...marks].sort((a, b) => a.start - b.start);
  const nodes: Array<{ text: string; mark: boolean }> = [];
  let cursor = 0;
  for (const mark of ranges) {
    if (mark.start < cursor) continue;
    if (mark.start > cursor) nodes.push({ text: text.slice(cursor, mark.start), mark: false });
    nodes.push({ text: text.slice(mark.start, mark.end), mark: true });
    cursor = mark.end;
  }
  if (cursor < text.length) nodes.push({ text: text.slice(cursor), mark: false });
  return nodes.map((node, index) => node.mark ? <mark key={index}>{node.text}</mark> : <span key={index}>{node.text}</span>);
}

function dateSummary(kind: Kind, dueOn: string | null, schedule: string | null, day: string): string {
  const when = !dueOn ? null : dueOn === day ? "Today" : dueOn === addDays(day, 1) ? "Tomorrow" : new Date(`${dueOn}T00:00:00`).toLocaleDateString("en-US", { month: "short", day: "numeric" });
  const repeat = schedule ? repeatLabel(schedule) : null;
  if (kind === "habit") return repeat ?? "Every day";
  if (when && repeat) return `${when} · ${repeat}`;
  return when ?? repeat ?? "Date";
}
