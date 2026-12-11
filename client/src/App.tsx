import { useCallback, useEffect, useRef, useState } from "react";
import { api, palette, today, type Category, type Habit, type Project, type Task } from "./api";

type Tab = "tasks" | "habits";
type Status = "open" | "done";
type When = "any" | "today" | "overdue";
type Sheet =
  | { kind: "task"; task?: Task }
  | { kind: "habit"; habit?: Habit }
  | { kind: "manage" };

function dueLabel(dueOn: string): string {
  const day = today();
  if (dueOn === day) return "Today";
  const date = new Date(`${dueOn}T00:00:00`);
  return date.toLocaleDateString(undefined, { day: "numeric", month: "short" });
}

export function App() {
  const [tab, setTab] = useState<Tab>("tasks");
  const [status, setStatus] = useState<Status>("open");
  const [when, setWhen] = useState<When>("any");
  const [projectId, setProjectId] = useState<string | undefined>();
  const [categoryId, setCategoryId] = useState<string | undefined>();
  const [menu, setMenu] = useState<"project" | "category" | null>(null);
  const [projects, setProjects] = useState<Project[]>([]);
  const [categories, setCategories] = useState<Category[]>([]);
  const [tasks, setTasks] = useState<Task[]>([]);
  const [habits, setHabits] = useState<Habit[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [sheet, setSheet] = useState<Sheet | null>(null);
  const dialog = useRef<HTMLDialogElement>(null);

  const generation = useRef(0);
  const reload = useCallback(async () => {
    const id = ++generation.current;
    setLoading(true);
    setError(null);
    try {
      const [nextProjects, nextCategories] = await Promise.all([api.projects(), api.categories()]);
      const nextItems =
        tab === "tasks"
          ? await api.tasks({ projectId, categoryId, status, when })
          : await api.habits({ projectId, categoryId, status });
      if (generation.current !== id) return;
      setProjects(nextProjects);
      setCategories(nextCategories);
      if (tab === "tasks") setTasks(nextItems as Task[]);
      else setHabits(nextItems as Habit[]);
    } catch (reason) {
      if (generation.current !== id) return;
      setError(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    } finally {
      if (generation.current === id) setLoading(false);
    }
  }, [tab, status, when, projectId, categoryId]);

  useEffect(() => {
    void reload();
  }, [reload]);

  useEffect(() => {
    const element = dialog.current;
    if (!element) return;
    if (sheet && !element.open) element.showModal();
    if (!sheet && element.open) element.close();
  }, [sheet]);

  const project = projects.find((item) => item.id === projectId);
  const category = categories.find((item) => item.id === categoryId);
  const items = tab === "tasks" ? tasks : habits;
  const narrowed = Boolean(projectId || categoryId || status === "done" || (tab === "tasks" && when !== "any"));

  function emptyCopy(): { sentence: string; action: string; run: () => void } {
    if (narrowed && (projectId || categoryId || (tab === "tasks" && when !== "any"))) {
      return {
        sentence: "Nothing matches.",
        action: "Clear filters",
        run: () => {
          setProjectId(undefined);
          setCategoryId(undefined);
          setStatus("open");
          setWhen("any");
        },
      };
    }
    if (status === "done") {
      return { sentence: "Nothing finished.", action: "Show open", run: () => setStatus("open") };
    }
    if (tab === "habits") {
      return { sentence: "No habits yet.", action: "Add a habit", run: () => setSheet({ kind: "habit" }) };
    }
    return { sentence: "Nothing open.", action: "Add a task", run: () => setSheet({ kind: "task" }) };
  }

  async function toggle(id: string) {
    try {
      if (tab === "tasks") await api.toggleTask(id);
      else await api.toggleHabit(id);
      await reload();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    }
  }

  const empty = emptyCopy();

  return (
    <div className="app">
      <header className="top">
        <h1>Tasko</h1>
        <button className="text-btn" type="button" onClick={() => setSheet({ kind: "manage" })}>
          Manage
        </button>
      </header>

      <div className="chips" role="toolbar" aria-label="Filters">
        <button type="button" className="chip" aria-pressed={menu === "project"} onClick={() => setMenu(menu === "project" ? null : "project")}>
          {projectId === "none" ? "No project" : project?.name ?? "All projects"}
        </button>
        <button type="button" className="chip" aria-pressed={menu === "category"} onClick={() => setMenu(menu === "category" ? null : "category")}>
          {category ? (
            <>
              <i className="dot" style={{ background: category.color }} />
              {category.name}
            </>
          ) : (
            "All categories"
          )}
        </button>
        <button type="button" className="chip" aria-pressed={status === "done"} onClick={() => setStatus(status === "open" ? "done" : "open")}>
          {status === "open" ? "Open" : "Done"}
        </button>
        <button
          type="button"
          className="chip"
          aria-pressed={tab === "habits" || when !== "any"}
          onClick={() => {
            if (tab === "habits") return;
            setWhen(when === "any" ? "today" : when === "today" ? "overdue" : "any");
          }}
        >
          {tab === "habits" ? "Today" : when === "today" ? "Today" : when === "overdue" ? "Overdue" : "Any time"}
        </button>
      </div>

      {menu === "project" && (
        <div className="menu" role="listbox" aria-label="Project">
          <button type="button" className="choice" aria-pressed={!projectId} onClick={() => { setProjectId(undefined); setMenu(null); }}>
            All projects
          </button>
          {tab === "habits" && (
            <button type="button" className="choice" aria-pressed={projectId === "none"} onClick={() => { setProjectId("none"); setMenu(null); }}>
              No project
            </button>
          )}
          {projects.map((item) => (
            <button type="button" className="choice" key={item.id} aria-pressed={projectId === item.id} onClick={() => { setProjectId(item.id); setMenu(null); }}>
              {item.name}
            </button>
          ))}
        </div>
      )}
      {menu === "category" && (
        <div className="menu" role="listbox" aria-label="Category">
          <button type="button" className="choice" aria-pressed={!categoryId} onClick={() => { setCategoryId(undefined); setMenu(null); }}>
            All categories
          </button>
          {categories.map((item) => (
            <button type="button" className="choice" key={item.id} aria-pressed={categoryId === item.id} onClick={() => { setCategoryId(item.id); setMenu(null); }}>
              <i className="dot" style={{ background: item.color }} />
              {item.name}
            </button>
          ))}
        </div>
      )}

      {error && items.length === 0 ? (
        <div className="banner">
          <p>Can't reach Tasko.</p>
          <button className="primary" type="button" onClick={() => void reload()}>Retry</button>
        </div>
      ) : loading && items.length === 0 ? null : items.length === 0 ? (
        <div className="empty">
          <p>{empty.sentence}</p>
          <button className="primary" type="button" onClick={empty.run}>{empty.action}</button>
        </div>
      ) : (
        <ul className="list">
          {tab === "tasks"
            ? tasks.map((task) => (
                <li key={task.id}>
                  <button type="button" className="check" data-done={task.done} aria-label={task.done ? "Mark not done" : "Mark done"} onClick={() => void toggle(task.id)}>
                    <span>{task.done ? "✓" : ""}</span>
                  </button>
                  <button type="button" className="row" onClick={() => setSheet({ kind: "task", task })}>
                    <span className={task.done ? "title done" : "title"}>{task.title}</span>
                    <span className="meta">
                      {task.category && (
                        <span>
                          <i className="dot" style={{ background: task.category.color }} />
                          {task.category.name}
                        </span>
                      )}
                      <span>{task.project.name}</span>
                      {task.dueOn && <span>{dueLabel(task.dueOn)}</span>}
                    </span>
                  </button>
                </li>
              ))
            : habits.map((habit) => (
                <li key={habit.id}>
                  <button type="button" className="check" data-done={habit.doneToday} aria-label={habit.doneToday ? "Mark not done" : "Mark done"} onClick={() => void toggle(habit.id)}>
                    <span>{habit.doneToday ? "✓" : ""}</span>
                  </button>
                  <button type="button" className="row" onClick={() => setSheet({ kind: "habit", habit })}>
                    <span className={habit.doneToday ? "title done" : "title"}>{habit.title}</span>
                    <span className="meta">
                      {habit.category && (
                        <span>
                          <i className="dot" style={{ background: habit.category.color }} />
                          {habit.category.name}
                        </span>
                      )}
                      <span>{habit.project?.name ?? "No project"}</span>
                    </span>
                  </button>
                </li>
              ))}
        </ul>
      )}

      <nav className="bar">
        <button type="button" aria-current={tab === "tasks" ? "page" : undefined} onClick={() => { setLoading(true); setTab("tasks"); }}>Tasks</button>
        <button type="button" aria-current={tab === "habits" ? "page" : undefined} onClick={() => { setLoading(true); setTab("habits"); }}>Habits</button>
        <button className="add" type="button" aria-label={tab === "tasks" ? "Add a task" : "Add a habit"} onClick={() => setSheet(tab === "tasks" ? { kind: "task" } : { kind: "habit" })}>
          +
        </button>
      </nav>

      <dialog
        className="sheet"
        ref={dialog}
        onClose={() => setSheet(null)}
        onClick={(event) => {
          if (event.target === event.currentTarget) dialog.current?.close();
        }}
      >
        {sheet?.kind === "manage" ? (
          <Manage
            projects={projects}
            categories={categories}
            onChanged={() => void reload()}
          />
        ) : sheet?.kind === "task" ? (
          <TaskForm
            task={sheet.task}
            projects={projects}
            categories={categories}
            onClose={() => dialog.current?.close()}
            onSaved={() => void reload()}
          />
        ) : sheet?.kind === "habit" ? (
          <HabitForm
            habit={sheet.habit}
            projects={projects}
            categories={categories}
            onClose={() => dialog.current?.close()}
            onSaved={() => void reload()}
          />
        ) : null}
      </dialog>
    </div>
  );
}

function TaskForm({
  task,
  projects,
  categories,
  onClose,
  onSaved,
}: {
  task?: Task;
  projects: Project[];
  categories: Category[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const [title, setTitle] = useState(task?.title ?? "");
  const [projectId, setProjectId] = useState(task?.project.id ?? projects[0]?.id ?? "");
  const [newProject, setNewProject] = useState(projects.length === 0);
  const [projectName, setProjectName] = useState("");
  const [categoryId, setCategoryId] = useState<string | null>(task?.category?.id ?? null);
  const [newCategory, setNewCategory] = useState(false);
  const [categoryName, setCategoryName] = useState("");
  const [color, setColor] = useState(palette[0]);
  const [dueOn, setDueOn] = useState(task?.dueOn ?? "");
  const [message, setMessage] = useState("");

  async function save() {
    setMessage("");
    try {
      let nextProject = projectId;
      if (newProject) {
        if (!projectName.trim()) {
          setMessage("A task needs a project.");
          return;
        }
        nextProject = (await api.createProject(projectName)).id;
      }
      if (!nextProject) {
        setMessage("A task needs a project.");
        return;
      }
      let nextCategory = categoryId;
      if (newCategory) {
        if (!categoryName.trim()) {
          setMessage("Name is required.");
          return;
        }
        nextCategory = (await api.createCategory(categoryName, color)).id;
      }
      const body = { title, projectId: nextProject, categoryId: nextCategory, dueOn: dueOn || null };
      if (task) await api.updateTask(task.id, body);
      else await api.createTask(body);
      onSaved();
      onClose();
    } catch (reason) {
      setMessage(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    }
  }

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        void save();
      }}
    >
      <div className="handle" />
      <h2>{task ? "Edit task" : "New task"}</h2>
      <input aria-label="What do you want to do?" placeholder="What do you want to do?" value={title} onChange={(event) => setTitle(event.target.value)} autoFocus />
      <label>Project</label>
      <div className="choices">
        {projects.map((item) => (
          <button type="button" className="choice" key={item.id} aria-pressed={!newProject && projectId === item.id} onClick={() => { setNewProject(false); setProjectId(item.id); }}>
            {item.name}
          </button>
        ))}
        <button type="button" className="choice" aria-pressed={newProject} onClick={() => setNewProject(true)}>New project</button>
      </div>
      {newProject && <input aria-label="Project name" placeholder="Project name" value={projectName} onChange={(event) => setProjectName(event.target.value)} />}
      <label>Category</label>
      <div className="choices">
        <button type="button" className="choice" aria-pressed={!newCategory && categoryId === null} onClick={() => { setNewCategory(false); setCategoryId(null); }}>None</button>
        {categories.map((item) => (
          <button type="button" className="choice" key={item.id} aria-pressed={!newCategory && categoryId === item.id} onClick={() => { setNewCategory(false); setCategoryId(item.id); }}>
            <i className="dot" style={{ background: item.color }} />
            {item.name}
          </button>
        ))}
        <button type="button" className="choice" aria-pressed={newCategory} onClick={() => setNewCategory(true)}>New category</button>
      </div>
      {newCategory && (
        <>
          <input aria-label="Category name" placeholder="Category name" value={categoryName} onChange={(event) => setCategoryName(event.target.value)} />
          <div className="swatches" role="radiogroup" aria-label="Color">
            {palette.map((swatch) => (
              <button type="button" className="swatch-btn" key={swatch} aria-pressed={color === swatch} aria-label={swatch} onClick={() => setColor(swatch)}>
                <i className="swatch" style={{ background: swatch }} />
              </button>
            ))}
          </div>
        </>
      )}
      <label htmlFor="due">Due</label>
      <input id="due" type="date" value={dueOn} onChange={(event) => setDueOn(event.target.value)} />
      <p className="sheet-error">{message}</p>
      <button className="primary wide" type="submit">{task ? "Save" : "Add"}</button>
      {task && (
        <button
          className="danger"
          type="button"
          onClick={() => {
            void api.deleteTask(task.id).then(() => {
              onSaved();
              onClose();
            });
          }}
        >
          Delete
        </button>
      )}
    </form>
  );
}

function HabitForm({
  habit,
  projects,
  categories,
  onClose,
  onSaved,
}: {
  habit?: Habit;
  projects: Project[];
  categories: Category[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const [title, setTitle] = useState(habit?.title ?? "");
  const [projectId, setProjectId] = useState<string | null>(habit?.project?.id ?? null);
  const [newProject, setNewProject] = useState(false);
  const [projectName, setProjectName] = useState("");
  const [categoryId, setCategoryId] = useState<string | null>(habit?.category?.id ?? null);
  const [newCategory, setNewCategory] = useState(false);
  const [categoryName, setCategoryName] = useState("");
  const [color, setColor] = useState(palette[0]);
  const [message, setMessage] = useState("");

  async function save() {
    setMessage("");
    try {
      let nextProject = projectId;
      if (newProject) {
        if (!projectName.trim()) {
          setMessage("Name is required.");
          return;
        }
        nextProject = (await api.createProject(projectName)).id;
      }
      let nextCategory = categoryId;
      if (newCategory) {
        if (!categoryName.trim()) {
          setMessage("Name is required.");
          return;
        }
        nextCategory = (await api.createCategory(categoryName, color)).id;
      }
      const body = { title, projectId: nextProject, categoryId: nextCategory };
      if (habit) await api.updateHabit(habit.id, body);
      else await api.createHabit(body);
      onSaved();
      onClose();
    } catch (reason) {
      setMessage(reason instanceof Error ? reason.message : "Can't reach Tasko.");
    }
  }

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        void save();
      }}
    >
      <div className="handle" />
      <h2>{habit ? "Edit habit" : "New habit"}</h2>
      <input aria-label="What do you want to do?" placeholder="What do you want to do?" value={title} onChange={(event) => setTitle(event.target.value)} autoFocus />
      <label>Project</label>
      <div className="choices">
        <button type="button" className="choice" aria-pressed={!newProject && projectId === null} onClick={() => { setNewProject(false); setProjectId(null); }}>No project</button>
        {projects.map((item) => (
          <button type="button" className="choice" key={item.id} aria-pressed={!newProject && projectId === item.id} onClick={() => { setNewProject(false); setProjectId(item.id); }}>
            {item.name}
          </button>
        ))}
        <button type="button" className="choice" aria-pressed={newProject} onClick={() => setNewProject(true)}>New project</button>
      </div>
      {newProject && <input aria-label="Project name" placeholder="Project name" value={projectName} onChange={(event) => setProjectName(event.target.value)} />}
      <label>Category</label>
      <div className="choices">
        <button type="button" className="choice" aria-pressed={!newCategory && categoryId === null} onClick={() => { setNewCategory(false); setCategoryId(null); }}>None</button>
        {categories.map((item) => (
          <button type="button" className="choice" key={item.id} aria-pressed={!newCategory && categoryId === item.id} onClick={() => { setNewCategory(false); setCategoryId(item.id); }}>
            <i className="dot" style={{ background: item.color }} />
            {item.name}
          </button>
        ))}
        <button type="button" className="choice" aria-pressed={newCategory} onClick={() => setNewCategory(true)}>New category</button>
      </div>
      {newCategory && (
        <>
          <input aria-label="Category name" placeholder="Category name" value={categoryName} onChange={(event) => setCategoryName(event.target.value)} />
          <div className="swatches">
            {palette.map((swatch) => (
              <button type="button" className="swatch-btn" key={swatch} aria-pressed={color === swatch} aria-label={swatch} onClick={() => setColor(swatch)}>
                <i className="swatch" style={{ background: swatch }} />
              </button>
            ))}
          </div>
        </>
      )}
      <p className="sheet-error">{message}</p>
      <button className="primary wide" type="submit">{habit ? "Save" : "Add"}</button>
      {habit && (
        <button className="danger" type="button" onClick={() => { void api.deleteHabit(habit.id).then(() => { onSaved(); onClose(); }); }}>
          Delete
        </button>
      )}
    </form>
  );
}

function Manage({ projects, categories, onChanged }: { projects: Project[]; categories: Category[]; onChanged: () => void }) {
  const [projectName, setProjectName] = useState("");
  const [categoryName, setCategoryName] = useState("");
  const [color, setColor] = useState(palette[0]);
  const [message, setMessage] = useState("");

  return (
    <div className="manage">
      <div className="handle" />
      <h2>Manage</h2>
      <p className="note">Deleting a project deletes its tasks. Habits stay, without a project.</p>
      <label>Projects</label>
      {projects.map((project) => (
        <div className="manage-row" key={project.id}>
          <span>{project.name}</span>
          <button className="danger" type="button" onClick={() => void api.deleteProject(project.id).then(onChanged)}>Delete</button>
        </div>
      ))}
      <div className="add-row">
        <input aria-label="New project" placeholder="New project" value={projectName} onChange={(event) => setProjectName(event.target.value)} />
        <button
          className="primary"
          type="button"
          onClick={() => {
            void api.createProject(projectName).then(() => {
              setProjectName("");
              setMessage("");
              onChanged();
            }).catch((reason: unknown) => setMessage(reason instanceof Error ? reason.message : "Can't reach Tasko."));
          }}
        >
          Add
        </button>
      </div>
      <label>Categories</label>
      {categories.map((category) => (
        <div className="manage-row" key={category.id}>
          <span>
            <i className="dot" style={{ background: category.color }} /> {category.name}
          </span>
          <button className="danger" type="button" onClick={() => void api.deleteCategory(category.id).then(onChanged)}>Delete</button>
        </div>
      ))}
      <input aria-label="New category" placeholder="New category" value={categoryName} onChange={(event) => setCategoryName(event.target.value)} />
      <div className="swatches">
        {palette.map((swatch) => (
          <button type="button" className="swatch-btn" key={swatch} aria-pressed={color === swatch} aria-label={swatch} onClick={() => setColor(swatch)}>
            <i className="swatch" style={{ background: swatch }} />
          </button>
        ))}
      </div>
      <button
        className="primary"
        type="button"
        onClick={() => {
          void api.createCategory(categoryName, color).then(() => {
            setCategoryName("");
            setMessage("");
            onChanged();
          }).catch((reason: unknown) => setMessage(reason instanceof Error ? reason.message : "Can't reach Tasko."));
        }}
      >
        Add category
      </button>
      <p className="sheet-error">{message}</p>
    </div>
  );
}
