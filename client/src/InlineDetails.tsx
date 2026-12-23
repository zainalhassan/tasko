import { createContext, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import { api, today, type Habit, type Task } from "./api";
import { addDays, occursOn } from "../../shared/schedule.ts";
import { weekStart } from "./util";
import { isChecked } from "./shared-completion";
import { CheckIcon, MoreIcon } from "./icons";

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
  const [draft, setDraft] = useState("");
  const [selected, setSelected] = useState<string | null>(null);
  const [editing, setEditing] = useState<string | null>(null);
  const [name, setName] = useState("");
  const [busy, setBusy] = useState(false);
  const addId = useRef<string | null>(null);
  async function change(action: () => Promise<unknown>, after?: () => void) {
    if (busy) return;
    setBusy(true);
    setMessage("");
    try {
      await action();
      after?.();
      setSelected(null);
      await refresh();
    } catch (error) {
      setMessage(error instanceof Error ? error.message : "Couldn't update subtasks. Try again.");
    } finally {
      setBusy(false);
    }
  }
  function add() {
    const title = draft.trim();
    if (!title) return;
    addId.current ??= crypto.randomUUID?.();
    void change(() => api.createTask({ id: addId.current ?? undefined, title, parentId: task.id, projectId: task.project?.id ?? null,
      dueOn: task.dueOn, priority: 0, notes: null, repeat: null }), () => { setDraft(""); addId.current = null; });
  }
  function move(index: number, offset: number) {
    const ids = steps.map(step => step.id);
    const to = index + offset;
    [ids[index], ids[to]] = [ids[to], ids[index]];
    void change(() => api.orderSubtasks(task.id, ids));
  }
  return <div className="inline-details" data-noflick="" onPointerDown={event => event.stopPropagation()}>
    <p className="inline-context">{task.partners?.length ? "Shared" : "Only you"}</p>
    {task.notes && <p className="inline-notes">{task.notes}</p>}
    {steps.length > 0 && <><div className="inline-progress" role="progressbar" aria-label="Subtasks complete" aria-valuenow={count} aria-valuemin={0} aria-valuemax={steps.length}><i style={{ width: `${count / steps.length * 100}%` }} /></div>
      <ul className="inline-subtasks">{steps.map((step, index) => <li key={step.id}>
        <div className="step-summary"><label><input type="checkbox" checked={pending[step.id] ?? isChecked(step)} disabled={busy || step.id in pending} onChange={() => void toggle(step)} />
          <span className="step-disc" aria-hidden="true"><CheckIcon size={12} /></span><span>{step.title}</span></label>
          <button type="button" className="step-more" aria-label={`Options for ${step.title}`} aria-expanded={selected === step.id} onClick={() => { setEditing(null); setSelected(selected === step.id ? null : step.id); }}><MoreIcon size={16} /></button>
        </div>
        {selected === step.id && (editing === step.id
          ? <form className="step-entry" onSubmit={event => { event.preventDefault(); if (name.trim()) void change(() => api.updateTask(step.id, { title: name.trim() }), () => setEditing(null)); }}>
              <input autoFocus aria-label="Subtask name" maxLength={200} value={name} onChange={event => setName(event.target.value)} /><button disabled={busy || !name.trim()}>Save</button></form>
          : <div className="step-tools"><button type="button" disabled={busy} onClick={() => { setName(step.title); setEditing(step.id); }}>Rename</button>
              <button type="button" disabled={busy || index === 0} onClick={() => move(index, -1)}>Move up</button>
              <button type="button" disabled={busy || index === steps.length - 1} onClick={() => move(index, 1)}>Move down</button>
              <button type="button" disabled={busy} onClick={() => void change(() => api.deleteTask(step.id))}>Remove</button></div>)}
      </li>)}</ul></>}
    <form className="step-entry" onSubmit={event => { event.preventDefault(); add(); }}>
      <input aria-label="Add a subtask" placeholder="Add a subtask" value={draft} maxLength={200} disabled={busy} onChange={event => { addId.current = null; setDraft(event.target.value); }} />
      <button disabled={busy || !draft.trim()}>Add</button>
    </form>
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
  return <div className="inline-details"><p className="inline-context">{habit.partners?.length ? "Shared" : "Only you"}</p>
    {habit.doneWhen === "everyone" && isChecked(habit) && !habit.doneToday && <p className="inline-notes">You've checked in. Waiting for the rest of the group.</p>}
    {habit.notes && <p className="inline-notes">{habit.notes}</p>}
    {error ? <p className="inline-error" role="status">{error} <button type="button" onClick={() => setRetry(value => value + 1)}>Retry</button></p> : days === null ? <p className="inline-context" role="status">Loading your history…</p> : <div className="inline-history" aria-label="Your check-ins this week">{Array.from({ length: 7 }, (_, i) => { const date = addDays(start, i); const checked = days.includes(date); const scheduled = occursOn(habit.repeat, date); const status = checked ? "checked in" : !scheduled ? "unscheduled" : date > today() ? "upcoming" : date < today() ? "missed" : "due today"; return <span key={date} aria-label={`${date}: ${status}`}><small>{new Date(`${date}T12:00:00`).toLocaleDateString(undefined, { weekday: "narrow" })}</small><i data-done={checked || undefined} data-status={status} data-today={date === today() || undefined}>{checked && <CheckIcon size={11} />}</i></span>; })}</div>}
    <div className="inline-actions"><span>{habit.streak} day streak · best {habit.best}</span><button type="button" onClick={onOpen}>History & details</button></div>
  </div>;
}
