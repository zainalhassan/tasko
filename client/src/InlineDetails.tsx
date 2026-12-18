import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { api, today, type Habit, type Task } from "./api";
import { addDays } from "../../shared/schedule.ts";
import { weekStart } from "./util";
import { isChecked } from "./shared-completion";
import { CheckIcon } from "./icons";

export const CardRefreshContext = createContext<() => Promise<void>>(async () => {});

export function CardDisclosure({ open, id, onClose, children }: { open: boolean; id: string; onClose: () => void; children: ReactNode }) {
  function close(element: HTMLElement) { onClose(); element.closest(".swipe-front")?.querySelector<HTMLButtonElement>(".card-body")?.focus({ preventScroll: true }); }
  return <div className="card-reveal" id={id} data-open={open || undefined} inert={!open} onKeyDown={event => { if (event.key === "Escape") { event.stopPropagation(); close(event.currentTarget); } }}><div className="card-reveal-inner">{children}<button className="card-collapse" type="button" onClick={event => close(event.currentTarget)}>Close details</button></div></div>;
}

export function InlineTaskDetails({ task, onOpen }: { task: Task; onOpen: () => void }) {
  const refresh = useContext(CardRefreshContext);
  const [pending, setPending] = useState<Record<string, boolean>>({});
  const [message, setMessage] = useState("");
  async function toggle(step: Task) {
    const checked = !isChecked(step);
    setPending(value => ({ ...value, [step.id]: checked })); setMessage("");
    try { await api.toggleTask(step.id, checked); await refresh(); }
    catch (reason) { setMessage(reason instanceof Error ? reason.message : "Couldn't update the subtask. Try again."); }
    finally { setPending(value => { const next = { ...value }; delete next[step.id]; return next; }); }
  }
  const steps = task.subtasks ?? [];
  const count = steps.filter(step => pending[step.id] ?? isChecked(step)).length;
  return <div className="inline-details">
    <p className="inline-context">{task.project?.name ?? "Inbox"}{task.partners?.length ? " · Shared" : " · Only you"}</p>
    {task.notes && <p className="inline-notes">{task.notes}</p>}
    {steps.length > 0 && <><div className="inline-progress" role="progressbar" aria-label="Subtasks complete" aria-valuenow={count} aria-valuemin={0} aria-valuemax={steps.length}><i style={{ width: `${count / steps.length * 100}%` }} /></div>
      <div className="inline-subtasks">{steps.map(step => <label key={step.id}><input type="checkbox" checked={pending[step.id] ?? isChecked(step)} disabled={step.id in pending} onChange={() => void toggle(step)} /><span>{step.title}</span></label>)}</div></>}
    {message && <p className="inline-error" role="alert">{message}</p>}
    <div className="inline-actions"><span>{steps.length ? `${count} of ${steps.length} subtasks complete` : isChecked(task) ? "Checked off" : "Not checked off"}</span><button type="button" onClick={onOpen}>Open task details</button></div>
  </div>;
}
export function InlineHabitDetails({ habit, active, onOpen }: { habit: Habit; active: boolean; onOpen: () => void }) {
  const [days, setDays] = useState<string[] | null>(null);
  const [error, setError] = useState("");
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    if (!active) return;
    let cancelled = false; setError("");
    api.habitMarks(habit.id).then(result => { if (!cancelled) setDays(result.days); }).catch(reason => { if (!cancelled) setError(reason instanceof Error ? reason.message : "History is unavailable. Try again."); });
    return () => { cancelled = true; };
  }, [active, habit.id, habit.total, isChecked(habit), retry]);
  const start = weekStart(today());
  return <div className="inline-details"><p className="inline-context">{habit.project?.name ?? "Inbox"} · {habit.partners?.length ? "Shared" : "Only you"}</p>
    {habit.doneWhen === "everyone" && isChecked(habit) && !habit.doneToday && <p className="inline-notes">You've checked in. Waiting for the rest of the group.</p>}
    {habit.notes && <p className="inline-notes">{habit.notes}</p>}
    {error ? <p className="inline-error" role="status">{error} <button type="button" onClick={() => setRetry(value => value + 1)}>Retry</button></p> : days === null ? <p className="inline-context" role="status">Loading your history…</p> : <div className="inline-history" aria-label="Your check-ins this week">{Array.from({ length: 7 }, (_, i) => { const date = addDays(start, i); const checked = days.includes(date); return <span key={date} aria-label={`${date}: ${checked ? "checked in" : date > today() ? "upcoming" : "no check-in"}`}><small>{new Date(`${date}T12:00:00`).toLocaleDateString(undefined, { weekday: "narrow" })}</small><i data-done={checked || undefined} data-today={date === today() || undefined}>{checked && <CheckIcon size={11} />}</i></span>; })}</div>}
    <div className="inline-actions"><span>{habit.streak} day streak · best {habit.best}</span><button type="button" onClick={onOpen}>History & details</button></div>
  </div>;
}
