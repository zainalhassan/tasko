import { useCallback, useEffect, useRef, useState, type Dispatch, type SetStateAction } from "react";
import { api, today, watchBoardUpdates, type BoardRoster, type Habit, type Milestone, type Project, type Task } from "./api";
import { addDays, fireAt, occursOn } from "../../shared/schedule.ts";
import { isChecked } from "./shared-completion";

export type Roster = {
  projects: Project[];
  open: Task[];
  done: Task[];
  wont: Task[];
  deferred: Task[];
  habits: Habit[];
  archived: Habit[];
  milestones: Milestone[];
  ready: boolean;
  hasLoaded: boolean;
  error: string | null;
  setError: Dispatch<SetStateAction<string | null>>;
  setOpen: Dispatch<SetStateAction<Task[]>>;
  setDone: Dispatch<SetStateAction<Task[]>>;
  setWont: Dispatch<SetStateAction<Task[]>>;
  setHabits: Dispatch<SetStateAction<Habit[]>>;
  setArchived: Dispatch<SetStateAction<Habit[]>>;
  reload: () => Promise<void>;
};

export function failure(reason: unknown): string {
  return reason instanceof Error ? reason.message : "Can't reach Tasko.";
}

async function loadBoard(): Promise<BoardRoster> {
  const board = await api.board();
  if (board) return board;
  const [open, done, wont, deferred, habitsOpen, habitsDone, archived] = await Promise.all([
    api.tasks({ status: "open", when: "any" }),
    api.tasks({ status: "done", when: "any" }),
    api.tasks({ status: "wontdo", when: "any" }),
    api.tasks({ status: "deferred", when: "any" }),
    api.habits({ status: "open" }),
    api.habits({ status: "done" }),
    api.habits({ status: "open", archived: true }),
  ]);
  let milestones: Milestone[] = [];
  try { milestones = await api.milestones(); } catch { milestones = []; }
  return { open, done, wont, deferred, habits: [...habitsOpen, ...habitsDone], archived, milestones };
}

export function useRoster(token?: string): Roster {
  const [projects, setProjects] = useState<Project[]>([]);
  const [open, setOpen] = useState<Task[]>([]);
  const [done, setDone] = useState<Task[]>([]);
  const [wont, setWont] = useState<Task[]>([]);
  const [deferred, setDeferred] = useState<Task[]>([]);
  const [habits, setHabits] = useState<Habit[]>([]);
  const [archived, setArchived] = useState<Habit[]>([]);
  const [milestones, setMilestones] = useState<Milestone[]>([]);
  const [ready, setReady] = useState(false);
  const [hasLoaded, setHasLoaded] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const generation = useRef(0);

  const reload = useCallback(async () => {
    const id = ++generation.current;
    setError(null);
    try {
      const [nextProjects, board] = await Promise.all([api.projects(), loadBoard()]);
      if (generation.current !== id) return;
      setProjects(nextProjects);
      setOpen(board.open);
      setDone(board.done);
      setWont(board.wont);
      setDeferred(board.deferred);
      setHabits(board.habits);
      setArchived(board.archived);
      setMilestones(board.milestones ?? []);
      setHasLoaded(true);
    } catch (reason) {
      if (generation.current !== id) return;
      setError(failure(reason));
    } finally {
      if (generation.current === id) setReady(true);
    }
  }, []);

  useEffect(() => {
    void reload();
    return () => { generation.current += 1; };
  }, [reload]);

  useEffect(() => {
    let connection: AbortController | undefined;
    let timer: number | undefined;
    let pending = false;
    let loading = false;

    const change = () => {
      pending = true;
      if (loading || timer !== undefined) return;
      timer = window.setTimeout(async () => {
        timer = undefined;
        loading = true;
        pending = false;
        await reload();
        loading = false;
        if (pending) change();
      }, 100);
    };
    const wake = () => {
      connection?.abort();
      window.clearTimeout(timer);
      timer = undefined;
      pending = false;
      if (document.visibilityState !== "visible") return;
      if (!token) {
        void reload();
        return;
      }
      connection = new AbortController();
      void watchBoardUpdates(token, connection.signal, change);
    };
    if (token) wake();
    document.addEventListener("visibilitychange", wake);
    window.addEventListener("online", wake);
    return () => {
      connection?.abort();
      window.clearTimeout(timer);
      pending = false;
      document.removeEventListener("visibilitychange", wake);
      window.removeEventListener("online", wake);
    };
  }, [reload, token]);

  return { projects, open, done, wont, deferred, habits, archived, milestones, ready, hasLoaded, error, setError, setOpen, setDone, setWont, setHabits, setArchived, reload };
}

