import { habitTarget, occursOn } from "../../shared/schedule.ts";
import type { Habit, Task } from "./api";
import { localDay } from "./util.ts";

export type DateProgress = { total: number; earned: number; overdue: boolean; known: boolean };

export function dateProgress(date: string, today: string, tasks: Task[], habits: Habit[]): DateProgress {
  const due = new Map(tasks.filter(t => !t.wontDo && (t.dueOn === date || (!t.dueOn && t.dayTimes?.[date]))).map(t => [t.id, t]));
  let total = due.size;
  let earned = 0;
  for (const task of due.values()) {
    if (task.doneWhen === "each" ? task.checkedByMe ?? task.done : task.done) earned++;
  }
  const overdue = date < today && earned < total;
  let known = true;
  for (const habit of habits) {
    if (habit.archived || !occursOn(habit.repeat, date)) continue;
    const past = habit.calendarCounts?.[date];
    if (date < today && past == null && habit.createdAt && date < localDay(habit.createdAt)) continue;
    total++;
    if (date < today && !habit.calendarCounts) known = false;
    const target = habitTarget(habit.repeat);
    const checked = habit.doneWhen === "each" ? habit.checkedByMe ?? habit.doneToday : habit.doneToday;
    const count = date > today ? 0 : date < today ? past ?? 0 : checked ? target :
      habit.doneWhen === "everyone" && habit.checkedByMe ? 0 : habit.countToday;
    earned += Math.min(target, Math.max(0, count)) / target;
  }
  return { total, earned, overdue, known };
}
