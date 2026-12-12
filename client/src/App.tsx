import { useCallback, useEffect, useLayoutEffect, useRef, useState, type FormEvent } from "react";
import { api, palette, today, type GroupKind, type Habit, type Project, type Task } from "./api";
import { Composer } from "./Composer";
import { HabitDetail } from "./HabitDetail";
import { addDays, fireAt, occursOn, priorityLabel, remindLabel, repeatLabel } from "../../shared/schedule.ts";

const NAME_KEY = "tasko.name";
const THEME_KEY = "tasko.theme";
const VIEW_KEY = "tasko.view";
const TASK_GROUP_KEY = "tasko.group.task";
const HABIT_GROUP_KEY = "tasko.group.habit";
const GROUP_KEY = "tasko.group";

type ThemeChoice = "light" | "dark" | "system";
type View = "tasks" | "habits";
type Sheet =
  | { kind: "compose"; task?: Task; habit?: Habit; prefer?: "task" | "habit" | "auto" }
  | { kind: "habit"; habit: Habit };
type PendingDelete = { project: Project; open: number; done: number; habits: number };

function readTheme(): ThemeChoice {
  const value = localStorage.getItem(THEME_KEY);
  if (value === "light" || value === "dark" || value === "system") return value;
  return "system";
}

function readName(): string | null {
  const value = localStorage.getItem(NAME_KEY)?.trim();
  return value ? value : null;
}

function readView(): View {
  return localStorage.getItem(VIEW_KEY) === "habits" ? "habits" : "tasks";
}

function useTheme() {
  const [choice, setChoice] = useState<ThemeChoice>(() => readTheme());
  useEffect(() => {
    localStorage.setItem(THEME_KEY, choice);
    const media = window.matchMedia("(prefers-color-scheme: dark)");
    const apply = () => {
      const dark = choice === "dark" || (choice === "system" && media.matches);
      const root = document.documentElement;
      root.dataset.theme = dark ? "dark" : "light";
      root.style.colorScheme = dark ? "dark" : "light";
      document.querySelector('meta[name="theme-color"]')?.setAttribute("content", dark ? "#121622" : "#f3eee6");
    };
    apply();
    media.addEventListener("change", apply);
    return () => media.removeEventListener("change", apply);
  }, [choice]);
  return { choice, setChoice };
}

function dayName(focus: string, day: string): string {
  if (focus === day) return "Today";
  if (focus === addDays(day, 1)) return "Tomorrow";
  if (focus === addDays(day, -1)) return "Yesterday";
  return new Date(`${focus}T00:00:00`).toLocaleDateString("en-US", { weekday: "long", month: "short", day: "numeric" });
}

function dueLabel(dueOn: string, day: string): string {
  if (dueOn === day) return "Today";
  if (dueOn < day) return "Overdue";
  return new Date(`${dueOn}T00:00:00`).toLocaleDateString("en-US", { month: "short", day: "numeric" });
}

function compareTasks(a: Task, b: Task, day: string): number {
  const rank = (task: Task) => {
    if (task.done) return 4;
    if (task.dueOn && task.dueOn < day) return 0;
    if (task.dueOn === day) return 1;
    if (task.dueOn) return 2;
    return 3;
  };
  const diff = rank(a) - rank(b);
  if (diff !== 0) return diff;
  if (a.priority !== b.priority) return b.priority - a.priority;
  if (a.dueOn && b.dueOn && a.dueOn !== b.dueOn) return a.dueOn < b.dueOn ? -1 : 1;
  return a.title.localeCompare(b.title);
}

function reserved(name: string): boolean {
  const key = name.trim().toLowerCase();
  return key === "inbox" || key === "all";
}

export function App() {
  const theme = useTheme();
  const [name, setName] = useState<string | null>(() => readName());
  if (!name) return <Onboarding theme={theme} onDone={setName} />;
  return <Home name={name} onName={setName} theme={theme} />;
}

function Onboarding({ theme, onDone }: { theme: ReturnType<typeof useTheme>; onDone: (name: string) => void }) {
  const [name, setName] = useState("");
  const ready = name.trim().length > 0;
  return (
    <div className="app onboard">
      <p className="kicker">Tasko</p>
      <h1>What should we call you?</h1>
      <p className="lead">Groups come later. Inbox holds anything you have not filed.</p>
      <input
        className="field"
        aria-label="Your name"
        placeholder="Your name"
        maxLength={40}
        value={name}
        autoFocus
        autoComplete="name"
        onChange={(event) => setName(event.target.value)}
      />
      <label className="field-label">Appearance</label>
      <ThemeSwitch choice={theme.choice} onChange={theme.setChoice} />
      <div className="onboard-foot">
        <button
          className="add-pill wide"
          type="button"
          disabled={!ready}
          onClick={() => {
            const next = name.trim().replace(/\s+/g, " ");
            localStorage.setItem(NAME_KEY, next);
            onDone(next);
          }}
        >
          Continue
        </button>
      </div>
    </div>
  );
}

