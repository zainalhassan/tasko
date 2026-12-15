import { useEffect, useRef, useState, type FormEvent } from "react";
import { AccountSettings, type AccountMode } from "./Account";
import { api, palette, type AccountSession, type ActivityEvent, type GroupKind, type Habit, type Project, type SearchHit, type Task } from "./api";
import { SectionMark, TaskList } from "./board";
import { Page } from "./chrome";
import { failure } from "./data";
import { useEdgeBack } from "./gestures";
import { BackIcon, SearchIcon } from "./icons";
import { Disclosure } from "./motion";
import { activityVerb, daysBetween, dayName, localDay, NAME_KEY, relativeTime, SWIPE_ACTIONS, SWIPE_LABEL, type SwipeAction } from "./util";
import { addDays } from "../../shared/schedule.ts";

const noop = () => {};

/* ───────────── onboarding ───────────── */

export function Onboarding({ onDone, onAuth }: { onDone: (name: string) => void; onAuth: (mode: AccountMode) => void }) {
  const [name, setName] = useState("");
  const ready = name.trim().length > 0;
  return (
    <div className="app onboard">
      <p className="kicker">Tasko</p>
      <h1>What should we call you?</h1>
      <p className="lead">Groups come later. Inbox holds anything you have not filed.</p>
      <input className="field" aria-label="Your name" placeholder="Your name" maxLength={40} value={name} autoFocus autoComplete="name" onChange={(event) => setName(event.target.value)} />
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
          Continue as guest
        </button>
        <div className="account-actions">
          <button type="button" className="page-close" onClick={() => onAuth("sign-in")}>Sign in</button>
          <button type="button" className="page-close" onClick={() => onAuth("create")}>Create an account</button>
        </div>
      </div>
    </div>
  );
}

/* ───────────── upcoming ───────────── */

export function UpcomingPage({
  tasks,
  deferred,
  day,
  onClose,
  onOpen,
  onToggle,
  onWontDo,
}: {
  tasks: Task[];
  deferred: Task[];
  day: string;
  onClose: () => void;
  onOpen: (task: Task) => void;
  onToggle: (task: Task) => void;
  onWontDo: (task: Task) => void;
}) {
  const open = tasks.filter((task) => !task.done && !task.wontDo);
  const overdue = open.filter((task) => task.dueOn && task.dueOn < day).sort((a, b) => (a.dueOn! < b.dueOn! ? -1 : 1));
  const days = Array.from({ length: 30 }, (_, index) => addDays(day, index));
  const later = open.filter((task) => !task.dueOn).sort((a, b) => a.position - b.position || a.title.localeCompare(b.title));
  const deferredOpen = deferred.filter((task) => !task.done && !task.wontDo);
  const total = open.filter((task) => task.dueOn && task.dueOn >= day && days.includes(task.dueOn)).length + deferredOpen.length;
  const byPriority = (a: Task, b: Task) => a.priority - b.priority || a.title.toLowerCase().localeCompare(b.title.toLowerCase());
  const list = (items: Task[], extra: { late?: boolean; anytimeSection?: boolean }) => (
    <TaskList tasks={items} day={day} nested={false} canDrag={false} showGroup late={extra.late} anytimeSection={extra.anytimeSection} onToggle={onToggle} onReorder={noop} onWontDo={onWontDo} onOpen={onOpen} />
  );
  return (
    <Page title="Upcoming" caption={total === 0 ? "Nothing scheduled" : `${total} in the next 30 days`} onClose={onClose} focusClose>
      {overdue.length > 0 && (
        <>
          <SectionMark label="Overdue" tone="var(--today)" />
          {list(overdue, { late: true })}
        </>
      )}
      {days.map((date) => {
        const rows = open.filter((task) => task.dueOn === date).sort(byPriority);
        const starting = deferredOpen.filter((task) => task.startOn === date).sort(byPriority);
        const all = [...rows, ...starting];
        if (all.length === 0) return null;
        return (
          <div key={date}>
            <p className="day-head">
              <strong>{dayName(date, day)}</strong>
              <span>{all.length}</span>
            </p>
            {list(all, {})}
          </div>
        );
      })}
      {later.length > 0 && (
        <>
          <SectionMark label="Anytime" tone="var(--muted)" />
            {list(later, { anytimeSection: true })}
        </>
      )}
      {overdue.length === 0 && total === 0 && later.length === 0 && <p className="page-empty">Nothing scheduled in the next 30 days.</p>}
    </Page>
  );
}

