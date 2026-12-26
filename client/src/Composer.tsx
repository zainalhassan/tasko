import { useState, useRef } from "react";
import { api, today, type Habit, type Milestone, type Priority, type Project, type Task } from "./api";
import { omit, parse, type Kind, type MarkField } from "../../shared/parse.ts";
import { addDays, daysOf, earlyLabel, onOrAfter, priorityLabel, REMIND_EARLY, remindLabel, repeatFromDays, repeatLabel } from "../../shared/schedule.ts";
import { habitIcons } from "../../shared/habit-icons.ts";
import { CalendarIcon, GroupIcon, HabitIcon, PriorityIcon, BellIcon, NotesIcon, PlusIcon, HabitsIcon } from "./icons";
import { SharedPanel, isChecked } from "./shared-completion";
import { Disclosure, SheetHandle } from "./motion";

type Hold = {
  date?: string | null;
  priority?: Priority;
  group?: string | null;
  milestone?: string | null;
  repeat?: string | null;
  kind?: Kind;
  notes?: string;
  remindAt?: string | null;
  remindEarly?: number | null;
};

function captureId(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(16));
  bytes[6] = (bytes[6] & 15) | 64;
  bytes[8] = (bytes[8] & 63) | 128;
  const hex = Array.from(bytes, byte => byte.toString(16).padStart(2, "0")).join("");
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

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
  defaultMilestoneId,
  milestones = [],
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
  defaultMilestoneId?: string | null;
  milestones?: Milestone[];
  onClose: () => void;
  onSaved: () => Promise<void>;
}) {
  const day = today();
  const [text, setText] = useState(task?.title ?? habit?.title ?? "");
  const [hold, setHold] = useState<Hold>({});
  const [panel, setPanel] = useState<"date" | "repeat" | "priority" | "group" | "milestone" | "remind" | "icon" | "notes" | null>(null);
  const [icon, setIcon] = useState<string | null | undefined>(undefined);
  const [message, setMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const [steps, setSteps] = useState(() => (task?.subtasks ?? []).map(step => ({ id: step.id, title: step.title, checked: isChecked(step) })));
  const [newStep, setNewStep] = useState("");
  const parentId = useRef(captureId());
  const createdSteps = useRef(new Set<string>());
  const appliedChecks = useRef(new Map<string, boolean>());
  const changedChecks = useRef(new Set<string>());
  const parentCreated = useRef(false);
  const removedSteps = useRef(new Set<string>());
  const originalSteps = task?.subtasks ?? [];
  function appendStep() {
    if (!newStep.trim()) return;
    setSteps(current => [...current, { id: captureId(), title: newStep.trim(), checked: false }]);
    setNewStep("");
  }

  const kept = (key: keyof Hold) => Object.prototype.hasOwnProperty.call(hold, key);
  const leaning = parse(text, { today: day, prefer: task ? "task" : habit ? "habit" : prefer });
  const kind: Kind = task ? "task" : habit ? "habit" : kept("kind") ? hold.kind! : leaning.kind;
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
      : task?.dueOn ?? (habit ? null : draft.heard.remind ? day : dueByDefault && !task ? (anchorDay ?? day) : null);
  const notes = kept("notes") ? hold.notes! : draft.heard.notes ? draft.notes : task?.notes ?? habit?.notes ?? "";
  const remindAt = kept("remindAt") ? hold.remindAt ?? null : draft.heard.remind ? draft.remindAt : task?.remindAt ?? habit?.remindAt ?? null;
  const remindEarly = kept("remindEarly") ? hold.remindEarly ?? null : draft.heard.remind ? draft.remindEarly : task?.remindEarly ?? habit?.remindEarly ?? null;
  const schedule = kind === "habit" ? repeat ?? "daily" : repeat;
  const title = draft.title;
  const project = allowed.find((item) => item.id === projectId) ?? null;
  const projectMilestones = milestones.filter((item) => item.projectId === projectId).sort((a, b) => a.position - b.position);
  const savedMilestone = task?.milestone?.id ?? defaultMilestoneId ?? null;
  const milestoneId = kind !== "task" || !projectId
    ? null
    : kept("milestone")
      ? (projectMilestones.some((item) => item.id === hold.milestone) ? hold.milestone! : null)
      : projectMilestones.some((item) => item.id === savedMilestone)
        ? savedMilestone
        : null;
  const milestone = projectMilestones.find((item) => item.id === milestoneId) ?? null;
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

  async function save() {
    if (!title || busy || (kind === "task" && steps.some(step => !step.title.trim()))) return;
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
          milestoneId,
          categoryId: task?.category?.id ?? null,
          dueOn: due,
          priority,
          notes: notes.trim() ? notes.trim() : null,
          repeat,
          remindAt,
          remindEarly,
        };
        const parent = task || parentCreated.current
          ? await api.updateTask(task?.id ?? parentId.current, body)
          : await api.createTask({ ...body, id: parentId.current });
        parentCreated.current = true;
        const wanted = [...steps, ...(newStep.trim() ? [{ id: captureId(), title: newStep.trim(), checked: false }] : [])]
          .map(step => ({ ...step, title: step.title.trim() })).filter(step => step.title);
        if (newStep.trim()) { setSteps(wanted); setNewStep(""); }
        for (const id of [...originalSteps.map(step => step.id), ...createdSteps.current]) {
          if (!wanted.some(step => step.id === id) && !removedSteps.current.has(id)) {
            await api.deleteTask(id);
            removedSteps.current.add(id);
            createdSteps.current.delete(id);
          }
        }
        for (const step of wanted) {
          const original = originalSteps.find(item => item.id === step.id);
          if (original || createdSteps.current.has(step.id)) {
            if (original?.title !== step.title) await api.updateTask(step.id, { title: step.title });
          } else {
            await api.createTask({ id: step.id, title: step.title, parentId: parent.id, projectId, dueOn: due, priority: 0, notes: null, repeat: null, categoryId: null });
            createdSteps.current.add(step.id);
          }
          const serverChecked = appliedChecks.current.get(step.id) ?? (original ? isChecked(original) : false);
          if (changedChecks.current.has(step.id) && step.checked !== serverChecked) {
            await api.toggleTask(step.id, step.checked);
            appliedChecks.current.set(step.id, step.checked);
          }
        }
        if (wanted.length > 1) await api.orderSubtasks(parent.id, wanted.map(step => step.id));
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
      data-edit={task || habit ? "true" : undefined}
      className="composer"
      onSubmit={(event) => {
        event.preventDefault();
        void save();
      }}
    >
      <div className="composer-body">
      <SheetHandle onClose={onClose} />
      <div className="capture-head">
        {task || habit ? <h2>{task ? "Edit task" : "Edit habit"}</h2> : <h2>Quick add</h2>}

      </div>
      {!task && !habit && prefer === "auto" && <div className="kind-switch" role="group" aria-label="Entry type">
        <button type="button" aria-pressed={kind === "task"} onClick={() => keep({ kind: "task" }, ["kind"])}>Task</button>
        <button type="button" aria-pressed={kind === "habit"} onClick={() => keep({ kind: "habit", repeat: repeat ?? "daily" }, ["kind"])}>Habit</button>
      </div>}
      <label className="write">
        <span className="write-mirror" aria-hidden="true">
          {text && <Marked text={text} marks={draft.marks} />}
          {text.endsWith("\n") && "\u200b"}
        </span>
        <textarea
          className="write-input"
          aria-label="What do you want to do?"
          placeholder={kind === "habit" ? "Habit name" : "Task name"}
          value={text}
          data-initial-focus={!task && !habit ? "" : undefined}
          rows={1}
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
      {kind === "task" && <div className="capture-steps" aria-label="Subtasks">
        {steps.map((step, index) => <div className="capture-step" key={step.id}>
          <button type="button" className="capture-step-toggle" disabled={busy}
            aria-label={`${step.checked ? "Mark incomplete" : "Complete"}: ${step.title}`} aria-pressed={step.checked}
            onClick={() => {
              changedChecks.current.add(step.id);
              setSteps(current => current.map(item => item.id === step.id ? { ...item, checked: !item.checked } : item));
            }}>
            <span className="capture-step-check" aria-hidden="true" data-done={step.checked || undefined} />
          </button>
          <input type="text" aria-label={`Subtask ${index + 1}`} value={step.title}
            onChange={event => setSteps(current => current.map(item => item.id === step.id ? { ...item, title: event.target.value } : item))}
            maxLength={200} />
          <button type="button" disabled={index === 0} aria-label="Move subtask up" onClick={() => setSteps(current => {
            const next = [...current]; [next[index - 1], next[index]] = [next[index], next[index - 1]]; return next;
          })}>↑</button>
          <button type="button" aria-label="Remove subtask" onClick={() => setSteps(current => current.filter(item => item.id !== step.id))}>×</button>
        </div>)}
        <div className="capture-step"><input type="text" aria-label="Add a subtask" placeholder="Add a subtask" value={newStep} maxLength={200} onChange={event => setNewStep(event.target.value)}
          onKeyDown={event => { if (event.key === "Enter") { event.preventDefault(); appendStep(); } }} />
          <button type="button" aria-label="Add subtask" disabled={!newStep.trim()} onClick={appendStep}><PlusIcon /></button>
        </div>
      </div>}
      <div className="capture-tools" aria-label="Task properties">
        {([
          ["date", dateText, <CalendarIcon size={20} />],
          ["repeat", repeat ? repeatLabel(repeat) : "Repeat", <HabitsIcon size={20} />],
          ["group", project?.name ?? "Inbox", <GroupIcon id={project?.icon} size={20} />],
          ...(kind === "task" && projectId ? [["milestone", milestone?.name ?? "Milestone", <GroupIcon size={20} />] as const] : []),
          ["priority", priorityText ?? "Priority", <PriorityIcon level={priority || 1} size={20} />],
          ["remind", remindText ?? "Reminder", <BellIcon size={20} />],
          ["notes", "Notes", <NotesIcon size={20} />],
          ...(kind === "habit" ? [["icon", "Habit icon", <HabitsIcon size={20} />]] : []),
        ] as const).map(([id, label, glyph]) => <button key={id as string} type="button" aria-label={String(label)} title={String(label)}
          aria-pressed={id === "date" ? Boolean(dueOn) : id === "repeat" ? Boolean(repeat) : id === "group" ? Boolean(projectId) : id === "milestone" ? Boolean(milestoneId) : id === "priority" ? priority !== 0 : id === "remind" ? Boolean(remindAt) : id === "notes" ? Boolean(notes) : Boolean(activeIcon)} aria-expanded={panel === id} onClick={() => open(id as NonNullable<typeof panel>)}>{glyph}</button>)}
      </div>
      {task && <SharedPanel item={task} />}
      <Disclosure id="editor-details" open={panel !== null}>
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
          </div>
        </Disclosure>
        <Disclosure open={panel === "repeat"}>
          <div className="chooser">
            <p className="chooser-label">Repeat</p>
            <div className="pills">
              <button type="button" className="pill" aria-pressed={schedule === "daily:2"} onClick={() => keep({ repeat: "daily:2", kind: "habit", date: null }, ["repeat", "date"])}>Twice a day</button>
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
          <span>{kind === "habit" ? "Group" : "Project"}</span>
          <strong data-tone="group">
            {project && <i className="dot" style={{ background: project.color }} />}
            {project?.name ?? "Inbox"}
          </strong>
        </button>
        <Disclosure open={panel === "group"}>
          <div className="chooser">
            <div className="pills">
              <button type="button" className="pill" aria-pressed={projectId == null} onClick={() => keep({ group: null, milestone: null }, ["group"])}>Inbox</button>
              {allowed.map((item) => (
                <button key={item.id} type="button" className="pill" aria-pressed={projectId === item.id} onClick={() => keep({ group: item.id, milestone: item.id === projectId ? milestoneId : null }, ["group"])}>
                  <i className="dot" style={{ background: item.color }} />
                  {item.name}
                </button>
              ))}
            </div>
          </div>
        </Disclosure>
        {kind === "task" && projectId && <Disclosure open={panel === "milestone"}>
          <div className="chooser">
            <p className="chooser-label">Milestone</p>
            <div className="pills">
              <button type="button" className="pill" aria-pressed={milestoneId == null} onClick={() => keep({ milestone: null })}>Project only</button>
              {projectMilestones.map((item) => (
                <button key={item.id} type="button" className="pill" aria-pressed={milestoneId === item.id} onClick={() => keep({ milestone: item.id })}>{item.name}</button>
              ))}
            </div>
          </div>
        </Disclosure>}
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
      <Disclosure open={panel === "notes"}>
      <textarea
        className="notes"
        aria-label="Description"
        placeholder="Add a note"
        value={notes}
        rows={2}
        maxLength={2000}
        onChange={(event) => keep({ notes: event.target.value })}
      />
      </Disclosure>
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
        <button className="add-pill" type="submit" disabled={!title || busy || (kind === "task" && steps.some(step => !step.title.trim()))}>{busy ? (task || habit ? "Saving" : "Adding") : task || habit ? "Save changes" : kind === "habit" ? "Add habit" : "Add task"}</button>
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