function Home({
  name,
  onName,
  theme,
}: {
  name: string;
  onName: (name: string) => void;
  theme: ReturnType<typeof useTheme>;
}) {
  const [view, setView] = useState<View>(() => readView());
  const [focus, setFocus] = useState(() => today());
  const [completed, setCompleted] = useState(false);
  const [taskGroup, setTaskGroup] = useState(() => localStorage.getItem(TASK_GROUP_KEY) || localStorage.getItem(GROUP_KEY) || "all");
  const [habitGroup, setHabitGroup] = useState(() => localStorage.getItem(HABIT_GROUP_KEY) || "all");
  const [projects, setProjects] = useState<Project[]>([]);
  const [openTasks, setOpenTasks] = useState<Task[]>([]);
  const [doneTasks, setDoneTasks] = useState<Task[]>([]);
  const [habits, setHabits] = useState<Habit[]>([]);
  const [archivedHabits, setArchivedHabits] = useState<Habit[]>([]);
  const [archive, setArchive] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [kept, setKept] = useState<Task[]>([]);
  const [ready, setReady] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [sheet, setSheet] = useState<Sheet | null>(null);
  const [settings, setSettings] = useState(false);
  const [pending, setPending] = useState<PendingDelete | null>(null);
  const dialog = useRef<HTMLDialogElement>(null);
  const confirm = useRef<HTMLDialogElement>(null);
  const generation = useRef(0);
  const day = today();

  const reload = useCallback(async () => {
    const id = ++generation.current;
    setError(null);
    try {
      const [nextProjects, nextOpen, nextDone, nextHabitsOpen, nextHabitsDone, nextArchived] = await Promise.all([
        api.projects(),
        api.tasks({ status: "open", when: "any" }),
        api.tasks({ status: "done", when: "any" }),
        api.habits({ status: "open" }),
        api.habits({ status: "done" }),
        api.habits({ status: "open", archived: true }),
      ]);
      if (generation.current !== id) return;
      setProjects(nextProjects);
      setOpenTasks(nextOpen);
      setDoneTasks(nextDone);
      setHabits([...nextHabitsOpen, ...nextHabitsDone]);
      setArchivedHabits(nextArchived);
      setKept((current) => current.filter((task) => nextDone.some((item) => item.id === task.id)));
    } catch (reason) {
      if (generation.current !== id) return;
      setError(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    } finally {
      if (generation.current === id) setReady(true);
    }
  }, []);

  useEffect(() => {
    void reload();
  }, [reload]);

  useEffect(() => {
    const element = dialog.current;
    if (!element) return;
    if (sheet && !element.open) element.showModal();
    if (!sheet && element.open) element.close();
  }, [sheet]);

  useEffect(() => {
    const element = confirm.current;
    if (!element) return;
    if (pending && !element.open) element.showModal();
    if (!pending && element.open) element.close();
  }, [pending]);

  const taskProjects = projects.filter((project) => project.kind !== "habit");
  const habitProjects = projects.filter((project) => project.kind === "habit");
  const group = view === "habits" ? habitGroup : taskGroup;
  const listed = view === "habits" ? habitProjects : taskProjects;

  useEffect(() => {
    const legacy = localStorage.getItem(GROUP_KEY);
    if (!legacy || projects.length === 0) return;
    const found = projects.find((project) => project.id === legacy);
    if (found?.kind === "habit") {
      setHabitGroup(legacy);
      localStorage.setItem(HABIT_GROUP_KEY, legacy);
      if (taskGroup === legacy) {
        setTaskGroup("all");
        localStorage.setItem(TASK_GROUP_KEY, "all");
      }
    }
    localStorage.removeItem(GROUP_KEY);
  }, [projects, taskGroup]);

  useEffect(() => {
    if (group !== "all" && group !== "inbox" && listed.length > 0 && !listed.some((project) => project.id === group)) {
      chooseGroup("all");
    }
  }, [group, projects, view]);

  const active = listed.find((project) => project.id === group) ?? null;

  function chooseGroup(next: string) {
    if (view === "habits") {
      setHabitGroup(next);
      localStorage.setItem(HABIT_GROUP_KEY, next);
    } else {
      setTaskGroup(next);
      localStorage.setItem(TASK_GROUP_KEY, next);
    }
  }

  function chooseView(next: View) {
    setView(next);
    setCompleted(false);
    if (next !== "habits") setArchive(false);
    localStorage.setItem(VIEW_KEY, next);
  }

  useEffect(() => {
    if (sheet?.kind !== "habit") return;
    const next = [...habits, ...archivedHabits].find((item) => item.id === sheet.habit.id);
    if (!next) {
      setSheet(null);
      return;
    }
    const same =
      next.streak === sheet.habit.streak &&
      next.best === sheet.habit.best &&
      next.total === sheet.habit.total &&
      next.archived === sheet.habit.archived &&
      next.doneToday === sheet.habit.doneToday &&
      next.title === sheet.habit.title &&
      next.remindAt === sheet.habit.remindAt &&
      next.remindEarly === sheet.habit.remindEarly &&
      next.repeat === sheet.habit.repeat;
    if (!same) setSheet({ kind: "habit", habit: next });
  }, [habits, archivedHabits, sheet]);

  useEffect(() => {
    const look = () => {
      const now = new Date();
      const current = today();
      const clock = `${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;
      const seen = readReminded();
      const fresh: string[] = [];
      const lines: string[] = [];
      const consider = (id: string, title: string, anchor: string, time: string, early: number) => {
        const fire = fireAt(anchor, time, early);
        const key = `${id}@${anchor}`;
        if (fire.day !== current || clock < fire.time || seen.has(key)) return;
        seen.add(key);
        fresh.push(key);
        lines.push(title);
      };
      for (const task of openTasks) {
        if (task.done || !task.dueOn || !task.remindAt || task.remindEarly == null) continue;
        consider(task.id, task.title, task.dueOn, task.remindAt, task.remindEarly);
      }
      const tomorrow = addDays(current, 1);
      for (const habit of habits) {
        if (!habit.remindAt || habit.remindEarly == null || habit.archived) continue;
        if (occursOn(habit.repeat, current) && !habit.doneToday) consider(habit.id, habit.title, current, habit.remindAt, habit.remindEarly);
        if (occursOn(habit.repeat, tomorrow)) consider(habit.id, habit.title, tomorrow, habit.remindAt, habit.remindEarly);
      }
      if (fresh.length === 0) return;
      writeReminded(seen, current);
      setNotice(lines.join(" · "));
      if ("Notification" in window && Notification.permission === "granted") {
        for (const line of lines) {
          try {
            new Notification("Tasko", { body: line });
          } catch {
            /* the page banner still shows */
          }
        }
      }
    };
    look();
    const timer = window.setInterval(look, 30000);
    return () => window.clearInterval(timer);
  }, [openTasks, habits]);

  function inGroup(project: Project | null, scope: "task" | "habit"): boolean {
    const selected = scope === "habit" ? habitGroup : taskGroup;
    if (selected === "all") return true;
    if (selected === "inbox") return project == null;
    return project?.id === selected;
  }

  const overdue = openTasks
    .filter((task) => task.dueOn && task.dueOn < day && inGroup(task.project, "task"))
    .sort((a, b) => compareTasks(a, b, day));
  const dueOpen = openTasks.filter((task) => task.dueOn === focus && inGroup(task.project, "task"));
  const dueDone = new Map<string, Task>();
  for (const task of [...doneTasks, ...kept]) {
    if (task.dueOn === focus && inGroup(task.project, "task")) dueDone.set(task.id, task);
  }
  const dueTasks = [...dueOpen, ...dueDone.values()].sort((a, b) => compareTasks(a, b, day));
  const anytime = focus === day ? openTasks.filter((task) => !task.dueOn && inGroup(task.project, "task")).sort((a, b) => compareTasks(a, b, day)) : [];
  const finished = doneTasks.filter((task) => inGroup(task.project, "task")).sort((a, b) => compareTasks(a, b, day));
  const habitDay = (view === "habits" && archive ? archivedHabits : habits)
    .filter((habit) => inGroup(habit.project, "habit") && (archive || occursOn(habit.repeat, focus)))
    .sort((a, b) => (a.position ?? 0) - (b.position ?? 0) || a.title.localeCompare(b.title));

  function countFor(id: "all" | "inbox" | string): number {
    const matches = (project: Project | null) => id === "all" || (id === "inbox" ? !project : project?.id === id);
    if (view === "habits") {
      const source = archive ? archivedHabits : habits;
      return source.filter((habit) => matches(habit.project) && (archive || occursOn(habit.repeat, focus)) && (archive || focus !== day || !habit.doneToday)).length;
    }
    if (completed) return doneTasks.filter((task) => matches(task.project)).length;
    return openTasks.filter((task) => matches(task.project) && (task.dueOn === focus || (focus === day && (task.dueOn == null || task.dueOn < day)))).length;
  }

  async function toggleTask(task: Task) {
    const next = { ...task, done: !task.done };
    if (next.done) setKept((current) => [...current.filter((item) => item.id !== task.id), next]);
    else setKept((current) => current.filter((item) => item.id !== task.id));
    setOpenTasks((current) => current.filter((item) => item.id !== task.id));
    setDoneTasks((current) => (next.done ? [...current.filter((item) => item.id !== task.id), next] : current.filter((item) => item.id !== task.id)));
    if (!next.done) setOpenTasks((current) => [...current.filter((item) => item.id !== task.id), next]);
    try {
      await api.toggleTask(task.id);
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Can't reach Tasko.");
      await reload();
    }
  }

  async function toggleHabit(habit: Habit) {
    const flip = (item: Habit) => item.id === habit.id
      ? { ...item, doneToday: !item.doneToday, streak: Math.max(0, item.streak + (item.doneToday ? -1 : 1)), total: Math.max(0, item.total + (item.doneToday ? -1 : 1)) }
      : item;
    if (habit.archived) setArchivedHabits((current) => current.map(flip));
    else setHabits((current) => current.map(flip));
    try {
      await api.toggleHabit(habit.id);
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Can't reach Tasko.");
      await reload();
    }
  }

  function askDelete(project: Project) {
    if (project.kind === "habit") {
      const habitCount = habits.filter((habit) => habit.project?.id === project.id).length;
      if (habitCount === 0) {
        void removeGroup(project, "move");
        return;
      }
      setPending({ project, open: 0, done: 0, habits: habitCount });
      return;
    }
    const owned = [...openTasks, ...doneTasks].filter((task) => task.project?.id === project.id);
    const open = owned.filter((task) => !task.done).length;
    const done = owned.length - open;
    if (open === 0) {
      void removeGroup(project, "move");
      return;
    }
    setPending({ project, open, done, habits: 0 });
  }

  async function removeGroup(project: Project, mode: "move" | "delete") {
    setPending(null);
    try {
      if (mode === "delete" && project.kind === "habit") {
        const owned = habits.filter((habit) => habit.project?.id === project.id);
        await Promise.all(owned.map((habit) => api.deleteHabit(habit.id)));
      } else if (mode === "delete") {
        const open = openTasks.filter((task) => task.project?.id === project.id);
        await Promise.all(open.map((task) => api.deleteTask(task.id)));
      }
      await api.deleteProject(project.id);
      if (group === project.id) chooseGroup("all");
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    }
  }

  const dueTotal = dueOpen.length + dueDone.size;
  const habitScheduled = habits.filter((habit) => inGroup(habit.project, "habit") && occursOn(habit.repeat, focus));
  const habitChecked = habitScheduled.filter((habit) => habit.doneToday).length;
  const summary = view === "habits"
    ? archive
      ? archivedHabits.length === 0
        ? "No archived habits"
        : `${archivedHabits.length} archived`
      : focus === day
        ? habitScheduled.length === 0
          ? "No habits"
          : `${habitChecked} of ${habitScheduled.length}`
        : habitScheduled.length === 0
          ? "Nothing scheduled"
          : `${habitScheduled.length} scheduled`
    : completed
      ? finished.length === 0
        ? "Nothing finished"
        : `${finished.length} finished`
      : dueTotal === 0
        ? "Nothing due"
        : `${dueDone.size} of ${dueTotal}`;
  const fraction = view === "habits"
    ? habitScheduled.length === 0 ? 0 : Math.round((habitChecked / habitScheduled.length) * 100)
    : dueTotal === 0 ? 0 : Math.round((dueDone.size / dueTotal) * 100);
  const showMeter = !archive && !completed && (view === "habits" ? focus === day && habitScheduled.length > 0 : dueTotal > 0);
  const showing = view === "habits" ? habitDay : completed ? finished : [...(focus === day ? overdue : []), ...dueTasks, ...anytime];
  const defaultProject = group === "all" || group === "inbox" ? null : group;
  const title = archive ? "Archived" : completed ? "Completed" : dayName(focus, day);

  return (
    <div className="app" data-view={view}>
      {settings ? (
        <SettingsScreen
          name={name}
          onName={onName}
          theme={theme}
          taskProjects={taskProjects}
          habitProjects={habitProjects}
          onDelete={askDelete}
          onChanged={() => void reload()}
          onCompleted={() => {
            chooseView("tasks");
            setCompleted(true);
            setSettings(false);
          }}
          onArchived={() => {
            chooseView("habits");
            setArchive(true);
            setSettings(false);
          }}
          onClose={() => setSettings(false)}
        />
      ) : (
      <>
      <header>
        <div className="identity">
          <p className="name"><span>{name}</span></p>
          <button className="settings-link" type="button" onClick={() => setSettings(true)}>Settings</button>
        </div>

        {!completed && !archive && (
          <WeekRail
            day={day}
            focus={focus}
            marks={(date) => ({
              task: openTasks.some((task) => task.dueOn === date) || doneTasks.some((task) => task.dueOn === date),
              habit: habits.some((habit) => occursOn(habit.repeat, date)),
              late: date < day && openTasks.some((task) => task.dueOn === date),
            })}
            onSelect={(date) => {
              setFocus(date);
              setCompleted(false);
            }}
          />
        )}

        <div className="dayline">
          <div className="dayline-copy">
            <p>{title}</p>
            <span className="dayline-side">
              {focus !== day && !completed && !archive && (
                <button className="quiet" type="button" onClick={() => setFocus(day)}>Today</button>
              )}
              {view === "habits" && (
                <button className="quiet" type="button" onClick={() => setArchive((value) => !value)}>
                  {archive ? "Show active" : "Archived"}
                </button>
              )}
              <strong>{summary}</strong>
            </span>
          </div>
          <button className="add" type="button" onClick={() => setSheet({ kind: "compose", prefer: view === "habits" ? "habit" : "task" })}>
            <PlusIcon />
            Add
          </button>
        </div>
        {showMeter && (
          <div className="meter" aria-hidden="true">
            <span style={{ width: `${fraction}%` }} />
          </div>
        )}
        {notice && (
          <div className="notice" role="status">
            <p>{notice}</p>
            <button type="button" onClick={() => setNotice(null)}>Dismiss</button>
          </div>
        )}

        <div className="toolbar">
          <GroupPicker group={group} groups={listed} countFor={countFor} onSelect={chooseGroup} />
          <div className="mode" role="tablist" aria-label="List">
            <button type="button" role="tab" aria-selected={view === "tasks"} onClick={() => chooseView("tasks")}>Tasks</button>
            <button type="button" role="tab" aria-selected={view === "habits"} onClick={() => chooseView("habits")}>Habits</button>
          </div>
        </div>
        {completed && (
          <p className="lens">
            <span>Completed</span>
            <button type="button" onClick={() => setCompleted(false)}>Show the week</button>
          </p>
        )}
      </header>

      <div className="stage" key={`${view}-${group}-${focus}-${completed ? "done" : archive ? "archived" : "live"}`}>
        {!ready && showing.length === 0 ? null : error && showing.length === 0 ? (
          <div className="banner">
            <p>Can't reach Tasko.</p>
            <button className="text-btn" type="button" onClick={() => void reload()}>Retry</button>
          </div>
        ) : showing.length === 0 ? (
          <div className="empty">
            <p>{emptySentence(view, group, focus, day, active, archive, completed)}</p>
            <p className="hint">{view === "habits" ? (archive ? "Archived habits stay off the week." : "A habit appears on the days it repeats.") : completed ? "Finished tasks stay here." : "Add one for this day."}</p>
          </div>
        ) : view === "habits" ? (
          <HabitBoard habits={habitDay} projects={habitProjects} grouped={group === "all"} canCheck={focus === day && !archive} onToggle={toggleHabit} onOpen={(habit) => setSheet({ kind: "habit", habit })} />
        ) : completed ? (
          <TaskBoard tasks={finished} projects={taskProjects} grouped={group === "all"} day={day} onToggle={toggleTask} onOpen={(task) => setSheet({ kind: "compose", task, prefer: "task" })} />
        ) : (
          <DayTasks
            overdue={focus === day ? overdue : []}
            due={dueTasks}
            anytime={anytime}
            projects={taskProjects}
            grouped={group === "all"}
            day={day}
            onToggle={toggleTask}
            onOpen={(task) => setSheet({ kind: "compose", task, prefer: "task" })}
          />
        )}
      </div>

      </>
      )}

      <dialog className="sheet" ref={dialog} onClose={() => setSheet(null)} onClick={(event) => { if (event.target === event.currentTarget) dialog.current?.close(); }}>
        {sheet?.kind === "habit" ? (
          <HabitDetail
            habit={sheet.habit}
            onEdit={() => setSheet({ kind: "compose", habit: sheet.habit, prefer: "habit" })}
            onChanged={() => void reload()}
          />
        ) : sheet?.kind === "compose" ? (
          <Composer
            task={sheet.task}
            habit={sheet.habit}
            projects={projects}
            prefer={sheet.prefer ?? "auto"}
            dueByDefault={view === "tasks" && !sheet.task && !sheet.habit}
            anchorDay={focus}
            defaultProjectId={defaultProject}
            onClose={() => dialog.current?.close()}
            onSaved={() => void reload()}
          />
        ) : null}
      </dialog>

      <dialog className="confirm" ref={confirm} onClose={() => setPending(null)}>
        {pending && (
          <form
            onSubmit={(event) => {
              event.preventDefault();
              void removeGroup(pending.project, "move");
            }}
          >
            <h2>Delete {pending.project.name}?</h2>
            <p>{deleteCopy(pending)}</p>
            <div className="confirm-actions">
              {pending.project.kind === "habit" && pending.habits > 0 ? (
                <>
                  <button className="primary" type="submit">Move to Inbox</button>
                  <button className="danger" type="button" onClick={() => void removeGroup(pending.project, "delete")}>Delete habits</button>
                </>
              ) : pending.open > 0 ? (
                <>
                  <button className="primary" type="submit">Move to Inbox</button>
                  <button className="danger" type="button" onClick={() => void removeGroup(pending.project, "delete")}>Delete open tasks</button>
                </>
              ) : (
                <button className="primary" type="submit">Delete group</button>
              )}
              <button className="quiet" type="button" onClick={() => confirm.current?.close()}>Cancel</button>
            </div>
          </form>
        )}
      </dialog>
    </div>
  );
}

function deleteCopy(pending: PendingDelete): string {
  const parts: string[] = [];
  if (pending.open > 0) {
    parts.push(`${pending.open} open ${pending.open === 1 ? "task is" : "tasks are"} still in this group.`);
  }
  if (pending.done > 0) parts.push("Finished tasks move to Inbox.");
  if (pending.project.kind === "habit" && pending.habits > 0) {
    parts.push(`${pending.habits} ${pending.habits === 1 ? "habit is" : "habits are"} in this group.`);
  } else if (pending.habits > 0) parts.push("Habits in this group move to Inbox.");
  if (parts.length === 0) parts.push("This group is empty.");
  return parts.join(" ");
}

function emptySentence(view: View, group: string, focus: string, day: string, active: Project | null, archive: boolean, completed: boolean): string {
  const name = group === "inbox" ? "Inbox" : active?.name ?? "This group";
  if (completed) return "Nothing finished.";
  if (view === "habits") {
    if (archive) {
      if (group === "all") return "No archived habits.";
      return `${name} has no archived habits.`;
    }
    if (focus !== day) return group === "all" ? "Nothing scheduled." : `${name} has nothing scheduled.`;
    if (group === "all") return "No habits yet.";
    return `${name} has no habits.`;
  }
  if (focus === day && group === "all") return "Nothing due today.";
  if (group === "all") return "Nothing due.";
  if (group === "inbox") return "Inbox is clear.";
  return `${name} is clear.`;
}

function WeekRail({
  day,
  focus,
  marks,
  onSelect,
}: {
  day: string;
  focus: string;
  marks: (date: string) => { task: boolean; habit: boolean; late: boolean };
  onSelect: (date: string) => void;
}) {
  const rail = useRef<HTMLDivElement>(null);
  const days = Array.from({ length: 63 }, (_, index) => addDays(day, index - 21));
  useLayoutEffect(() => {
    const selected = rail.current?.querySelector<HTMLElement>('[aria-selected="true"]');
    if (!selected) return;
    const motion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    selected.scrollIntoView({ inline: "center", block: "nearest", behavior: motion ? "auto" : "smooth" });
  }, [focus]);
  return (
    <div className="rail" ref={rail} role="listbox" aria-label="Days">
      {days.map((date) => {
        const mark = marks(date);
        const label = new Date(`${date}T00:00:00`).toLocaleDateString("en-US", { weekday: "long", month: "long", day: "numeric" });
        const note = [mark.late ? "overdue" : mark.task ? "task" : "", mark.habit ? "habit" : ""].filter(Boolean).join(", ");
        return (
          <button
            key={date}
            type="button"
            role="option"
            aria-selected={date === focus}
            aria-label={note ? `${label}, ${note}` : label}
            data-today={date === day ? "true" : undefined}
            onClick={() => onSelect(date)}
          >
            <span className="dow">{new Date(`${date}T00:00:00`).toLocaleDateString("en-US", { weekday: "narrow" })}</span>
            <span className="num">{Number(date.slice(8))}</span>
            <span className="marks">
              {mark.task && <i className={mark.late ? "pip late" : "pip task"} />}
              {mark.habit && <i className="pip habit" />}
            </span>
          </button>
        );
      })}
    </div>
  );
}

function DayTasks({
  overdue,
  due,
  anytime,
  projects,
  grouped,
  day,
  onToggle,
  onOpen,
}: {
  overdue: Task[];
  due: Task[];
  anytime: Task[];
  projects: Project[];
  grouped: boolean;
  day: string;
  onToggle: (task: Task) => void;
  onOpen: (task: Task) => void;
}) {
  return (
    <div>
      {overdue.length > 0 && (
        <section>
          <h2 className="section-label late">Overdue</h2>
          <ul className="list">
            {overdue.map((task, index) => (
              <TaskRow key={task.id} task={task} day={day} index={index} onToggle={onToggle} onOpen={onOpen} />
            ))}
          </ul>
        </section>
      )}
      {due.length > 0 && <TaskBoard tasks={due} projects={projects} grouped={grouped} day={day} onToggle={onToggle} onOpen={onOpen} />}
      {anytime.length > 0 && (
        <section>
          <h2 className="section-label">Anytime</h2>
          <ul className="list">
            {anytime.map((task, index) => (
              <TaskRow key={task.id} task={task} day={day} index={index} onToggle={onToggle} onOpen={onOpen} />
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}

function GroupPicker({
  group,
  groups,
  countFor,
  onSelect,
}: {
  group: string;
  groups: Project[];
  countFor: (id: string) => number;
  onSelect: (id: string) => void;
}) {
  const [open, setOpen] = useState(false);
  const root = useRef<HTMLDivElement>(null);
  const current = groups.find((project) => project.id === group);
  const label = group === "inbox" ? "Inbox" : current?.name ?? "All";
  useEffect(() => {
    if (!open) return;
    function close(event: PointerEvent) {
      if (!root.current?.contains(event.target as Node)) setOpen(false);
    }
    function onKey(event: KeyboardEvent) {
      if (event.key === "Escape") setOpen(false);
    }
    window.addEventListener("pointerdown", close);
    window.addEventListener("keydown", onKey);
    return () => {
      window.removeEventListener("pointerdown", close);
      window.removeEventListener("keydown", onKey);
    };
  }, [open]);
  const options: Array<{ id: string; label: string; color?: string }> = [
    { id: "all", label: "All" },
    { id: "inbox", label: "Inbox" },
    ...groups.map((project) => ({ id: project.id, label: project.name, color: project.color })),
  ];
  return (
    <div className="picker" ref={root}>
      <button type="button" className="picker-btn" aria-expanded={open} aria-haspopup="listbox" onClick={() => setOpen((value) => !value)}>
        {current && <i className="dot" style={{ background: current.color }} />}
        <span>{label}</span>
        <Caret />
      </button>
      {open && (
        <div className="picker-menu" role="listbox" aria-label="Groups">
          {options.map((option) => (
            <button
              key={option.id}
              type="button"
              role="option"
              aria-selected={group === option.id}
              onClick={() => {
                onSelect(option.id);
                setOpen(false);
              }}
            >
              {option.color && <i className="dot" style={{ background: option.color }} />}
              <span>{option.label}</span>
              <span className="n">{countFor(option.id)}</span>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}

function Caret() {
  return (
    <svg width="12" height="12" viewBox="0 0 16 16" aria-hidden="true">
      <path d="M4 6.2 8 10.2 12 6.2" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" />
    </svg>
  );
}

function TaskBoard({
  tasks,
  projects,
  grouped,
  day,
  onToggle,
  onOpen,
}: {
  tasks: Task[];
  projects: Project[];
  grouped: boolean;
  day: string;
  onToggle: (task: Task) => void;
  onOpen: (task: Task) => void;
}) {
  if (!grouped) {
    return (
      <ul className="list">
        {tasks.map((task, index) => (
          <TaskRow key={task.id} task={task} day={day} index={index} onToggle={onToggle} onOpen={onOpen} />
        ))}
      </ul>
    );
  }
  const inbox = tasks.filter((task) => !task.project);
  const sections = projects
    .map((project) => ({ project, items: tasks.filter((task) => task.project?.id === project.id) }))
    .filter((section) => section.items.length > 0);
  let index = 0;
  return (
    <div>
      {inbox.length > 0 && (
        <section>
          <h2 className="section-label task">Inbox</h2>
          <ul className="list">
            {inbox.map((task) => {
              const i = index++;
              return <TaskRow key={task.id} task={task} day={day} index={i} onToggle={onToggle} onOpen={onOpen} />;
            })}
          </ul>
        </section>
      )}
      {sections.map((section) => (
        <section key={section.project.id}>
          <h2 className="section-label" style={{ color: section.project.color }}>{section.project.name}</h2>
          <ul className="list">
            {section.items.map((task) => {
              const i = index++;
              return <TaskRow key={task.id} task={task} day={day} index={i} onToggle={onToggle} onOpen={onOpen} />;
            })}
          </ul>
        </section>
      ))}
    </div>
  );
}

function TaskRow({ task, day, index, onToggle, onOpen }: { task: Task; day: string; index: number; onToggle: (task: Task) => void; onOpen: (task: Task) => void }) {
  const burst = useJustCompleted(task.done);
  return (
    <li className={burst ? "task burst" : "task"} style={{ ["--i" as string]: index }}>
      <button type="button" className="check" aria-pressed={task.done} aria-label={task.done ? "Mark not done" : "Mark done"} onClick={() => onToggle(task)}>
        <span className="complete-ring" />
        <span className="box"><CheckIcon /></span>
      </button>
      <button type="button" className="row" onClick={() => onOpen(task)}>
        <span className={task.done ? "title done" : "title"}>{task.title}</span>
        {(task.dueOn || task.priority > 0 || task.repeat || task.category || task.remindAt) && (
          <span className="meta">
            {task.priority > 0 && <span className={`pri p${task.priority}`}>{priorityLabel(task.priority)}</span>}
            {task.dueOn && <span className={task.dueOn < day && !task.done ? "late" : task.dueOn === day ? "due" : undefined}>{dueLabel(task.dueOn, day)}</span>}
            {task.remindAt && task.remindEarly != null && <span>{remindLabel(task.remindAt, task.remindEarly)}</span>}
            {task.repeat && <span>{repeatLabel(task.repeat)}</span>}
            {task.category && (
              <span>
                <i className="dot" style={{ background: task.category.color }} />
                {task.category.name}
              </span>
            )}
          </span>
        )}
        {task.notes && <span className="blurb">{task.notes.split("\n")[0]}</span>}
      </button>
    </li>
  );
}

function HabitBoard({
  habits,
  projects,
  grouped,
  canCheck,
  onToggle,
  onOpen,
}: {
  habits: Habit[];
  projects: Project[];
  grouped: boolean;
  canCheck: boolean;
  onToggle: (habit: Habit) => void;
  onOpen: (habit: Habit) => void;
}) {
  if (!grouped) {
    return (
      <ul className="list">
        {habits.map((habit, index) => (
          <HabitRow key={habit.id} habit={habit} index={index} canCheck={canCheck} onToggle={onToggle} onOpen={onOpen} />
        ))}
      </ul>
    );
  }
  const inbox = habits.filter((habit) => !habit.project);
  const sections = projects
    .map((project) => ({ project, items: habits.filter((habit) => habit.project?.id === project.id) }))
    .filter((section) => section.items.length > 0);
  let index = 0;
  return (
    <div>
      {inbox.length > 0 && (
        <section>
          <h2 className="section-label habit">Inbox</h2>
          <ul className="list">
            {inbox.map((habit) => {
              const i = index++;
              return <HabitRow key={habit.id} habit={habit} index={i} canCheck={canCheck} onToggle={onToggle} onOpen={onOpen} />;
            })}
          </ul>
        </section>
      )}
      {sections.map((section) => (
        <section key={section.project.id}>
          <h2 className="section-label" style={{ color: section.project.color }}>{section.project.name}</h2>
          <ul className="list">
            {section.items.map((habit) => {
              const i = index++;
              return <HabitRow key={habit.id} habit={habit} index={i} canCheck={canCheck} onToggle={onToggle} onOpen={onOpen} />;
            })}
          </ul>
        </section>
      ))}
    </div>
  );
}

function HabitRow({ habit, index, canCheck, onToggle, onOpen }: { habit: Habit; index: number; canCheck: boolean; onToggle: (habit: Habit) => void; onOpen: (habit: Habit) => void }) {
  const burst = useJustCompleted(habit.doneToday, 760);
  return (
    <li className={burst ? "habit burst" : "habit"} style={{ ["--i" as string]: index }}>
      {canCheck && (
        <button type="button" className="check" aria-pressed={habit.doneToday} aria-label={habit.doneToday ? "Mark not done" : "Mark done"} onClick={() => onToggle(habit)}>
          <span className="complete-ring" />
          <span className="box"><CheckIcon /></span>
        </button>
      )}
      <button type="button" className="row" onClick={() => onOpen(habit)}>
        <span className={habit.doneToday ? "title done" : "title"}>{habit.title}</span>
        <span className="meta">
            <span className={habit.doneToday && habit.streak > 0 ? "streak gold" : "streak"}>{habit.streak === 1 ? "1 day" : `${habit.streak} days`}</span>
            <span>{habit.total} total</span>
            {habit.remindAt && habit.remindEarly != null && <span>{remindLabel(habit.remindAt, habit.remindEarly)}</span>}
            {habit.priority > 0 && <span className={`pri p${habit.priority}`}>{priorityLabel(habit.priority)}</span>}
            {habit.repeat && habit.repeat !== "daily" && <span>{repeatLabel(habit.repeat)}</span>}
            {habit.category && (
              <span>
                <i className="dot" style={{ background: habit.category.color }} />
                {habit.category.name}
              </span>
            )}
          </span>
        {habit.notes && <span className="blurb">{habit.notes.split("\n")[0]}</span>}
      </button>
    </li>
  );
}

function GroupEditor({
  kind,
  label,
  projects,
  onDelete,
  onChanged,
}: {
  kind: GroupKind;
  label: string;
  projects: Project[];
  onDelete: (project: Project) => void;
  onChanged: () => void;
}) {
  const [name, setName] = useState("");
  const [message, setMessage] = useState("");
  const [paint, setPaint] = useState<string | null>(null);

  async function add(event: FormEvent) {
    event.preventDefault();
    const next = name.trim().replace(/\s+/g, " ");
    if (!next) return;
    if (reserved(next)) {
      setMessage("Inbox and All are already there.");
      return;
    }
    try {
      await api.createProject(next, kind);
      setName("");
      setMessage("");
      onChanged();
    } catch (reason) {
      setMessage(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    }
  }

  async function move(index: number, delta: number) {
    const next = projects.slice();
    const [item] = next.splice(index, 1);
    next.splice(index + delta, 0, item);
    try {
      await api.orderProjects(kind, next.map((project) => project.id));
      setMessage("");
      onChanged();
    } catch (reason) {
      setMessage(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    }
  }

  return (
    <section>
      <h3 className="field-label">{label}</h3>
      {projects.length === 0 && <p className="note">None yet.</p>}
      {projects.map((project, index) => (
        <GroupRow
          key={project.id}
          project={project}
          first={index === 0}
          last={index === projects.length - 1}
          open={paint === project.id}
          onPaint={() => setPaint(paint === project.id ? null : project.id)}
          onMove={(delta) => void move(index, delta)}
          onDelete={() => onDelete(project)}
          onChanged={onChanged}
          onError={setMessage}
        />
      ))}
      <form className="inline-add" onSubmit={(event) => void add(event)}>
        <input
          className="field"
          aria-label={`New ${kind} group`}
          placeholder="New group"
          maxLength={60}
          value={name}
          onChange={(event) => {
            setName(event.target.value);
            setMessage("");
          }}
        />
        <button className="add-pill" type="submit">Add</button>
      </form>
      {message && <p className="sheet-error">{message}</p>}
    </section>
  );
}

function GroupRow({
  project,
  first,
  last,
  open,
  onPaint,
  onMove,
  onDelete,
  onChanged,
  onError,
}: {
  project: Project;
  first: boolean;
  last: boolean;
  open: boolean;
  onPaint: () => void;
  onMove: (delta: number) => void;
  onDelete: () => void;
  onChanged: () => void;
  onError: (message: string) => void;
}) {
  const [name, setName] = useState(project.name);
  useEffect(() => setName(project.name), [project.name]);

  async function commit() {
    const next = name.trim().replace(/\s+/g, " ");
    if (!next || next === project.name) {
      setName(project.name);
      return;
    }
    if (reserved(next)) {
      onError("Inbox and All are already there.");
      setName(project.name);
      return;
    }
    try {
      await api.updateProject(project.id, { name: next });
      onError("");
      onChanged();
    } catch (reason) {
      onError(reason instanceof Error ? reason.message : "Can't reach Tasko.");
      setName(project.name);
    }
  }

  async function chooseColor(color: string) {
    try {
      await api.updateProject(project.id, { color });
      onError("");
      onChanged();
    } catch (reason) {
      onError(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    }
  }

  return (
    <div>
      <div className="group-edit">
        <button type="button" className="swatch-btn" aria-label={`Color for ${project.name}`} aria-expanded={open} onClick={onPaint}>
          <i className="swatch" style={{ background: project.color, width: 16, height: 16 }} />
        </button>
        <input
          className="field"
          aria-label={`${project.name} name`}
          value={name}
          maxLength={60}
          onChange={(event) => setName(event.target.value)}
          onBlur={() => void commit()}
          onKeyDown={(event) => {
            if (event.key === "Enter") {
              event.preventDefault();
              event.currentTarget.blur();
            }
          }}
        />
        <div className="group-moves">
          <button type="button" aria-label={`Move ${project.name} up`} disabled={first} onClick={() => onMove(-1)}>↑</button>
          <button type="button" aria-label={`Move ${project.name} down`} disabled={last} onClick={() => onMove(1)}>↓</button>
          <button type="button" className="danger" onClick={onDelete}>Delete</button>
        </div>
      </div>
      {open && (
        <div className="swatches group-swatches">
          {palette.map((color) => (
            <button
              key={color}
              type="button"
              className="swatch-btn"
              aria-label={color}
              aria-pressed={project.color.toLowerCase() === color.toLowerCase()}
              onClick={() => void chooseColor(color)}
            >
              <i className="swatch" style={{ background: color }} />
            </button>
          ))}
        </div>
      )}
    </div>
  );
}

function SettingsScreen({
  name,
  onName,
  theme,
  taskProjects,
  habitProjects,
  onDelete,
  onChanged,
  onCompleted,
  onArchived,
  onClose,
}: {
  name: string;
  onName: (name: string) => void;
  theme: ReturnType<typeof useTheme>;
  taskProjects: Project[];
  habitProjects: Project[];
  onDelete: (project: Project) => void;
  onChanged: () => void;
  onCompleted: () => void;
  onArchived: () => void;
  onClose: () => void;
}) {
  const [draft, setDraft] = useState(name);
  function commit() {
    const next = draft.trim().replace(/\s+/g, " ").slice(0, 40);
    if (!next) {
      setDraft(name);
      return;
    }
    localStorage.setItem(NAME_KEY, next);
    onName(next);
    setDraft(next);
  }
  return (
    <div className="settings">
      <div className="settings-bar">
        <button className="icon-btn" type="button" aria-label="Back" onClick={onClose}>
          <BackIcon />
        </button>
        <h1>Settings</h1>
      </div>
      <section className="settings-card">
        <h2>You</h2>
        <label className="field-label" htmlFor="your-name">Your name</label>
        <input id="your-name" className="field" value={draft} maxLength={40} onChange={(event) => setDraft(event.target.value)} onBlur={commit} />
      </section>
      <section className="settings-card">
        <h2>Appearance</h2>
        <ThemeSwitch choice={theme.choice} onChange={theme.setChoice} />
      </section>
      <section className="settings-card">
        <GroupEditor kind="task" label="Task groups" projects={taskProjects} onDelete={onDelete} onChanged={onChanged} />
      </section>
      <section className="settings-card">
        <GroupEditor kind="habit" label="Habit groups" projects={habitProjects} onDelete={onDelete} onChanged={onChanged} />
      </section>
      <section className="settings-card">
        <h2>Library</h2>
        <button className="menu-item" type="button" onClick={onCompleted}>Completed tasks</button>
        <button className="menu-item" type="button" onClick={onArchived}>Archived habits</button>
      </section>
    </div>
  );
}

function ThemeSwitch({ choice, onChange }: { choice: ThemeChoice; onChange: (value: ThemeChoice) => void }) {
  const options: Array<[ThemeChoice, string]> = [
    ["light", "Light"],
    ["dark", "Dark"],
    ["system", "System"],
  ];
  return (
    <div className="themes" role="radiogroup" aria-label="Appearance">
      {options.map(([value, label]) => (
        <button key={value} type="button" role="radio" aria-checked={choice === value} onClick={() => onChange(value)}>
          {label}
        </button>
      ))}
    </div>
  );
}

function readReminded(): Set<string> {
  try {
    const value = JSON.parse(localStorage.getItem("tasko.reminded") || "[]");
    return new Set(Array.isArray(value) ? value.filter((item) => typeof item === "string") : []);
  } catch {
    return new Set();
  }
}

function writeReminded(seen: Set<string>, day: string) {
  const keep = [...seen].filter((key) => key.endsWith(day) || key.endsWith(addDays(day, 1)) || key.endsWith(addDays(day, -1)));
  localStorage.setItem("tasko.reminded", JSON.stringify(keep.slice(-300)));
}

function BackIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 16 16" aria-hidden="true">
      <path d="M10 3.2 5.2 8 10 12.8" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}
function PlusIcon() {
  return (
    <svg width="22" height="22" viewBox="0 0 24 24" aria-hidden="true">
      <path d="M12 5.5v13M5.5 12h13" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" />
    </svg>
  );
}
function useJustCompleted(done: boolean, ms = 480) {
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

function CheckIcon() {
  return (
    <svg width="12" height="12" viewBox="0 0 16 16" aria-hidden="true">
      <path d="M3.4 8.2 6.5 11.2 12.6 4.8" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}