/* ───────────── timeline ───────────── */

const DAY_WIDTH = 28;
const LABEL_WIDTH = 132;

export function TimelinePage({ tasks, day, onClose, onOpen }: { tasks: Task[]; day: string; onClose: () => void; onOpen: (task: Task) => void }) {
  const start = addDays(day, -7);
  const days = Array.from({ length: 42 }, (_, index) => addDays(start, index));
  const live = tasks.filter((task) => !task.done && !task.wontDo);
  const dated = live
    .filter((task) => task.dueOn)
    .sort((a, b) => (a.startOn ?? a.dueOn!).localeCompare(b.startOn ?? b.dueOn!) || a.dueOn!.localeCompare(b.dueOn!) || a.title.localeCompare(b.title));
  const anytime = live.filter((task) => !task.dueOn).sort((a, b) => a.position - b.position || a.title.localeCompare(b.title));
  const clamp = (value: number) => Math.max(0, Math.min(days.length - 1, value));
  return (
    <Page title="Timeline" caption={dated.length === 0 ? "Nothing dated" : `${dated.length} open`} onClose={onClose}>
      {dated.length === 0 && anytime.length === 0 ? (
        <p className="page-empty">Give a task a start or due date to place it on the timeline.</p>
      ) : (
        <>
          {dated.length > 0 && (
            <div className="tl-scroll">
              <div className="tl" style={{ width: LABEL_WIDTH + days.length * DAY_WIDTH }}>
                <div className="tl-head">
                  <span className="tl-label" />
                  <span className="tl-days">
                    {days.map((date) => (
                      <span key={date} data-today={date === day ? "" : undefined} style={{ width: DAY_WIDTH }}>
                        {date.slice(8) === "01" || date === start ? new Date(`${date}T00:00:00`).toLocaleDateString("en-US", { month: "short" }) : Number(date.slice(8))}
                      </span>
                    ))}
                  </span>
                </div>
                {dated.map((task) => {
                  const from = clamp(daysBetween(start, task.startOn ?? task.dueOn!));
                  const to = clamp(daysBetween(start, task.dueOn!));
                  const late = task.dueOn! < day;
                  return (
                    <button type="button" key={task.id} className="tl-row" onClick={() => onOpen(task)}>
                      <span className="tl-label">{task.title}</span>
                      <span className="tl-track">
                        <i
                          style={{
                            left: from * DAY_WIDTH,
                            width: Math.max(1, to - from + 1) * DAY_WIDTH,
                            background: late ? "var(--today)" : task.project?.color ?? "var(--task)",
                          }}
                        />
                      </span>
                    </button>
                  );
                })}
              </div>
            </div>
          )}
          {anytime.length > 0 && (
            <>
              <SectionMark label="Anytime" tone="var(--muted)" />
              <ul className="plain">
                {anytime.map((task) => (
                  <li key={task.id}>
                    <button type="button" onClick={() => onOpen(task)}>{task.title}</button>
                  </li>
                ))}
              </ul>
            </>
          )}
        </>
      )}
    </Page>
  );
}

/* ───────────── activity ───────────── */

