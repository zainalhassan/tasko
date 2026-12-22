import { useEffect, useState } from "react";
import { api, readSession, today, type Habit } from "./api";
import { addDays, habitTarget, iso, occursOn, remindLabel, weekday } from "../../shared/schedule.ts";
import { HabitIcon } from "./icons";
import { SharedPanel } from "./shared-completion";

const HEADS = ["M", "T", "W", "T", "F", "S", "S"];

export function HabitDetail({
  habit,
  onEdit,
  onChanged,
  onClose,
}: {
  habit: Habit;
  onEdit: () => void;
  onChanged: () => Promise<void>;
  onClose: () => void;
}) {
  const day = today();
  const [month, setMonth] = useState(day.slice(0, 7));
  const [counts, setCounts] = useState<Record<string, number>>({});
  const target = habitTarget(habit.repeat);
  const [marks, setMarks] = useState<string[]>([]);
  const [message, setMessage] = useState("");
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [username, setUsername] = useState("");
  const [sharing, setSharing] = useState(false);
  const [sharingError, setSharingError] = useState("");
  const canShare = habit.mine !== false && readSession() !== null;
  const marked = new Set(marks);

  useEffect(() => {
    setConfirmDelete(false);
  }, [habit.id]);

  useEffect(() => {
    let cancel = false;
    api.habitMarks(habit.id).then((result) => {
      if (!cancel) { setMarks(result.days); setCounts(result.counts); }
    }).catch((reason) => {
      if (!cancel) setMessage(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    });
    return () => {
      cancel = true;
    };
  }, [habit.id, habit.total, habit.doneToday, habit.countToday, habit.repeat]);

  async function toggle(date: string) {
    if (date > day) return;
    const count = (counts[date] ?? 0) >= target ? 0 : (counts[date] ?? 0) + 1;
    const next = count >= target ? [...marks.filter((item) => item !== date), date].sort() : marks.filter((item) => item !== date);
    setMarks(next);
    setCounts({ ...counts, [date]: count });
    try {
      await api.toggleHabit(habit.id, date, undefined, count);
      onChanged();
    } catch (reason) {
      setMarks(marks);
      setCounts(counts);
      setMessage(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    }
  }

  async function archive() {
    setConfirmDelete(false);
    try {
      await api.archiveHabit(habit.id, !habit.archived);
      onChanged();
    } catch (reason) {
      setMessage(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    }
  }

  async function remove() {
    if (!confirmDelete) {
      setConfirmDelete(true);
      return;
    }
    try {
      await api.deleteHabit(habit.id);
      onChanged();
    } catch (reason) {
      setMessage(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    }
  }

  async function changeSharing(userId?: string) {
    if (sharing || (!userId && !username.trim())) return;
    setSharing(true);
    setSharingError("");
    try {
      if (userId) await api.unshareHabit(habit.id, userId);
      else {
        await api.shareHabit(habit.id, username.trim());
        setUsername("");
      }
      await onChanged();
    } catch (reason) {
      setSharingError(reason instanceof Error ? reason.message : "Couldn't update habit sharing.");
    } finally {
      setSharing(false);
    }
  }

  const cells = monthCells(month);
  const created = localDay(habit.createdAt);
  const label = new Date(`${month}-01T00:00:00`).toLocaleDateString("en-US", { month: "long", year: "numeric" });
  const reminder = remindLabel(habit.remindAt, habit.remindEarly);
  const leaderboard = [
    { id: "", name: "You", streak: habit.streak },
    ...(habit.partners ?? []),
  ].sort((a, b) => b.streak - a.streak || (a.id === "" ? -1 : b.id === "" ? 1 : a.name.localeCompare(b.name)));

  return (
    <div className="panel habit-detail">
      <div className="handle" />
      <div className="editor-heading">
        <h2 className="habit-title">{habit.icon && <HabitIcon id={habit.icon} />}{habit.title}</h2>
        <button className="page-close" type="button" onClick={onClose}>Close</button>
      </div>
      <SharedPanel item={habit} onRemove={canShare ? (id) => void changeSharing(id) : undefined} pendingRemoval={sharing} />
      {canShare && (
        <form className="habit-share" onSubmit={(event) => { event.preventDefault(); void changeSharing(); }}>
          <input className="field" placeholder="Username" aria-label="Username to share this habit with" value={username}
            onChange={(event) => setUsername(event.target.value)} />
          <button className="text-btn" type="submit" disabled={sharing || !username.trim()}>Share habit</button>
        </form>
      )}
      {sharingError && <p className="sheet-error" role="alert">{sharingError}</p>}
      <div className="record">
        <p><strong>{habit.streak}</strong><span>Your streak</span></p>
        <p><strong>{habit.total}</strong><span>Total</span></p>
        <p><strong>{habit.best}</strong><span>Best</span></p>
      </div>
      {!!habit.partners?.length && (
        <section className="streak-leaderboard" aria-labelledby="streak-leaderboard-title">
          <h3 id="streak-leaderboard-title">Streak leaderboard</h3>
          <ol>
            {leaderboard.map((person) => {
              const rank = leaderboard.findIndex((entry) => entry.streak === person.streak) + 1;
              return (
                <li key={person.id} value={rank} aria-current={person.id === "" ? "true" : undefined}>
                  <span className="streak-rank" aria-label={`Rank ${rank}`}>{rank}</span>
                  <span>{person.name}</span>
                  <strong>{person.streak} {person.streak === 1 ? "day" : "days"}</strong>
                </li>
              );
            })}
          </ol>
        </section>
      )}
      {reminder && <p className="note">{reminder}</p>}
      <div className="month-bar">
        <button type="button" aria-label="Previous month" onClick={() => setMonth(shiftMonth(month, -1))}>‹</button>
        <strong>{label}</strong>
        <button type="button" aria-label="Next month" onClick={() => setMonth(shiftMonth(month, 1))}>›</button>
      </div>
      <div className="month-grid" role="grid" aria-label={label}>
        {HEADS.map((head, index) => <span key={`${head}-${index}`} className="cal-head">{head}</span>)}
        {cells.map((date) => {
          const inside = date.slice(0, 7) === month;
          const done = marked.has(date);
          const missed = inside && date >= created && date < day && occursOn(habit.repeat, date) && !done;
          const future = date > day;
          return (
            <button
              key={date}
              type="button"
              disabled={!inside || future}
              className={[inside ? "" : "outside", done ? "marked" : counts[date] ? "partial" : "", missed ? "missed" : "", date === day ? "today" : ""].filter(Boolean).join(" ")}
              aria-pressed={done}
              aria-label={target > 1 ? `${date}: ${counts[date] ?? 0} of ${target} check-ins` : date}
              onClick={() => void toggle(date)}
            >
              {Number(date.slice(8))}
            </button>
          );
        })}
      </div>
      {message && <p className="sheet-error">{message}</p>}
      {habit.mine !== false && <div className="detail-actions">
        <button className="add-pill" type="button" onClick={onEdit}>Edit</button>
        <button className="text-btn" type="button" onClick={() => void archive()}>{habit.archived ? "Restore" : "Archive"}</button>
        <button className="text-btn" type="button" onClick={() => void remove()}>{confirmDelete ? "Delete this habit" : "Delete"}</button>
      </div>}
      {confirmDelete && <p className="note">This removes the habit and its history.</p>}
    </div>
  );
}

function localDay(ms: number): string {
  const date = new Date(ms);
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${date.getFullYear()}-${month}-${day}`;
}

function monthCells(month: string): string[] {
  const [year, part] = month.split("-").map(Number);
  const first = iso(year, part, 1);
  const lead = (weekday(first) + 6) % 7;
  const start = addDays(first, -lead);
  return Array.from({ length: 42 }, (_, index) => addDays(start, index));
}

function shiftMonth(month: string, delta: number): string {
  const [year, part] = month.split("-").map(Number);
  const date = new Date(Date.UTC(year, part - 1 + delta, 1));
  return date.toISOString().slice(0, 7);
}