function readReminderKeys(key: string): Set<string> {
  try {
    const value = JSON.parse(localStorage.getItem(key) || "[]");
    return new Set(Array.isArray(value) ? value.filter((item) => typeof item === "string") : []);
  } catch {
    return new Set();
  }
}

const mutedHabitRemindersKey = "tasko.mutedHabitReminders";

export function muteHabitReminder(id: string, day: string, muted = true): boolean {
  const key = `${id}@${day}`;
  const mutedDays = readReminderKeys(mutedHabitRemindersKey);
  if (muted === mutedDays.has(key)) return false;
  if (muted) mutedDays.add(key);
  else mutedDays.delete(key);
  const yesterday = addDays(today(), -1);
  localStorage.setItem(mutedHabitRemindersKey, JSON.stringify([...mutedDays].filter((entry) => entry.slice(-10) >= yesterday)));
  return true;
}

function writeReminded(seen: Set<string>, day: string) {
  const keep = [...seen].filter((key) => key.endsWith(day) || key.endsWith(addDays(day, 1)) || key.endsWith(addDays(day, -1)));
  localStorage.setItem("tasko.reminded", JSON.stringify(keep.slice(-300)));
}

/** In-page reminder banner, unchanged from the previous App.tsx. */
export function useReminders(open: Task[], habits: Habit[], onNotice: (text: string) => void) {
  const latest = useRef(onNotice);
  latest.current = onNotice;
  useEffect(() => {
    const look = () => {
      const now = new Date();
      const current = today();
      const clock = `${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;
      const seen = readReminderKeys("tasko.reminded");
      const muted = readReminderKeys(mutedHabitRemindersKey);
      const fresh: string[] = [];
      const lines: string[] = [];
      const consider = (id: string, title: string, anchor: string, time: string, early: number) => {
        const fire = fireAt(anchor, time, early);
        const key = `${id}:${time}@${anchor}`;
        if (fire.day !== current || clock < fire.time || seen.has(key)) return;
        seen.add(key);
        fresh.push(key);
        lines.push(title);
      };
      for (const task of open) {
        if (isChecked(task)) continue;
        for (const due of task.dueOn ? [task.dueOn] : Object.keys(task.dayTimes ?? {})) {
          const time = task.dayTimes?.[due];
          if (time) consider(task.id, task.title, due, time, 0);
          else if (task.remindAt && task.remindEarly != null) consider(task.id, task.title, due, task.remindAt, task.remindEarly);
        }
      }
      for (const habit of habits) {
        if (habit.archived) continue;
        for (const date of [current, addDays(current, 1)]) {
          if (!occursOn(habit.repeat, date) || (date === current && isChecked(habit)) || muted.has(`${habit.id}@${date}`)) continue;
          const time = habit.dayTimes?.[date];
          if (time) consider(habit.id, habit.title, date, time, 0);
          else if (habit.remindAt && habit.remindEarly != null) consider(habit.id, habit.title, date, habit.remindAt, habit.remindEarly);
        }
      }
      if (fresh.length === 0) return;
      writeReminded(seen, current);
      latest.current(lines.join(" · "));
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
  }, [open, habits]);
}