export function ActivityPage({ onClose, onTask, onHabit }: { onClose: () => void; onTask: (id: string) => void; onHabit: (id: string) => void }) {
  const [rows, setRows] = useState<ActivityEvent[]>([]);
  const [loading, setLoading] = useState(true);
  const [message, setMessage] = useState("");
  const [retry, setRetry] = useState(0);
  const [hasMore, setHasMore] = useState(true);
  useEffect(() => {
    let cancel = false;
    setLoading(true);
    setMessage("");
    api.activity().then((next) => {
      if (!cancel) setRows(next);
    }).catch((reason) => {
      if (!cancel) setMessage(failure(reason));
    }).finally(() => {
      if (!cancel) setLoading(false);
    });
    return () => {
      cancel = true;
    };
  }, [retry]);
  async function more() {
    setLoading(true);
    setMessage("");
    try {
      const older = await api.activity(rows[rows.length - 1]?.createdAt);
      setHasMore(older.some((next) => rows.every((row) => row.id !== next.id)));
      setRows((current) => [...current, ...older.filter((next) => current.every((item) => item.id !== next.id))]);
    } catch (reason) {
      setMessage(failure(reason));
    } finally {
      setLoading(false);
    }
  }
  const today = localDay(Date.now());
  let last = "";
  return (
    <Page title="Activity" caption={loading ? "Loading…" : rows.length === 0 ? "Nothing yet" : `${rows.length} recent`} onClose={onClose}>
      {!loading && rows.length === 0 && !message && <p className="page-empty">When you finish a task or leave a note, it shows up here.</p>}
      {message && <div className="board-status" role="status"><p>Couldn’t load activity.</p><button type="button" onClick={() => rows.length ? void more() : setRetry(retry + 1)}>Retry</button></div>}
      {rows.map((event) => {
        const date = localDay(event.createdAt);
        const head = date !== last;
        last = date;
        return (
          <div key={event.id}>
            {head && <SectionMark label={dayName(date, today)} tone="var(--muted)" />}
            <button
              type="button"
              className="act-row"
              onClick={() => {
                if (event.taskId) onTask(event.taskId);
                else if (event.habitId) onHabit(event.habitId);
              }}
            >
              <span className="avatar">{event.actor.name.slice(0, 1).toUpperCase()}</span>
              <span className="act-text">
                <strong>{event.actor.name} {activityVerb(event.kind)}</strong>
                {event.title && <span className="act-title">{event.title}</span>}
                {event.body && <span className="act-body">{event.body}</span>}
              </span>
              <span className="act-time">{relativeTime(event.createdAt)}</span>
            </button>
          </div>
        );
      })}
      {rows.length > 0 && hasMore && !loading && !message && (
        <button type="button" className="more" onClick={() => void more()}>
          Earlier
        </button>
      )}
    </Page>
  );
}

/* ───────────── search ───────────── */

