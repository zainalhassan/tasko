import { DayAgenda } from "./DayAgenda";
import { habitTarget } from "../../shared/schedule.ts";
import { CardRefreshContext } from "./InlineDetails";
import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";
import type { AccountMode } from "./Account";
import { api, today, type AccountSession, type Habit, type Project, type Task } from "./api";
import { HabitBand, HabitList, OverdueStrip, SwipesContext, TaskBand, TaskList, WontDoRow, type TaskFace } from "./board";
import { DayCalendar, useMarks, useWeekProgress } from "./calendar";
import { AddBar, AnytimeToggle, BoardNavigation, DayPulse, GroupChip, GroupTasksToggle, PostponeDialog, RollingCount, Snackbar, TodayButton, TopBar, type Snack } from "./chrome";
import { ProgressPage, WeekEncouragement } from "./Progress";
import { WorkspaceNavigation } from "./WorkspaceNavigation";
import { Composer } from "./Composer";
import { failure, muteHabitReminder, useReminders, useRoster } from "./data";
import { useStage } from "./gestures";
import { HabitDetail } from "./HabitDetail";
import { CheckIcon, Chevron } from "./icons";
import { ActivityPage, SearchPanel, SettingsPage, TimelinePage, UpcomingPage } from "./pages";
import { ProjectsBoard } from "./Projects";
import { completionAfterCheck, isChecked } from "./shared-completion";
import { Disclosure, MotionDialog, useExitValue } from "./motion";
import {
  ANYTIME_KEY,
  byPosition,
  HABIT_GROUP_KEY,
  LEGACY_GROUP_KEY,
  matches,
  meterBandsFor,
  readSwipe,
  readView,
  shortDate,
  stackBands,
  SWIPE_END_KEY,
  SWIPE_START_KEY,
  TASK_GROUP_KEY,
  VIEW_KEY,
  type SwipeAction,
  type View,
} from "./util";
import { addDays, occursOn } from "../../shared/schedule.ts";

type Sheet =
  | { kind: "compose"; task?: Task; habit?: Habit; prefer?: "task" | "habit" | "auto"; groupId?: string | null; milestoneId?: string | null }
  | { kind: "habit"; habit: Habit };
type Page = "upcoming" | "timeline" | "activity" | "search" | "progress" | null;
type PendingDelete = { project: Project; open: number; done: number; habits: number };
const COMPLETED_EXPANDED_KEY = "tasko.completed-expanded";

function deleteCopy(pending: PendingDelete): string {
  const parts: string[] = [];
  if (pending.open > 0) parts.push(`${pending.open} open ${pending.open === 1 ? "task is" : "tasks are"} still in this ${pending.project.kind === "habit" ? "group" : "project"}.`);
  if (pending.done > 0) parts.push("Finished tasks move to Inbox.");
  if (pending.project.kind === "habit" && pending.habits > 0) {
    parts.push(`${pending.habits} ${pending.habits === 1 ? "habit is" : "habits are"} in this group.`);
  } else if (pending.habits > 0) parts.push("Habits in this group move to Inbox.");
  if (parts.length === 0) parts.push(pending.project.kind === "habit" ? "This group is empty." : "This project is empty.");
  return parts.join(" ");
}

function BoardSectionHeading({ title, count, animateCount = false }: { title: string; count: number; animateCount?: boolean }) {
  return <h2 className="board-section-heading">{title} <span><RollingCount value={count} animate={animateCount} /></span></h2>;
}

function emptyCopy(view: View, group: string, archive: boolean, completed: boolean): { line: string; hint: string } {
  const hint = view === "habits" ? "Use New habit to add a routine." : "Use New task to add something to this date.";
  if (view === "habits") {
    if (archive) return { line: group === "all" ? "No archived habits." : "None archived in this group.", hint };
    return { line: group === "all" ? "Nothing scheduled." : "Nothing scheduled in this group.", hint };
  }
  if (completed) return { line: group === "all" ? "Nothing finished yet." : "Nothing finished in this project.", hint };
  if (group === "all") return { line: "The day is clear.", hint };
  if (group === "inbox") return { line: "Inbox is clear.", hint };
  return { line: "Nothing in this project.", hint };
}

