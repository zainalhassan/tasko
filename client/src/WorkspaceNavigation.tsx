import { CalendarIcon, CheckIcon, HabitsIcon, PlusIcon, ProgressIcon, ProjectsIcon, SearchIcon, TasksIcon } from "./icons";
export function WorkspaceNavigation({ active, onDay, onTasks, onProjects, onHabits, onProgress, onSearch, onAdd }: {
  active: string; onDay: () => void; onTasks: () => void; onProjects: () => void; onHabits: () => void; onUpcoming: () => void; onProgress: () => void; onSearch: () => void; onAdd: () => void;
}) {
  return <aside className="workspace-rail" aria-label="Workspace"><button className="workspace-brand" type="button" onClick={onTasks} aria-label="Tasko tasks"><span className="tasko-brand-mark"><CheckIcon size={16} /></span><span>Tasko</span></button><nav aria-label="Main">
    {[
      { name: "Tasks", id: "tasks", icon: <TasksIcon />, action: onTasks },
      { name: "Projects", id: "projects", icon: <ProjectsIcon />, action: onProjects },
      { name: "Habits", id: "habits", icon: <HabitsIcon />, action: onHabits },
      { name: "Day", id: "day", icon: <CalendarIcon />, action: onDay },
      { name: "Progress", id: "progress", icon: <ProgressIcon />, action: onProgress },
      { name: "Search", id: "search", icon: <SearchIcon />, action: onSearch },
    ].map((item) => <button key={item.id} type="button" aria-label={item.name} aria-current={active === item.id ? "page" : undefined} onClick={item.action}>{item.icon}<span>{item.name}</span></button>)}
  </nav><button className="workspace-new" type="button" onClick={onAdd} aria-label="New item"><PlusIcon /><span>Add new</span></button></aside>;
}