export function SearchPanel({ day, onClose, onTask, onHabit }: { day: string; onClose: () => void; onTask: (task: Task) => void; onHabit: (habit: Habit) => void }) {
  const [query, setQuery] = useState("");
  const [hit, setHit] = useState<SearchHit | null>(null);
  const [searching, setSearching] = useState(false);
  const [retry, setRetry] = useState(0);
  const [message, setMessage] = useState("");
  useEffect(() => {
    const text = query.trim();
    if (text.length < 2) {
      setHit(null);
      setSearching(false);
      return;
    }
    let cancel = false;
    setSearching(true);
    const timer = window.setTimeout(() => {
      api.search(text).then((next) => {
        if (cancel) return;
        setHit(next);
        setMessage("");
      }).catch((reason) => {
        if (!cancel) setMessage(failure(reason));
      }).finally(() => {
        if (!cancel) setSearching(false);
      });
    }, 220);
    return () => {
      cancel = true;
      window.clearTimeout(timer);
    };
  }, [query, retry]);
  useEffect(() => {
    const key = (event: KeyboardEvent) => {
      if (event.key === "Escape" && !document.querySelector("dialog[open]")) onClose();
    };
    window.addEventListener("keydown", key);
    return () => window.removeEventListener("keydown", key);
  }, [onClose]);
  const results = hit ?? { tasks: [], habits: [] };
  const short = query.trim().length < 2;
  return (
    <div className="page search" role="dialog" aria-label="Search">
      <div className="search-bar">
        <SearchIcon size={20} />
        <input type="search" aria-label="Search tasks and habits" placeholder="Search tasks and habits" autoFocus value={query} onChange={(event) => setQuery(event.target.value)} />
        <button type="button" className="page-close" onClick={onClose}>Close</button>
      </div>
      <div className="page-body">
        {message ? (
          <div className="board-status" role="status"><p>Couldn’t search Tasko.</p><button type="button" onClick={() => setRetry(retry + 1)}>Retry</button></div>
        ) : short ? (
          <p className="page-empty">Type at least two letters.</p>
        ) : searching && !hit ? (
          <p className="page-empty">Searching…</p>
        ) : results.tasks.length === 0 && results.habits.length === 0 ? (
          <p className="page-empty">Nothing found.</p>
        ) : (
          <>
            {results.tasks.length > 0 && (
              <>
                <SectionMark label="Tasks" tone="var(--muted)" />
                <ul className="hits">
                  {results.tasks.map((task) => (
                    <li key={task.id}>
                      <button type="button" onClick={() => onTask(task)}>
                        <strong>{task.title}</strong>
                        <span>{[task.project?.name, task.dueOn ? dayName(task.dueOn, day) : null, task.done ? "Done" : task.wontDo ? "Won't do" : null].filter(Boolean).join("  ·  ")}</span>
                      </button>
                    </li>
                  ))}
                </ul>
              </>
            )}
            {results.habits.length > 0 && (
              <>
                <SectionMark label="Habits" tone="var(--muted)" />
                <ul className="hits">
                  {results.habits.map((habit) => (
                    <li key={habit.id}>
                      <button type="button" onClick={() => onHabit(habit)}>
                        <strong>{habit.title}</strong>
                        <span>{[habit.project?.name, `${habit.streak} day streak`, habit.archived ? "Archived" : null].filter(Boolean).join("  ·  ")}</span>
                      </button>
                    </li>
                  ))}
                </ul>
              </>
            )}
          </>
        )}
      </div>
    </div>
  );
}

/* ───────────── settings ───────────── */

function reserved(name: string): boolean {
  const key = name.trim().toLowerCase();
  return key === "inbox" || key === "all";
}

