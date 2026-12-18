import { useEffect, useState } from "react";
import { api, type ProgressData, type ProgressPeriod } from "./api";
import { addDays, weekday } from "../../shared/schedule.ts";
import { BackIcon, CalendarIcon, CheckIcon, HabitsIcon, ProgressIcon, TasksIcon, SunIcon } from "./icons";
import { failure } from "./data";

export function progressSummary(data: ProgressData, period: ProgressPeriod) {
  const monday = addDays(data.today, -(weekday(data.today) + 6) % 7);
  const since = period === "week" ? monday : period === "month" ? addDays(data.today, -29) : data.days[0]?.day ?? data.today;
  const habitCounts = new Map<string, number>();
  for (const habit of data.habits) for (const day of habit.days) if (day <= data.today) habitCounts.set(day, (habitCounts.get(day) ?? 0) + 1);
  const tasks = data.days.filter((entry) => entry.day >= since && entry.day <= data.today).reduce((sum, entry) => sum + entry.count, 0);
  const habits = [...habitCounts].filter(([day]) => day >= since && day <= data.today).reduce((sum, [, count]) => sum + count, 0);
  return { since, monday, tasks, habits, habitCounts };
}

export function ProgressPage({ onClose, onHabit, onHabits, onTasks, onUpcoming }: {
  onClose: () => void; onHabit: (id: string) => void; onHabits: () => void; onTasks: () => void; onUpcoming: () => void;
}) {
  const [period, setPeriod] = useState<ProgressPeriod>("week");
  const [data, setData] = useState<ProgressData | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [retry, setRetry] = useState(0);
  const [selected, setSelected] = useState<string | null>(null);
  useEffect(() => {
    let ignore = false;
    setLoading(true); setError(""); setSelected(null);
    api.stats(period).then((result) => { if (!ignore) setData(result); }).catch((reason) => { if (!ignore) setError(failure(reason)); }).finally(() => { if (!ignore) setLoading(false); });
    return () => { ignore = true; };
  }, [period, retry]);
  const summary = data ? progressSummary(data, period) : null;
  const best = data?.habits.filter((habit) => habit.streak > 0 && !habit.archived).sort((a, b) => a.best + 1 - a.streak - (b.best + 1 - b.streak) || b.streak - a.streak)[0];
  const remaining = best ? Math.max(1, best.best + 1 - best.streak) : 0;
  const allUnavailable = period === "all" && data?.period !== "all";
  const buckets = data && summary ? period === "all" ? (() => {
    const months = new Map<string, { tasks: number; habits: number }>();
    for (const entry of data.days) {
      const key = entry.day.slice(0, 7), values = months.get(key) ?? { tasks: 0, habits: 0 };
      values.tasks += entry.count; values.habits += summary.habitCounts.get(entry.day) ?? 0; months.set(key, values);
    }
    return [...months].slice(-12).map(([key, values]) => ({ key, label: new Date(`${key}-01T12:00:00`).toLocaleDateString(undefined, { month: "short" }), ...values, future: false }));
  })() : Array.from({ length: period === "week" ? 7 : 30 }, (_, index) => {
    const key = addDays(summary.since, index);
    return { key, label: new Date(`${key}T12:00:00`).toLocaleDateString(undefined, { weekday: period === "week" ? "narrow" : undefined, day: period === "week" ? undefined : "numeric" }), tasks: data.days.find((entry) => entry.day === key)?.count ?? 0, habits: summary.habitCounts.get(key) ?? 0, future: key > data.today };
  }) : [];
  const max = Math.max(1, ...buckets.map((entry) => entry.tasks + entry.habits));
  const heatStart = data ? addDays(data.today, -((weekday(data.today) + 6) % 7) - 77) : "";
  const heatMax = Math.max(1, ...(summary?.habitCounts.values() ?? []));
  const periodLabel = period === "week" ? "this week" : period === "month" ? "in the last 30 days" : "all time";
  return <section className="progress-page" aria-label="Your progress">
    <div className="progress-content">
      <button className="back" type="button" onClick={onClose}><BackIcon /><span>Back</span></button>
      <header className="progress-heading"><div><h1>Your progress</h1><p>Small steps. A week of progress.</p></div>
        <div className="period-tabs" role="group" aria-label="Progress period">{([['week', 'This week'], ['month', '30 days'], ['all', 'All time']] as const).map(([value, label]) => <button key={value} type="button" aria-pressed={period === value} onClick={() => setPeriod(value)}>{label}</button>)}</div>
      </header>
      {loading ? <div className="progress-skeleton" role="status" aria-label="Loading progress"><span /><span /><span /></div> : error ? <div className="board-status" role="alert"><p>{error}</p><button type="button" onClick={() => setRetry(retry + 1)}>Retry</button></div> : data && summary && <>
        {!data.period && <p className="notice">Update your Tasko server to enable the latest personal progress calculations.</p>}
        {allUnavailable ? <div className="board-status" role="status"><p>All-time progress needs the updated Tasko server. Your recent history is available under This week and 30 days.</p></div> : <>
          <div className="progress-columns">
            <section className="progress-panel weekly-panel" aria-label="Activity summary">
              <div className="progress-panel-heading"><h2>{period === "week" ? "Your week" : period === "month" ? "Last 30 days" : "Your activity"}</h2><span>{summary.tasks + summary.habits} check-offs & check-ins</span></div>
              <div className="progress-totals"><div><span><TasksIcon size={16} />Tasks</span><strong>{summary.tasks}</strong><small>checked off {periodLabel}</small></div><div><span><HabitsIcon size={16} />Habits</span><strong>{summary.habits}</strong><small>check-ins {periodLabel}</small></div></div>
              <div className="activity-chart" role="group" aria-label={period === "all" ? "Activity by month, most recent twelve months" : "Daily activity"}>
                {buckets.map((entry, index) => <button key={entry.key} type="button" className="chart-column" disabled={entry.future} data-selected={selected === entry.key || undefined} title={entry.future ? `${entry.key}: not yet` : `${entry.key}: ${entry.tasks} task check-offs, ${entry.habits} habit check-ins`} aria-label={`${entry.key}: ${entry.tasks} task check-offs, ${entry.habits} habit check-ins`} onClick={() => setSelected(entry.key)}>
                  <span className="chart-stack"><i className="chart-tasks" style={{ height: `${entry.tasks / max * 100}%` }} /><i className="chart-habits" style={{ height: `${entry.habits / max * 100}%` }} />{entry.tasks + entry.habits === 0 && <i className="chart-zero" />}</span>
                  <small>{period !== "month" || index % 5 === 0 || index === buckets.length - 1 ? entry.label : ""}</small>
                </button>)}
              </div>
              <div className="chart-legend"><span><i />Tasks checked off</span><span><i />Habit check-ins</span></div>
              {period === "all" && <p className="progress-help">Chart shows up to the last 12 months. Totals include all available history.</p>}
              <p className="progress-help" aria-live="polite">{selected ? `${selected}: ${data.days.find((entry) => entry.day === selected)?.count ?? buckets.find((entry) => entry.key === selected)?.tasks ?? 0} task check-offs · ${summary.habitCounts.get(selected) ?? buckets.find((entry) => entry.key === selected)?.habits ?? 0} habit check-ins` : summary.tasks + summary.habits === 0 ? "Every check-in is a start. Your activity will appear here." : "Select a day to explore your activity."}</p>
            </section>
            <section className="progress-panel milestone-panel" aria-label="Personal best milestone">
              <div className="milestone-heading"><SunIcon size={28} /><div><h2>{best ? remaining === 1 ? "One check-in from a new best" : `${remaining} check-ins from a new best` : "Your next streak starts here"}</h2><p>{best ? `${best.title} · your current streak` : "Check in on your next scheduled habit to begin."}</p></div></div>
              {best && <><div className="milestone-track" role="progressbar" aria-label={`${best.title} progress towards your personal best`} aria-valuenow={best.streak} aria-valuemin={0} aria-valuemax={best.best + 1}>{Array.from({ length: Math.min(9, best.best + 1) }, (_, i) => { const slots = Math.min(9, best.best + 1); const done = i < Math.floor(best.streak / (best.best + 1) * slots); return <span key={i} data-done={done || undefined}>{done ? <CheckIcon size={14} /> : i === slots - 1 ? best.best + 1 : null}</span>; })}</div><div className="milestone-caption"><span><strong>{best.streak}</strong> consecutive scheduled check-ins</span><span>Personal best: {best.best}</span></div></>}
              <button className="text-btn" type="button" onClick={() => best ? onHabit(best.id) : onHabits()}>{best ? "Open habit" : "Go to Habits"}</button>
            </section>
          </div>
          <section className="progress-panel activity-panel"><div className="progress-panel-heading"><h2>Habit activity</h2><span>Last 12 weeks</span></div>
            <div className="activity-heatmap" role="group" aria-label="Personal habit check-ins by day">{Array.from({ length: 84 }, (_, i) => { const day = addDays(heatStart, i), count = summary.habitCounts.get(day) ?? 0, future = day > data.today; return <button type="button" key={day} disabled={future} title={`${day}: ${count} check-ins`} aria-label={`${day}: ${count} habit check-ins`} data-level={count === 0 ? 0 : Math.min(4, Math.ceil(count / heatMax * 4))} data-future={future || undefined} onClick={() => setSelected(day)} />; })}</div>
            <p className="progress-help">Each cell is a day of your own check-ins. Unscheduled days aren’t treated as missed goals.</p>
          </section>
          <div className="progress-outro"><div><h2>Keep the rhythm</h2><p>Return to today’s routines whenever you’re ready.</p><button className="add-pill" type="button" onClick={onHabits}>Open habits</button></div><p>Habit check-ins track your own activity. Shared group completion remains separate.</p></div>
        </>}
      </>}
    </div>
    <nav className="progress-mobile-nav" aria-label="Main"><button type="button" onClick={onTasks}><TasksIcon /><span>Tasks</span></button><button type="button" onClick={onHabits}><HabitsIcon /><span>Habits</span></button><button type="button" onClick={onUpcoming}><CalendarIcon /><span>Upcoming</span></button><button type="button" aria-current="page"><ProgressIcon /><span>Progress</span></button></nav>
  </section>;
}

export function WeekEncouragement({ revision, onOpen }: { revision: string; onOpen: () => void }) {
  const [data, setData] = useState<ProgressData | null>(null);
  useEffect(() => { let ignore = false; api.stats("week").then((next) => { if (!ignore) setData(next); }).catch(() => {}); return () => { ignore = true; }; }, [revision]);
  const summary = data ? progressSummary(data, "week") : null;
  if (!summary || summary.tasks + summary.habits === 0) return null;
  return <button className="week-encouragement" type="button" onClick={onOpen}><ProgressIcon /><span><strong>Your week is adding up</strong><small>{summary.tasks} tasks checked off · {summary.habits} habit check-ins</small></span><span>View progress</span></button>;
}
