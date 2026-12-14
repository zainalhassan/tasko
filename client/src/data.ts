import { useCallback, useEffect, useRef, useState, type Dispatch, type SetStateAction } from "react";
import { api, today, type Habit, type Project, type Task } from "./api";
import { addDays, fireAt, occursOn } from "../../shared/schedule.ts";

export type Roster = {
  projects: Project[];
  open: Task[];
  done: Task[];
  wont: Task[];
  deferred: Task[];
  habits: Habit[];
  archived: Habit[];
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

/** Everything the home screen draws, loaded with the same calls the previous App.tsx used. */
export function useRoster(): Roster {
  const [projects, setProjects] = useState<Project[]>([]);
  const [open, setOpen] = useState<Task[]>([]);
  const [done, setDone] = useState<Task[]>([]);
  const [wont, setWont] = useState<Task[]>([]);
  const [deferred, setDeferred] = useState<Task[]>([]);
  const [habits, setHabits] = useState<Habit[]>([]);
  const [archived, setArchived] = useState<Habit[]>([]);
  const [ready, setReady] = useState(false);
  const [hasLoaded, setHasLoaded] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const generation = useRef(0);

  const reload = useCallback(async () => {
    const id = ++generation.current;
    setError(null);
    try {
      const [nextProjects, nextOpen, nextDone, nextWont, nextDeferred, habitsOpen, habitsDone, nextArchived] = await Promise.all([
        api.projects(),
        api.tasks({ status: "open", when: "any" }),
        api.tasks({ status: "done", when: "any" }),
        api.tasks({ status: "wontdo", when: "any" }),
        api.tasks({ status: "deferred", when: "any" }),
        api.habits({ status: "open" }),
        api.habits({ status: "done" }),
        api.habits({ status: "open", archived: true }),
      ]);
      if (generation.current !== id) return;
      setProjects(nextProjects);
      setOpen(nextOpen);
      setDone(nextDone);
      setWont(nextWont);
      setDeferred(nextDeferred);
      setHabits([...habitsOpen, ...habitsDone]);
      setArchived(nextArchived);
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
  }, [reload]);

  useEffect(() => {
    const wake = () => {
      if (document.visibilityState === "visible") void reload();
    };
    document.addEventListener("visibilitychange", wake);
    return () => document.removeEventListener("visibilitychange", wake);
  }, [reload]);

  return { projects, open, done, wont, deferred, habits, archived, ready, hasLoaded, error, setError, setOpen, setDone, setWont, setHabits, setArchived, reload };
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

/** In-page reminder banner, unchanged from the previous App.tsx. */
export function useReminders(open: Task[], habits: Habit[], onNotice: (text: string) => void) {
  const latest = useRef(onNotice);
  latest.current = onNotice;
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
      for (const task of open) {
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