function GroupEditor({ kind, label, projects, onDelete, onChanged }: { kind: GroupKind; label: string; projects: Project[]; onDelete: (project: Project) => void; onChanged: () => void }) {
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
      setMessage(failure(reason));
    }
  }

  async function move(index: number, delta: number) {
    const next = projects.slice();
    if (next[index + delta]?.mine === false) return;
    const [item] = next.splice(index, 1);
    next.splice(index + delta, 0, item);
    try {
      await api.orderProjects(kind, next.map((project) => project.id));
      setMessage("");
      onChanged();
    } catch (reason) {
      setMessage(failure(reason));
    }
  }

  return (
    <section>
      <h3 className="field-label">{label}</h3>
      {projects.length === 0 && <p className="note">None yet.</p>}
      {projects.map((project, index) => project.mine === false ? (
        <p className="shared-group" key={project.id}><i className="swatch" style={{ background: project.color }} />{project.name} <small>Shared with you</small></p>
      ) : (
        <GroupRow
          key={project.id}
          project={project}
          first={index === 0 || projects[index - 1].mine === false}
          last={index === projects.length - 1 || projects[index + 1].mine === false}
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
      onError(failure(reason));
      setName(project.name);
    }
  }

  async function chooseColor(color: string) {
    try {
      await api.updateProject(project.id, { color });
      onError("");
      onChanged();
    } catch (reason) {
      onError(failure(reason));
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
      <Disclosure open={open}>
        <div className="swatches group-swatches">
          {palette.map((color) => (
            <button key={color} type="button" className="swatch-btn" aria-label={color} aria-pressed={project.color.toLowerCase() === color.toLowerCase()} onClick={() => void chooseColor(color)}>
              <i className="swatch" style={{ background: color }} />
            </button>
          ))}
        </div>
      </Disclosure>
    </div>
  );
}

function SwipeChoice({ label, value, onPick }: { label: string; value: SwipeAction; onPick: (action: SwipeAction) => void }) {
  return (
    <>
      <p className="setting-label">{label}</p>
      <div className="chips-row" role="radiogroup" aria-label={label}>
        {SWIPE_ACTIONS.map((action) => (
          <button key={action} type="button" role="radio" aria-checked={value === action} onClick={() => onPick(action)}>
            {SWIPE_LABEL[action]}
          </button>
        ))}
      </div>
    </>
  );
}

export function SettingsPage({
  name,
  onName,
  session,
  onAuth,
  onSignOut,
  taskProjects,
  habitProjects,
  swipeStart,
  swipeEnd,
  onSwipe,
  onDelete,
  onChanged,
  onCompleted,
  onArchived,
  onClose,
}: {
  name: string;
  onName: (name: string) => void;
  session: AccountSession | null;
  onAuth: (mode: AccountMode) => void;
  onSignOut: () => Promise<void>;
  taskProjects: Project[];
  habitProjects: Project[];
  swipeStart: SwipeAction;
  swipeEnd: SwipeAction;
  onSwipe: (side: "start" | "end", action: SwipeAction) => void;
  onDelete: (project: Project) => void;
  onChanged: () => void;
  onCompleted: () => void;
  onArchived: () => void;
  onClose: () => void;
}) {
  const [draft, setDraft] = useState(name);
  const root = useRef<HTMLDivElement>(null);
  useEdgeBack(root, onClose);
  useEffect(() => {
    const key = (event: KeyboardEvent) => {
      if (event.key === "Escape" && !(document.querySelector("dialog[open]"))) onClose();
    };
    window.addEventListener("keydown", key);
    return () => window.removeEventListener("keydown", key);
  }, [onClose]);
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
    <div className="settings" ref={root}>
      <button className="back" type="button" onClick={onClose}>
        <BackIcon />
        <span>Back</span>
      </button>
      <h1>Settings</h1>
      <AccountSettings session={session} onAuth={onAuth} onSignOut={onSignOut} projects={[...taskProjects, ...habitProjects]} />
      {!session && <section className="settings-card">
        <h2>You</h2>
        <label className="field-label" htmlFor="your-name">Your name</label>
        <input id="your-name" className="field" value={draft} maxLength={40} onChange={(event) => setDraft(event.target.value)} onBlur={commit} />
      </section>}
      <section className="settings-card">
        <h2>Swipes</h2>
        <SwipeChoice label="Swipe right" value={swipeStart} onPick={(action) => onSwipe("start", action)} />
        <SwipeChoice label="Swipe left" value={swipeEnd} onPick={(action) => onSwipe("end", action)} />
        <p className="note">Won't do mutes a habit's reminder for the selected day.</p>
      </section>
      <section className="settings-card">
        <h2>Groups</h2>
        <GroupEditor kind="task" label="Task groups" projects={taskProjects} onDelete={onDelete} onChanged={onChanged} />
        <GroupEditor kind="habit" label="Habit groups" projects={habitProjects} onDelete={onDelete} onChanged={onChanged} />
      </section>
      <section className="settings-card">
        <h2>Library</h2>
        <button className="menu-item" type="button" onClick={onCompleted}>Completed tasks<span>›</span></button>
        <button className="menu-item" type="button" onClick={onArchived}>Archived habits<span>›</span></button>
      </section>
    </div>
  );
}