export function Home({ name, onName, session, onAuth, onSignOut }: {
  name: string; onName: (name: string) => void; session: AccountSession | null;
  onAuth: (mode: AccountMode) => void; onSignOut: () => Promise<void>;
}) {
  const roster = useRoster(session?.token);
  const { projects, open, done, wont, deferred, habits, archived, milestones, ready, hasLoaded, error, reload, setError, setOpen, setDone, setWont, setHabits, setArchived } = roster;
  const [openProjectId, setOpenProjectId] = useState<string | null>(null);
  const day = today();

  const [view, setView] = useState<View>(() => readView());
  const [focus, setFocus] = useState(day);
  const [completed, setCompleted] = useState(false);
  const [wontExpanded, setWontExpanded] = useState(() => localStorage.getItem("tasko.wont-expanded") === "1");
  const [completedExpanded, setCompletedExpanded] = useState(() => localStorage.getItem(COMPLETED_EXPANDED_KEY) === "1");
  const [archive, setArchive] = useState(false);
  const [taskGroup, setTaskGroup] = useState(() => localStorage.getItem(TASK_GROUP_KEY) || localStorage.getItem(LEGACY_GROUP_KEY) || "all");
  const [habitGroup, setHabitGroup] = useState(() => localStorage.getItem(HABIT_GROUP_KEY) || "all");
  const [showAnytime, setShowAnytime] = useState(() => localStorage.getItem(ANYTIME_KEY) !== "0");
  const [groupHabits, setGroupHabits] = useState(() => localStorage.getItem("tasko.group-habits") !== "0");
  const [groupTasks, setGroupTasks] = useState(() => localStorage.getItem("tasko.group-tasks") !== "0");
  const [swipeStart, setSwipeStart] = useState<SwipeAction>(() => readSwipe(SWIPE_START_KEY, "done"));
  const [swipeEnd, setSwipeEnd] = useState<SwipeAction>(() => readSwipe(SWIPE_END_KEY, "actions"));
  const [settings, setSettings] = useState(false);
  const [overflow, setOverflow] = useState(false);
  const [menu, setMenu] = useState(false);
  const [monthOpen, setMonthOpen] = useState(false);
  const [page, setPage] = useState<Page>(null);
  const [sheet, setSheet] = useState<Sheet | null>(null);
  const [pending, setPending] = useState<PendingDelete | null>(null);
  const [postponing, setPostponing] = useState<Task | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [snack, setSnack] = useState<Snack | null>(null);
  const boardRef = useRef<HTMLDivElement>(null);
  const headRef = useRef<HTMLDivElement>(null);
  const calRef = useRef<HTMLDivElement>(null);
  const upcomingButton = useRef<HTMLButtonElement>(null);
  const snackId = useRef(0);

  const habitsMode = view === "habits";
  const projectsMode = view === "projects";
  const group = habitsMode ? habitGroup : taskGroup;
  const taskProjects = projects.filter((project) => project.kind !== "habit");
  const habitProjects = projects.filter((project) => project.kind === "habit");
  const listed = habitsMode ? habitProjects : taskProjects;
  const inTask = (project: Project | null) => matches(project, taskGroup);
  const inHabit = (project: Project | null) => matches(project, habitGroup);

  const reminders = useMemo(() => [...open, ...deferred.filter(t => t.dayTimes)], [open, deferred]);
  useReminders(reminders, habits, setNotice);

  const say = useCallback((message: string, action?: { label: string; run: () => void }) => {
    snackId.current += 1;
    setSnack({ id: snackId.current, message, action });
  }, []);
  const dismissSnack = useCallback(() => setSnack(null), []);

  const shownSettings = useExitValue(settings ? true : null);
  const shownPage = useExitValue(page);

  /* ── group persistence (legacy key migration, same as before) ── */
  useEffect(() => {
    const legacy = localStorage.getItem(LEGACY_GROUP_KEY);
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
    localStorage.removeItem(LEGACY_GROUP_KEY);
  }, [projects, taskGroup]);

  function chooseGroup(next: string) {
    if (habitsMode) {
      setHabitGroup(next);
      localStorage.setItem(HABIT_GROUP_KEY, next);
    } else {
      setTaskGroup(next);
      localStorage.setItem(TASK_GROUP_KEY, next);
    }
  }
  useEffect(() => {
    if (group !== "all" && group !== "inbox" && hasLoaded && !listed.some((project) => project.id === group)) chooseGroup("all");
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [group, projects, view, hasLoaded]);

  function chooseView(next: View) {
    setView(next);
    setCompleted(false);
    setMenu(false);
    if (next !== "habits") setArchive(false);
    localStorage.setItem(VIEW_KEY, next);
  }
  function chooseSwipe(side: "start" | "end", action: SwipeAction) {
    if (side === "start") {
      setSwipeStart(action);
      localStorage.setItem(SWIPE_START_KEY, action);
    } else {
      setSwipeEnd(action);
      localStorage.setItem(SWIPE_END_KEY, action);
    }
  }
  function toggleAnytime() {
    const next = !showAnytime;
    setShowAnytime(next);
    localStorage.setItem(ANYTIME_KEY, next ? "1" : "0");
  }

  useEffect(() => {
    if (sheet?.kind !== "habit") return;
    const next = [...habits, ...archived].find((item) => item.id === sheet.habit.id);
    if (!next) {
      if (ready) setSheet(null);
      return;
    }
    if (next !== sheet.habit) setSheet({ kind: "habit", habit: next });
  }, [habits, archived, sheet, ready]);

  /* ── derived day ── */
  const overdue = open
    .filter((task) => task.dueOn && task.dueOn < day && inTask(task.project))
    .sort((a, b) => (a.dueOn! === b.dueOn! ? a.title.localeCompare(b.title) : a.dueOn! < b.dueOn! ? -1 : 1));
  const dueMap = new Map<string, Task>();
  for (const task of [...open, ...done]) if (task.dueOn === focus && inTask(task.project)) dueMap.set(task.id, task);
  const due = [...dueMap.values()].sort((a, b) => Number(a.done) - Number(b.done) || byPosition(a, b));
  const dueOpen = due.filter((task) => !task.done);
  const dueDone = due.filter((task) => task.done);
  const regular = !habitsMode && !projectsMode && !completed && !archive;
  const anytime = regular && showAnytime ? open.filter((task) => !task.dueOn && inTask(task.project)).sort(byPosition) : [];
  const wontRows = regular ? wont.filter((task) => task.dueOn === focus && inTask(task.project)) : [];
  const finished = done.filter((task) => inTask(task.project)).sort((a, b) => a.title.toLowerCase().localeCompare(b.title.toLowerCase()));
  const habitSource = archive ? archived : habits;
  const habitDay = habitSource.filter((habit) => inHabit(habit.project) && (archive || occursOn(habit.repeat, focus))).sort(byPosition);
  const habitScheduled = habits.filter((habit) => inHabit(habit.project) && occursOn(habit.repeat, focus));
  const habitChecked = habitScheduled.filter((habit) => isChecked(habit)).length;
  const taskShown = due.length + anytime.length;
  const taskDoneCount = [...due, ...anytime].filter(isChecked).length;
  const archivedShown = archived.filter((habit) => inHabit(habit.project)).length;

  const summary = habitsMode
    ? archive
      ? archivedShown === 0 ? "No archived habits" : `${archivedShown} archived`
      : focus === day
        ? habitScheduled.length === 0 ? "No habits" : `${habitChecked} of ${habitScheduled.length}`
        : habitDay.length === 0 ? "Nothing scheduled" : `${habitDay.length} scheduled`
    : completed
      ? finished.length === 0 ? "Nothing finished" : `${finished.length} finished`
      : taskShown === 0 ? "Nothing due" : `${taskDoneCount} of ${taskShown}`;
  const showMeter = !archive && !completed && (habitsMode ? focus === day && habitScheduled.length > 0 : taskShown > 0);
  const meterBands = habitsMode
    ? !archive && focus === day
      ? meterBandsFor(habitScheduled, projects, true, (habit): [Project | null, boolean] => [habit.project, isChecked(habit)])
      : []
    : regular
      ? meterBandsFor([...due, ...anytime], projects, false, (task): [Project | null, boolean] => [task.project, isChecked(task)])
      : [];
  const title = archive ? "Archived habits" : completed ? "Completed tasks" : focus === day ? "Today" : null;
  const marks = useMarks(open, done, habits, day);
  const weekProgress = useWeekProgress(focus, day, view === "day" ? "day" : habitsMode ? "habits" : "tasks",
    open, done, deferred, habits, hasLoaded, session?.id ?? "local");

  function countFor(id: string): number {
    const match = (project: Project | null) => id === "all" || (id === "inbox" ? project == null : project?.id === id);
    if (habitsMode) return (archive ? archived : habits).filter((habit) => match(habit.project) && (archive || occursOn(habit.repeat, focus))).length;
    if (completed) return done.filter((task) => match(task.project)).length;
    const dueCount = new Set([...open, ...done].filter((task) => match(task.project) && task.dueOn === focus).map((task) => task.id)).size;
    if (focus !== day) return dueCount;
    return dueCount + open.filter((task) => match(task.project) && (!task.dueOn || task.dueOn < day)).length;
  }

  /* ── actions ── */
  async function flipTask(task: Task, announce: boolean) {
    const checked = !isChecked(task);
    const next = { ...task, ...completionAfterCheck(task, checked) };
    setOpen((current) => current.filter((item) => item.id !== task.id));
    setDone((current) => (next.done ? [...current.filter((item) => item.id !== task.id), next] : current.filter((item) => item.id !== task.id)));
    if (!next.done) setOpen((current) => [...current.filter((item) => item.id !== task.id), next]);
    try {
      const saved = await api.toggleTask(task.id, checked);
      if (announce) say(checked ? "Checked off" : "Check removed", { label: "Undo", run: () => void flipTask(saved, false) });
    } catch (reason) {
      say(failure(reason));
    }
    await reload();
  }

  async function toggleHabit(habit: Habit, announce = true, restoreCount?: number) {
    const target = habitTarget(habit.repeat);
    const previous = habit.countToday ?? (isChecked(habit) ? target : 0);
    const count = restoreCount ?? (isChecked(habit) ? 0 : Math.min(target, previous + 1));
    const checked = count >= target;
    const flip = (item: Habit) => {
      if (item.id !== habit.id) return item;
      const { done, ...progress } = completionAfterCheck(item, checked);
      const change = Number(checked) - Number(item.checkedByMe ?? isChecked(item));
      return { ...item, ...progress, countToday: count, doneToday: done, streak: Math.max(0, item.streak + change), total: Math.max(0, item.total + change) };
    };
    if (habit.archived) setArchived((current) => current.map(flip));
    else setHabits((current) => current.map(flip));
    try {
      const saved = await api.toggleHabit(habit.id, day, undefined, count);
      if (announce) say(count === 0 ? "Check-in removed" : target > 1 ? `${count} of ${target} check-ins` : "Checked in", { label: "Undo", run: () => void toggleHabit(saved, false, previous) });
    } catch (reason) {
      say(failure(reason));
    }
    await reload();
  }

  async function setAside(task: Task, announce = true) {
    setOpen((current) => current.filter((item) => item.id !== task.id));
    setWont((current) => [...current.filter((item) => item.id !== task.id), { ...task, wontDo: true, done: false }]);
    try {
      await api.wontDoTask(task.id, true);
      if (announce) say("Set aside", { label: "Undo", run: () => void restore(task, false) });
    } catch (reason) {
      say(failure(reason));
    }
    await reload();
  }

  async function restore(task: Task, announce = true) {
    setWont((current) => current.filter((item) => item.id !== task.id));
    setOpen((current) => [...current.filter((item) => item.id !== task.id), { ...task, wontDo: false }]);
    try {
      await api.wontDoTask(task.id, false);
      if (announce) say("Restored", { label: "Undo", run: () => void setAside(task, false) });
    } catch (reason) {
      say(failure(reason));
    }
    await reload();
  }

  function muteHabit(habit: Habit, date: string) {
    try {
      const changed = muteHabitReminder(habit.id, date);
      say(`Reminder muted ${date === day ? "today" : `for ${shortDate(date)}`}`, changed ? { label: "Undo", run: () => muteHabitReminder(habit.id, date, false) } : undefined);
    } catch (reason) {
      say(failure(reason));
    }
  }

  async function postpone(task: Task, dueOn: string) {
    setPostponing(null);
    const before = task.dueOn;
    setOpen((current) => current.map((item) => (item.id === task.id ? { ...item, dueOn } : item)));
    try {
      await api.updateTask(task.id, { dueOn });
      say(`Moved to ${shortDate(dueOn)}`, { label: "Undo", run: () => void api.updateTask(task.id, { dueOn: before }).then(reload).catch((reason) => say(failure(reason))) });
    } catch (reason) {
      say(failure(reason));
    }
    await reload();
  }

  function reorderTasks(visible: string[]) {
    const hidden = [...deferred, ...wont, ...done].filter((task) => !task.done || task.doneWhen === "each");
    const everything = [...new Map([...open, ...hidden].map((task) => [task.id, task])).values()];
    const ordered = everything.slice().sort((a, b) => a.position - b.position || a.title.toLowerCase().localeCompare(b.title.toLowerCase()) || a.id.localeCompare(b.id));
    const shown = new Set(visible);
    if (visible.length !== shown.size || visible.some((id) => !ordered.some((task) => task.id === id))) return;
    const queue = [...visible];
    const merged = ordered.map((task) => (shown.has(task.id) ? queue.shift()! : task.id));
    const place = new Map(merged.map((id, index) => [id, index]));
    setOpen((current) => current.map((task) => ({ ...task, position: place.get(task.id) ?? task.position })));
    api.orderTasks(merged).then(() => reload()).catch((reason) => {
      setError(failure(reason));
      void reload();
    });
  }

  function reorderHabits(visible: string[]) {
    const ordered = habits.slice().sort((a, b) => a.position - b.position || a.title.toLowerCase().localeCompare(b.title.toLowerCase()) || a.id.localeCompare(b.id));
    const shown = new Set(visible);
    if (visible.length !== shown.size || visible.some((id) => !ordered.some((habit) => habit.id === id))) return;
    const queue = [...visible];
    const merged = ordered.map((habit) => (shown.has(habit.id) ? queue.shift()! : habit.id));
    const place = new Map(merged.map((id, index) => [id, index]));
    setHabits((current) => current.map((habit) => ({ ...habit, position: place.get(habit.id) ?? habit.position })));
    api.orderHabits(merged).then(() => reload()).catch((reason) => {
      setError(failure(reason));
      void reload();
    });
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
    const owned = [...open, ...done].filter((task) => task.project?.id === project.id);
    const openCount = owned.filter((task) => !task.done).length;
    if (openCount === 0) {
      void removeGroup(project, "move");
      return;
    }
    setPending({ project, open: openCount, done: owned.length - openCount, habits: 0 });
  }

  async function removeGroup(project: Project, mode: "move" | "delete") {
    setPending(null);
    try {
      if (mode === "delete" && project.kind === "habit") {
        await Promise.all(habits.filter((habit) => habit.project?.id === project.id).map((habit) => api.deleteHabit(habit.id)));
      } else if (mode === "delete") {
        await Promise.all(open.filter((task) => task.project?.id === project.id).map((task) => api.deleteTask(task.id)));
      }
      await api.deleteProject(project.id);
      if (taskGroup === project.id) {
        setTaskGroup("all");
        localStorage.setItem(TASK_GROUP_KEY, "all");
      }
      if (habitGroup === project.id) {
        setHabitGroup("all");
        localStorage.setItem(HABIT_GROUP_KEY, "all");
      }
      await reload();
    } catch (reason) {
      setError(failure(reason));
    }
  }

  const openTask = (task: Task) => setSheet({ kind: "compose", task, prefer: "task" });
  const openHabit = (habit: Habit) => setSheet({ kind: "habit", habit });
  const closeMenus = () => {
    setMenu(false);
    setOverflow(false);
  };
  const closeUpcoming = () => {
    setPage(null);
    requestAnimationFrame(() => upcomingButton.current?.focus());
  };

  /* ── gestures ── */
  const openMonth = useCallback(() => setMonthOpen(true), []);
  const closeMonth = useCallback(() => setMonthOpen(false), []);
  const pickDate = useCallback((date: string) => setFocus(date), []);
  const browsing = !archive && !completed && !settings && view !== "projects";
  const idle = !sheet && page === null;
  useStage(
    boardRef,
    {
      flick: (shift) => {
        closeMenus();
        setFocus((current) => addDays(current, shift));
      },
      pull: { monthOpen, onClose: closeMonth, scroller: () => boardRef.current },
    },
    browsing && idle,
  );
  useStage(
    headRef,
    {
      flick: (shift) => chooseView(shift > 0 ? "habits" : "tasks"),
      pull: { monthOpen, onOpen: openMonth, onClose: closeMonth },
    },
    browsing && idle,
  );
  useStage(calRef, { pull: { monthOpen, onOpen: openMonth, onClose: closeMonth } }, browsing && idle);

  /* ── board motion direction ── */
  const frameKey = `${view}|${focus}|${group}|${completed ? "c" : archive ? "a" : "l"}`;
  const previous = useRef({ view, focus, completed, archive });
  const direction = (() => {
    const last = previous.current;
    if (last.archive !== archive) return archive ? "next" : "prev";
    if (last.completed !== completed) return completed ? "next" : "prev";
    if (last.view !== view) return view === "habits" ? "next" : "prev";
    return focus >= last.focus ? "next" : "prev";
  })();
  useLayoutEffect(() => {
    previous.current = { view, focus, completed, archive };
  }, [view, focus, completed, archive]);

  /* ── board ── */
  const overdueToday = regular && focus === day ? overdue : [];
  const nothing = habitsMode ? habitDay.length === 0 : completed
    ? finished.length === 0
    : due.length + anytime.length + wontRows.length + overdueToday.length === 0;
  const canDrag = !archive && !completed;

  function board() {
    if (!ready || !hasLoaded) return null;
    if (view === "day") return <DayAgenda date={focus} today={day} tasks={[...open, ...done, ...deferred]} habits={habits}
      onTask={task => void flipTask(task, true)} onHabit={habit => void toggleHabit(habit)}
      openTask={openTask} openHabit={openHabit} aside={task => void setAside(task)} mute={habit => muteHabit(habit, focus)}
      reload={reload} say={say} />;
    if (projectsMode) {
      return (
        <ProjectsBoard
          projects={taskProjects}
          milestones={milestones}
          open={open}
          done={done}
          wont={wont}
          deferred={deferred}
          selectedId={openProjectId}
          onSelect={setOpenProjectId}
          onWontDo={(task) => void setAside(task)}
          onOpenTask={openTask}
          onToggle={(task) => void flipTask(task, true)}
          onAdd={(projectId, milestoneId) => setSheet({ kind: "compose", prefer: "task", groupId: projectId, milestoneId })}
          onChanged={() => void reload()}
          onSettings={() => setSettings(true)}
        />
      );
    }
    const copy = emptyCopy(view, group, archive, completed);
    const empty = nothing && (
      <div className="empty">
        <p>{copy.line}</p>
        {!archive && !completed && <p className="hint">{copy.hint}</p>}
      </div>
    );

    if (habitsMode) {
      const bands = groupHabits ? stackBands(habitDay, projects, true, (habit) => habit.project) : [];
      const canCheck = focus === day && !archive;
      const aside = archive ? undefined : (habit: Habit) => muteHabit(habit, focus);
      return (
        <>
          {empty}
          {!archive && habitDay.length > 1 && <p className="hold-hint">Hold to reorder</p>}
          {groupHabits ? (
            <div className="work-group-columns">{bands.map((band) => (
              <HabitBand date={focus} key={band.id} band={band} canCheck={canCheck} canDrag={canDrag} onToggle={(habit) => void toggleHabit(habit)} onReorder={reorderHabits} onAside={aside} onOpen={openHabit} />
            ))}</div>
          ) : (
            habitDay.length > 0 && (
              <HabitList date={focus} habits={habitDay} groupCaption={group === "all"} nested={false} canCheck={canCheck} canDrag={canDrag} onToggle={(habit) => void toggleHabit(habit)} onReorder={reorderHabits} onAside={aside} onOpen={openHabit} />
            )
          )}
        </>
      );
    }

    const toggle = (task: Task) => void flipTask(task, true);
    const aside = (task: Task) => void setAside(task);
    function taskSection(title: string | null, tasks: Task[], allowReorder = false, collapsible = false) {
      if (tasks.length === 0) return null;
      const expanded = !collapsible || completedExpanded;
      const rows = groupTasks
        ? stackBands(tasks.map((task): TaskFace => ({ task, late: false, anytime: false })), projects, false, (face) => face.task.project)
          .map((band) => (
            <TaskBand key={band.id} band={band} day={day} canDrag={allowReorder} anytimeSection={title === "Anytime"} onToggle={toggle}
              onReorder={reorderTasks} onWontDo={allowReorder ? aside : undefined} onOpen={openTask} />
          ))
        : <TaskList tasks={tasks} day={day} nested={false} canDrag={allowReorder} groupCaption={group === "all"} anytimeSection={title === "Anytime"} onToggle={toggle}
            onReorder={reorderTasks} onWontDo={allowReorder ? aside : undefined} onOpen={openTask} />;
      return (
        <section className={`board-section board-task-section${collapsible ? " board-accordion completed-accordion" : ""}`} key={`${title}|${groupTasks}`} aria-label={title ?? "Completed tasks"}>
          {collapsible ? (
            <h2 className="board-section-heading board-disclosure">
              <button type="button" aria-expanded={expanded} onClick={() => {
                setCompletedExpanded(!expanded);
                localStorage.setItem(COMPLETED_EXPANDED_KEY, expanded ? "0" : "1");
              }}>
                <span className="accordion-icon"><CheckIcon size={16} /></span>
                <span className="accordion-title">{title}</span>
                <span className="accordion-count"><RollingCount value={tasks.length} animate /></span>
                <span className="accordion-chevron"><Chevron open={expanded} /></span>
              </button>
            </h2>
          ) : title && <BoardSectionHeading key={String(showAnytime)} title={title} count={tasks.length} animateCount={allowReorder} />}
          {collapsible ? <Disclosure open={expanded}><div className="accordion-body">{rows}</div></Disclosure> : <div className="work-group-columns">{rows}</div>}
        </section>
      );
    }
    return (
      <>
        {empty}
        {completed ? taskSection(null, finished) : (
          <>
            {overdueToday.length > 0 && (
              <OverdueStrip tasks={overdueToday} day={day} onDone={toggle} onWont={aside} onOpen={openTask} />
            )}
            {taskSection(focus === day ? "Due today" : "Due this day", groupTasks ? due : dueOpen, true)}
            {taskSection("Anytime", anytime, true)}
            {!groupTasks && taskSection("Completed", dueDone, false, true)}
            {wontRows.length > 0 && (
              <section className="board-section board-accordion wont-accordion" aria-label="Won’t do">
                <h2 className="board-section-heading board-disclosure">
                  <button type="button" aria-expanded={wontExpanded} onClick={() => {
                    setWontExpanded(!wontExpanded);
                    localStorage.setItem("tasko.wont-expanded", wontExpanded ? "0" : "1");
                  }}>
                    <span className="accordion-icon" aria-hidden="true"><span className="accordion-x">×</span></span>
                    <span className="accordion-title">Won’t do</span>
                    <span className="accordion-count"><RollingCount value={wontRows.length} animate /></span>
                    <span className="accordion-chevron"><Chevron open={wontExpanded} /></span>
                  </button>
                </h2>
                <Disclosure open={wontExpanded}><div className="accordion-body">
                  <ul className="rows wontrows">
                    {wontRows.map((task) => <WontDoRow key={task.id} task={task} onRestore={() => void restore(task)} />)}
                  </ul>
                </div></Disclosure>
              </section>
            )}
          </>
        )}
      </>
    );
  }

  const composeGroup = sheet?.kind === "compose" && sheet.groupId !== undefined ? sheet.groupId : projectsMode ? openProjectId : group === "all" || group === "inbox" ? null : group;

  return (
    <SwipesContext.Provider value={{ start: swipeStart, end: swipeEnd, postpone: setPostponing }}><CardRefreshContext.Provider value={reload}>
      <div className="app" data-view={view}>
        <WorkspaceNavigation active={settings ? "settings" : page ?? view}
          onTasks={() => { setSettings(false); setPage(null); chooseView("tasks"); }}
          onDay={() => { setSettings(false); setPage(null); chooseView("day"); }}
          onProjects={() => { setSettings(false); setPage(null); chooseView("projects"); }}
          onHabits={() => { setSettings(false); setPage(null); chooseView("habits"); }}
          onUpcoming={() => { setSettings(false); setPage("upcoming"); }}
          onProgress={() => { setSettings(false); setPage("progress"); }}
          onSearch={() => { setSettings(false); setPage("search"); }}
          onAdd={() => { setSettings(false); setPage(null); setSheet({ kind: "compose", prefer: habitsMode ? "habit" : "task", groupId: projectsMode ? openProjectId : undefined }); }} />
        <div className="home" inert={settings || page !== null}>
          <TopBar
            focus={focus}
            archive={archive}
            completed={completed}
            projects={projectsMode}
            overflow={overflow}
            onOverflow={() => {
              setMenu(false);
              setOverflow((value) => !value);
            }}
            onCloseOverflow={() => setOverflow(false)}
            onUpcoming={() => { closeMenus(); setPage("upcoming"); }}
            onTimeline={() => setPage("timeline")}
            onActivity={() => setPage("activity")}
            onArchive={() => {
              if (archive) setArchive(false);
              else {
                chooseView("habits");
                setArchive(true);
              }
            }}
            onSearch={() => { closeMenus(); setPage("search"); }}
            onSettings={() => setSettings(true)}
            onProgress={() => { closeMenus(); setPage("progress"); }}
          />


          {!projectsMode && browsing && (
            <div className="calendar-heading">
              <TodayButton visible={focus !== day || monthOpen} onToday={() => {
                closeMenus();
                closeMonth();
                setFocus(day);
              }} />
            </div>
          )}
          {!projectsMode && browsing && <div className="expanded-calendar" ref={calRef}><DayCalendar focus={focus} day={day} marks={marks} progress={weekProgress} monthOpen={monthOpen} onMonthOpen={openMonth} onMonthClose={closeMonth} onFocus={pickDate} /></div>}
          {!projectsMode && view !== "day" && <div className="workspace-heading"><DayPulse title={title} summary={summary} showMeter={showMeter} bands={meterBands} countKey={regular ? `${frameKey}|${showAnytime}` : undefined} /></div>}


          <div className="activity-workspace" data-calendar={browsing || undefined}>
          <div className="activity-content">
          {!projectsMode && view !== "day" && <div className="head" ref={headRef}>

            <div className="chiprow">
              <GroupChip
                group={group}
                groups={listed}
                allLabel={habitsMode ? "All groups" : "All projects"}
                open={menu}
                countFor={countFor}
                onToggle={() => {
                  setOverflow(false);
                  setMenu((value) => !value);
                }}
                onClose={() => setMenu(false)}
                onSelect={(id) => {
                  chooseGroup(id);
                  setMenu(false);
                }}
              />
              {regular && <AnytimeToggle on={showAnytime} onToggle={toggleAnytime} />}
              {habitsMode && (
                <GroupTasksToggle habits on={groupHabits} onToggle={() => {
                  localStorage.setItem("tasko.group-habits", groupHabits ? "0" : "1");
                  setGroupHabits(!groupHabits);
                }} />
              )}
              {regular && (
                <>
                  <GroupTasksToggle on={groupTasks} onToggle={() => {
                    localStorage.setItem("tasko.group-tasks", groupTasks ? "0" : "1");
                    setGroupTasks(!groupTasks);
                  }} />
                </>
              )}


            </div>
          </div>}

          {(completed || archive) && (
            <p className="lens">
              <button type="button" onClick={() => { setCompleted(false); setArchive(false); }}>{habitsMode ? "Back to habits" : "Back to tasks"}</button>
            </p>
          )}
          {(!ready || error) && (
            <div className="board-status" role="status">
              <p>{!ready ? "Loading your list…" : hasLoaded ? "Couldn’t refresh. Showing the last loaded list." : "Can’t reach Tasko."}</p>
              {error && <button type="button" onClick={() => void reload()}>Retry</button>}
            </div>
          )}
          {notice && (
            <div className="notice" role="status">
              <p>{notice}</p>
              <button type="button" onClick={() => setNotice(null)}>Dismiss</button>
            </div>
          )}

          <div className="board" ref={boardRef} data-dir={direction} onScroll={() => setMenu(false)}>
            <div className="board-inner" key={frameKey}>
              {board()}
              {view !== "day" && <WeekEncouragement revision={`${habitChecked}|${taskDoneCount}|${done.length}|${habits.map((habit) => habit.total).join(",")}`} onOpen={() => setPage("progress")} />}
              <div className="board-pad" />
            </div>
          </div>

          </div></div>
          <footer className="footer-dock">
              <BoardNavigation
                view={view}
                upcomingButton={upcomingButton}
                onProgress={() => { closeMenus(); setPage("progress"); }}
                onView={(next) => {
                  closeMenus();
                  setArchive(false);
                  setCompleted(false);
                  chooseView(next);
                }}
                onUpcoming={() => {
                  closeMenus();
                  setPage("upcoming");
                }}
              />
          {!archive && (
            <AddBar
              view={view}
              projects={projects}
              onAdd={() => {
                closeMenus();
                setSheet({ kind: "compose", prefer: habitsMode ? "habit" : "task", groupId: projectsMode ? openProjectId : undefined });
              }}
              onPlace={(groupId) => {
                closeMenus();
                setSheet({ kind: "compose", prefer: habitsMode ? "habit" : "task", groupId });
              }}
            />
          )}
          </footer>

        </div>
        {shownSettings && (
          <div className="page-layer" data-closing={!settings ? "" : undefined} inert={!settings}>
            <SettingsPage
              name={name}
              onName={onName}
              session={session}
              onAuth={onAuth}
              onSignOut={onSignOut}
              taskProjects={taskProjects}
              habitProjects={habitProjects}
              swipeStart={swipeStart}
              swipeEnd={swipeEnd}
              onSwipe={chooseSwipe}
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
          </div>
        )}
        {shownPage && (
          <div className="page-layer" data-closing={!page ? "" : undefined} inert={!page}>
            {shownPage === "progress" && <ProgressPage onClose={() => setPage(null)}
              onTasks={() => { setPage(null); chooseView("tasks"); }} onHabits={() => { setPage(null); chooseView("habits"); }} onUpcoming={() => setPage("upcoming")}
              onHabit={(id) => { const habit = habits.find((entry) => entry.id === id); if (habit) { setPage(null); openHabit(habit); } }} />}
            {shownPage === "upcoming" && (
              <UpcomingPage
                tasks={open}
                deferred={deferred}
                day={day}
                onClose={closeUpcoming}
                onOpen={(task) => {
                  setPage(null);
                  openTask(task);
                }}
                onToggle={(task) => void flipTask(task, true)}
                onWontDo={(task) => void setAside(task)}
              />
            )}
            {shownPage === "timeline" && (
              <TimelinePage
                tasks={[...open, ...deferred]}
                day={day}
                onClose={() => setPage(null)}
                onOpen={(task) => {
                  setPage(null);
                  openTask(task);
                }}
              />
            )}
            {shownPage === "activity" && (
              <ActivityPage
                onClose={() => setPage(null)}
                onTask={(id) => {
                  const task = [...open, ...done, ...wont, ...deferred].find((item) => item.id === id);
                  if (!task) return;
                  setPage(null);
                  openTask(task);
                }}
                onHabit={(id) => {
                  const habit = [...habits, ...archived].find((item) => item.id === id);
                  if (!habit) return;
                  setPage(null);
                  openHabit(habit);
                }}
              />
            )}
            {shownPage === "search" && (
              <SearchPanel
                day={day}
                onClose={() => setPage(null)}
                onTask={(task) => {
                  setPage(null);
                  if (task.dueOn) {
                    setCompleted(false);
                    setArchive(false);
                    setFocus(task.dueOn);
                  }
                  openTask(task);
                }}
                onHabit={(habit) => {
                  setPage(null);
                  openHabit(habit);
                }}
              />
            )}
          </div>
        )}

        <Snackbar snack={snack} onDismiss={dismissSnack} />

        <MotionDialog value={sheet} className="sheet" label="Task or habit details" onClose={() => setSheet(null)}>
          {(shown) => shown.kind === "habit" ? (
            <HabitDetail habit={shown.habit} onEdit={() => setSheet({ kind: "compose", habit: shown.habit, prefer: "habit" })} onChanged={reload} onClose={() => setSheet(null)} />
          ) : (
            <Composer
              task={shown.task && ([...open, ...done, ...wont, ...deferred].find((task) => task.id === shown.task?.id) ?? shown.task)}
              habit={shown.habit}
              projects={projects}
              prefer={shown.prefer ?? "auto"}
              dueByDefault={view === "tasks" && !shown.task && !shown.habit}
              anchorDay={focus}
              defaultProjectId={composeGroup}
              defaultMilestoneId={sheet?.kind === "compose" ? sheet.milestoneId ?? null : null}
              milestones={milestones}
              onClose={() => setSheet(null)}
              onSaved={reload}
            />
          )}
        </MotionDialog>

        <PostponeDialog task={postponing} day={day} onPick={(task, dueOn) => void postpone(task, dueOn)} onClose={() => setPostponing(null)} />

        <MotionDialog value={pending} className="confirm" label={pending?.project.kind === "habit" ? "Delete group" : "Delete project"} onClose={() => setPending(null)}>
          {(shown) => (
            <form
              onSubmit={(event) => {
                event.preventDefault();
                void removeGroup(shown.project, "move");
              }}
            >
              <h2>Delete {shown.project.name}?</h2>
              <p>{deleteCopy(shown)}</p>
              <div className="confirm-actions">
                {shown.project.kind === "habit" && shown.habits > 0 ? (
                  <>
                    <button className="primary" type="submit">Move to Inbox</button>
                    <button className="danger" type="button" onClick={() => void removeGroup(shown.project, "delete")}>Delete habits</button>
                  </>
                ) : shown.open > 0 ? (
                  <>
                    <button className="primary" type="submit">Move to Inbox</button>
                    <button className="danger" type="button" onClick={() => void removeGroup(shown.project, "delete")}>Delete open tasks</button>
                  </>
                ) : (
                  <button className="primary" type="submit">Delete {shown.project.kind === "habit" ? "group" : "project"}</button>
                )}
                <button className="quiet" type="button" onClick={() => setPending(null)}>Cancel</button>
              </div>
            </form>
          )}
        </MotionDialog>
      </div>
    </CardRefreshContext.Provider></SwipesContext.Provider>
  );
}
