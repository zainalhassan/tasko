import { useMemo, useState } from "react";
import { api, today, type Milestone, type Project, type Task } from "./api";
import { TaskList } from "./board";
import { GroupSymbol } from "./Groups";
import { BackIcon } from "./icons";
import { failure } from "./data";
import { isChecked } from "./shared-completion";

function projectTasks(projectId: string, tasks: Task[]) {
  return tasks.filter((task) => task.project?.id === projectId);
}

function settled(task: Task) {
  return task.wontDo || isChecked(task);
}

export function ProjectsBoard({
  projects,
  milestones,
  open,
  done,
  wont,
  deferred,
  selectedId,
  onSelect,
  onOpenTask,
  onToggle,
  onWontDo,
  onAdd,
  onChanged,
  onSettings,
}: {
  projects: Project[];
  milestones: Milestone[];
  open: Task[];
  done: Task[];
  wont: Task[];
  deferred: Task[];
  selectedId: string | null;
  onSelect: (id: string | null) => void;
  onOpenTask: (task: Task) => void;
  onToggle: (task: Task) => void;
  onWontDo: (task: Task) => void;
  onAdd: (projectId: string, milestoneId: string | null) => void;
  onChanged: () => void;
  onSettings: () => void;
}) {
  const listed = projects.filter((project) => project.kind !== "habit").sort((a, b) => a.position - b.position);
  const selected = listed.find((project) => project.id === selectedId) ?? null;
  const allTasks = [...open, ...done, ...wont, ...deferred];
  if (selected) {
    return (
      <ProjectDetail
        project={selected}
        milestones={milestones.filter((item) => item.projectId === selected.id).sort((a, b) => a.position - b.position)}
        tasks={projectTasks(selected.id, allTasks)}
        onBack={() => onSelect(null)}
        onOpenTask={onOpenTask}
        onToggle={onToggle} onWontDo={onWontDo}
        onAdd={onAdd}
        onChanged={onChanged}
      />
    );
  }
  return (
    <section className="projects-page" aria-label="Projects">
      <header className="projects-heading">
        <h1>Projects</h1>
        <p>Milestone progress across your work.</p>
      </header>
      {listed.length === 0 ? (
        <div className="empty">
          <p>No projects yet.</p>
          <p className="hint">Create a project in Settings, then add milestones here.</p>
          <button className="add-pill" type="button" onClick={onSettings}>Open Settings</button>
        </div>
      ) : (
        <ul className="project-list">
          {listed.map((project) => {
            const items = projectTasks(project.id, allTasks);
            const complete = items.filter(settled).length;
            const track = milestones.filter((item) => item.projectId === project.id).sort((a, b) => a.position - b.position);
            const behind = track.filter((item) => item.behind).length;
            const current = track.find((item) => item.current);
            return (
              <li key={project.id}>
                <button type="button" className="project-card" onClick={() => onSelect(project.id)}>
                  <span className="group-symbol" style={{ color: project.color }}><GroupSymbol project={project} /></span>
                  <span className="project-card-body">
                    <strong>{project.name}</strong>
                    <small>
                      {items.length === 0 ? "No tasks yet" : `${complete} of ${items.length} done`}
                      {current ? ` · ${current.name}` : ""}
                      {behind > 0 ? ` · ${behind} behind` : ""}
                      {project.mine === false ? " · Shared with you" : ""}
                    </small>
                    <span className="milestone-track" aria-hidden="true">
                      {track.length === 0 ? <i data-empty="" /> : track.map((item) => (
                        <i key={item.id} data-state={item.complete ? "done" : item.behind ? "behind" : item.current ? "current" : "open"} style={{ background: item.complete || item.current ? project.color : undefined }} />
                      ))}
                    </span>
                  </span>
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}

function ProjectDetail({
  project,
  milestones,
  tasks,
  onBack,
  onOpenTask,
  onToggle,
  onWontDo,
  onAdd,
  onChanged,
}: {
  project: Project;
  milestones: Milestone[];
  tasks: Task[];
  onBack: () => void;
  onOpenTask: (task: Task) => void;
  onToggle: (task: Task) => void;
  onWontDo: (task: Task) => void;
  onAdd: (projectId: string, milestoneId: string | null) => void;
  onChanged: () => void;
}) {
  const day = today();
  const owner = project.mine !== false;
  const complete = tasks.filter(settled).length;
  const behind = milestones.filter((item) => item.behind).length;
  const loose = tasks.filter((task) => !task.milestone);
  const [name, setName] = useState("");
  const [dueOn, setDueOn] = useState("");
  const [editing, setEditing] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const current = milestones.find((item) => item.current);

  async function run(action: () => Promise<unknown>) {
    if (busy) return;
    setBusy(true); setMessage("");
    try { await action(); onChanged(); }
    catch (error) { setMessage(failure(error)); }
    finally { setBusy(false); }
  }

  async function move(index: number, delta: number) {
    const next = milestones.slice();
    const [item] = next.splice(index, 1);
    next.splice(index + delta, 0, item);
    await run(() => api.orderMilestones(project.id, next.map((entry) => entry.id)));
  }

  return (
    <section className="projects-page project-detail" aria-label={project.name}>
      <button className="back" type="button" onClick={onBack}><BackIcon /><span>Projects</span></button>
      <header className="project-hero">
        <span className="group-symbol" style={{ color: project.color }}><GroupSymbol project={project} /></span>
        <div>
          <h1>{project.name}</h1>
          <p>{tasks.length === 0 ? "No tasks yet" : `${complete} of ${tasks.length} done`}{behind > 0 ? ` · ${behind} milestone${behind === 1 ? "" : "s"} behind` : ""}{current ? ` · Now: ${current.name}` : ""}</p>
        </div>
      </header>
      <ol className="milestone-rail" aria-label="Milestones">
        {milestones.map((item) => (
          <li key={item.id} data-state={item.complete ? "done" : item.behind ? "behind" : item.current ? "current" : "open"}>
            <span>{item.name}</span>
          </li>
        ))}
      </ol>
      {milestones.map((milestone, index) => {
        const rows = tasks.filter((task) => task.milestone?.id === milestone.id);
        return (
          <section key={milestone.id} className="milestone-block" data-state={milestone.complete ? "done" : milestone.behind ? "behind" : milestone.current ? "current" : "open"}>
            <header>
              <div>
                <h2>{milestone.name}</h2>
                <p>
                  {milestone.complete ? "Done" : milestone.behind ? "Behind" : milestone.current ? "Current" : "Upcoming"}
                  {milestone.dueOn ? ` · ${milestone.dueOn}` : ""}
                  {milestone.total > 0 ? ` · ${milestone.done} of ${milestone.total}` : " · No tasks yet"}
                </p>
              </div>
              {owner && (
                <div className="milestone-actions">
                  <button type="button" disabled={index === 0 || busy} aria-label={`Move ${milestone.name} up`} onClick={() => void move(index, -1)}>Move up</button>
                  <button type="button" disabled={index === milestones.length - 1 || busy} aria-label={`Move ${milestone.name} down`} onClick={() => void move(index, 1)}>Move down</button>
                  <button type="button" onClick={() => setEditing(editing === milestone.id ? null : milestone.id)}>{editing === milestone.id ? "Close" : "Edit"}</button>
                </div>
              )}
            </header>
            {editing === milestone.id && owner && (
              <MilestoneEditor milestone={milestone} busy={busy} onSave={(next) => void run(() => api.updateMilestone(milestone.id, next).then(() => setEditing(null)))} onDelete={() => void run(() => api.deleteMilestone(milestone.id).then(() => setEditing(null)))} />
            )}
            {rows.length > 0 && <TaskList tasks={rows} day={day} nested={false} canDrag={false} onToggle={onToggle} onWontDo={onWontDo} onReorder={() => undefined} onOpen={onOpenTask} />}
            <button className="text-btn" type="button" onClick={() => onAdd(project.id, milestone.id)}>Add task to {milestone.name}</button>
          </section>
        );
      })}
      <section className="milestone-block">
        <header><div><h2>Project tasks</h2><p>On this project, not on a milestone.</p></div></header>
        {loose.length > 0 && <TaskList tasks={loose} day={day} nested={false} canDrag={false} onToggle={onToggle} onWontDo={onWontDo} onReorder={() => undefined} onOpen={onOpenTask} />}
        <button className="text-btn" type="button" onClick={() => onAdd(project.id, null)}>Add task to {project.name}</button>
      </section>
      {owner && (
        <form className="settings-card milestone-add" onSubmit={(event) => {
          event.preventDefault();
          if (!name.trim()) return;
          void run(() => api.createMilestone(project.id, { name: name.trim(), dueOn: dueOn || null }).then(() => { setName(""); setDueOn(""); }));
        }}>
          <h2>New milestone</h2>
          <label className="field-label" htmlFor="milestone-name">Name</label>
          <input className="field" id="milestone-name" value={name} maxLength={80} required onChange={(event) => setName(event.target.value)} />
          <label className="field-label" htmlFor="milestone-due">Due date</label>
          <input className="field" id="milestone-due" type="date" value={dueOn} onChange={(event) => setDueOn(event.target.value)} />
          <button className="add-pill" type="submit" disabled={busy || !name.trim()}>Add milestone</button>
        </form>
      )}
      {message && <p className="sheet-error" role="alert">{message}</p>}
    </section>
  );
}

function MilestoneEditor({ milestone, busy, onSave, onDelete }: {
  milestone: Milestone; busy: boolean; onSave: (body: { name: string; dueOn: string | null }) => void; onDelete: () => void;
}) {
  const [name, setName] = useState(milestone.name);
  const [dueOn, setDueOn] = useState(milestone.dueOn ?? "");
  const dirty = useMemo(() => name.trim() !== milestone.name || (dueOn || null) !== milestone.dueOn, [name, dueOn, milestone]);
  return (
    <form className="milestone-edit" onSubmit={(event) => { event.preventDefault(); if (name.trim()) onSave({ name: name.trim(), dueOn: dueOn || null }); }}>
      <input className="field" aria-label="Milestone name" value={name} maxLength={80} required onChange={(event) => setName(event.target.value)} />
      <input className="field" aria-label="Milestone due date" type="date" value={dueOn} onChange={(event) => setDueOn(event.target.value)} />
      <button className="add-pill" type="submit" disabled={busy || !dirty || !name.trim()}>Save milestone</button>
      <button className="text-btn danger" type="button" disabled={busy} onClick={onDelete}>Delete milestone</button>
    </form>
  );
}
