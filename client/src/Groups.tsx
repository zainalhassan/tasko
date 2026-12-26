import { useEffect, useRef, useState } from "react";
import { api, palette, type Project, type GroupKind } from "./api";
import { GroupMembers } from "./Account";
import { BackIcon, GroupIcon } from "./icons";
import { failure } from "./data";
import { useEdgeBack } from "./gestures";
import { groupIcons } from "../../shared/group-icons.ts";

const colourNames = ["Terracotta", "Blue", "Green", "Rose", "Purple", "Gold", "Teal", "Stone"];
export function GroupSymbol({ project }: { project: Pick<Project, "icon"> }) {
  return <GroupIcon id={project.icon} size={22} />;
}
export function GroupsPage({ projects, signedIn, onChanged, onDelete, onBack, only }: {
  projects: Project[]; signedIn: boolean; onChanged: () => void; onDelete: (project: Project) => void; onBack: () => void; only?: GroupKind;
}) {
  const [kind, setKind] = useState<GroupKind>(only ?? "task");
  const projectsOnly = kind === "task";
  const noun = projectsOnly ? "project" : "group";
  const Noun = projectsOnly ? "Project" : "Group";
  const [open, setOpen] = useState<string | null>(null);
  const [name, setName] = useState("");
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const root = useRef<HTMLDivElement>(null);
  useEdgeBack(root, onBack);
  const groups = projects.filter((project) => project.kind === kind).sort((a, b) => a.position - b.position);
  async function move(index: number, delta: number) {
    if (busy) return;
    const next = groups.slice();
    const [item] = next.splice(index, 1);
    next.splice(index + delta, 0, item);
    setBusy(true); setMessage("");
    try { await api.orderProjects(kind, next.map((project) => project.id)); onChanged(); }
    catch (error) { setMessage(failure(error)); }
    finally { setBusy(false); }
  }
  return <div className="settings groups-page" data-kind={kind} ref={root}>
    <button className="back" type="button" onClick={onBack}><BackIcon /><span>Settings</span></button>
    <h1>{projectsOnly ? "Projects" : "Habit groups"}</h1><p className="note">Organise, personalise, and share.</p>
    {!only && <div className="group-kind" role="group" aria-label="Group type">
      {(["task", "habit"] as const).map((value) => <button key={value} type="button" aria-pressed={kind === value} onClick={() => { setKind(value); setOpen(null); setName(""); setMessage(""); }}>{value === "task" ? "Projects" : "Habits"}</button>)}
    </div>}
    <p className="note">Choose a {noun} to edit it. Inbox and All are always available.</p>
    {groups.length === 0 && <p className="note">No {projectsOnly ? "projects" : "habit groups"} yet. Add your first below.</p>}
    {groups.map((project, index) => <GroupEditor key={project.id} project={project} signedIn={signedIn} open={open === project.id} onOpen={() => setOpen(open === project.id ? null : project.id)}
      canUp={index > 0 && groups[index - 1].mine !== false} canDown={index < groups.length - 1 && groups[index + 1].mine !== false} ordering={busy} onMove={(delta) => void move(index, delta)} onChanged={onChanged} onDelete={() => onDelete(project)} />)}
    <section className="settings-card"><h2>New {noun}</h2>
      <form className="inline-add" onSubmit={(event) => {
        event.preventDefault(); if (busy || !name.trim()) return;
        setBusy(true); setMessage("");
        void api.createProject(name.trim(), kind).then(() => { setName(""); onChanged(); }).catch((error) => setMessage(failure(error))).finally(() => setBusy(false));
      }}><input className="field" aria-label={`New ${noun} name`} placeholder={`${Noun} name`} maxLength={60} required value={name} onChange={(event) => setName(event.target.value)} />
        <button className="add-pill" type="submit" disabled={busy || !name.trim()}>Add {noun}</button></form>
    </section>
    {message && <p className="sheet-error" role="alert">{message}</p>}
  </div>;
}
function GroupEditor({ project, signedIn, open, onOpen, canUp, canDown, ordering, onMove, onChanged, onDelete }: {
  project: Project; signedIn: boolean; open: boolean; onOpen: () => void; canUp: boolean; canDown: boolean; ordering: boolean; onMove: (delta: number) => void; onChanged: () => void; onDelete: () => void;
}) {
  const [name, setName] = useState(project.name);
  const [color, setColor] = useState(project.color);
  const [icon, setIcon] = useState(project.icon ?? null);
  const [picker, setPicker] = useState<"icon" | "colour" | null>(null);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  useEffect(() => { setName(project.name); setColor(project.color); setIcon(project.icon ?? null); }, [project.name, project.color, project.icon]);
  const dirty = name.trim() !== project.name || color !== project.color || icon !== (project.icon ?? null);
  return <section className="group-card">
    <button className="group-summary" type="button" aria-expanded={open} aria-controls={`group-${project.id}`} onClick={onOpen}>
      <span className="group-symbol" style={{ color: project.color }}><GroupSymbol project={project} /></span>
      <span><strong>{project.name}</strong><small>{project.mine === false ? `Shared with you · Owner manages this ${project.kind === "habit" ? "group" : "project"}` : "Edit appearance & sharing"}</small></span><span aria-hidden="true">{open ? "−" : "+"}</span>
    </button>
    {open && <div className="group-details" id={`group-${project.id}`}>
      {project.mine === false ? <p className="note">Only the owner can edit this {project.kind === "habit" ? "group" : "project"} or manage its members. You can still use the items shared with you.</p> : <>
        <form onSubmit={(event) => {
          event.preventDefault(); if (busy || !dirty || !name.trim()) return;
          setBusy(true); setMessage("");
          void api.updateProject(project.id, { name: name.trim(), color, icon }).then(() => { setMessage("Changes saved"); onChanged(); }).catch((error) => setMessage(failure(error))).finally(() => setBusy(false));
        }}>
          <label className="field-label" htmlFor={`name-${project.id}`}>Name</label>
          <input className="field" id={`name-${project.id}`} value={name} maxLength={60} required onChange={(event) => setName(event.target.value)} />
          <button type="button" className="group-picker-toggle" aria-expanded={picker === "icon"} aria-controls={`icons-${project.id}`} onClick={() => setPicker(picker === "icon" ? null : "icon")}><GroupSymbol project={{ icon }} /><span>Icon · {groupIcons.find((choice) => choice.id === icon)?.label ?? "Folder"}</span><span aria-hidden="true">{picker === "icon" ? "−" : "+"}</span></button>
          <fieldset hidden={picker !== "icon"} id={`icons-${project.id}`} className="group-options"><legend>Choose an icon</legend><div className="group-options-grid">
            {groupIcons.map((choice) => <button type="button" key={choice.id ?? "folder"} aria-pressed={icon === choice.id} disabled={busy} onClick={() => setIcon(choice.id)}><GroupSymbol project={{ icon: choice.id }} /><span>{choice.id ? choice.label : "Folder"}</span></button>)}
          </div></fieldset>
          <button type="button" className="group-picker-toggle" aria-expanded={picker === "colour"} aria-controls={`colours-${project.id}`} onClick={() => setPicker(picker === "colour" ? null : "colour")}><i className="swatch" style={{ background: color }} /><span>Colour</span><span aria-hidden="true">{picker === "colour" ? "−" : "+"}</span></button>
          <fieldset hidden={picker !== "colour"} id={`colours-${project.id}`} className="group-options"><legend>Choose a colour</legend><div className="group-options-grid">
            {palette.map((swatch, index) => <button type="button" key={swatch} aria-pressed={color.toLowerCase() === swatch.toLowerCase()} disabled={busy} onClick={() => setColor(swatch)}><i className="swatch" style={{ background: swatch }} /><span>{colourNames[index] ?? swatch}</span></button>)}
          </div></fieldset>
          <button className="add-pill" type="submit" disabled={busy || !dirty || !name.trim()}>{busy ? "Saving…" : "Save changes"}</button>
        </form>
        {message && <p className="note" role="status">{message}</p>}
        <h3>Order</h3><div className="group-order-actions">
          <button type="button" disabled={!canUp || ordering || busy} aria-label={`Move ${project.name} up`} onClick={() => onMove(-1)}>↑ Move up</button>
          <button type="button" disabled={!canDown || ordering || busy} aria-label={`Move ${project.name} down`} onClick={() => onMove(1)}>↓ Move down</button>
        </div>
        <h3>Sharing</h3><p className="note">People you add can see and use this {project.kind === "habit" ? "group’s habits" : "project’s tasks"}.</p>
        {signedIn ? <GroupMembers projectId={project.id} /> : <p className="note">Sign in from Settings to share this group.</p>}
        <div className="group-delete"><button className="text-btn danger" type="button" disabled={busy} onClick={onDelete}>Delete {project.kind === "habit" ? "group" : "project"}…</button><p className="note">Choose whether to keep its items in Inbox before deleting.</p></div>
      </>}
    </div>}
  </section>;
}
