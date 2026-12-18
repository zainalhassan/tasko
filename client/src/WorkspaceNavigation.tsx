import { CheckIcon, HabitsIcon, PlusIcon, ProgressIcon, SearchIcon, SettingsIcon, TasksIcon } from "./icons";
export function WorkspaceNavigation({ active, onTasks, onHabits, onProgress, onSearch, onSettings, onAdd }: {
  active: string; onTasks: () => void; onHabits: () => void; onUpcoming: () => void; onProgress: () => void; onSearch: () => void; onSettings: () => void; onAdd: () => void;
}) {
  return <aside className="workspace-rail" aria-label="Workspace"><button className="workspace-brand" type="button" onClick={onTasks} aria-label="Tasko tasks"><span className="tasko-brand-mark"><CheckIcon size={16} /></span><span>Tasko</span></button><nav aria-label="Main">
    {[
      { name: "Tasks", id: "tasks", icon: <TasksIcon />, action: onTasks },
      { name: "Habits", id: "habits", icon: <HabitsIcon />, action: onHabits },
      { name: "Progress", id: "progress", icon: <ProgressIcon />, action: onProgress },
      { name: "Search", id: "search", icon: <SearchIcon />, action: onSearch },
    ].map((item) => <button key={item.id} type="button" aria-current={active === item.id ? "page" : undefined} onClick={item.action}>{item.icon}<span>{item.name}</span></button>)}
  </nav><button className="workspace-new" type="button" onClick={onAdd} aria-label="New item"><PlusIcon /><span>Add new</span></button><button className="workspace-settings" type="button" aria-current={active === "settings" ? "page" : undefined} onClick={onSettings}><SettingsIcon /><span>Settings</span></button></aside>;
}
