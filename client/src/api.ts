export type Project = { id: string; name: string };
export type Category = { id: string; name: string; color: string };
export type Task = {
  id: string;
  title: string;
  dueOn: string | null;
  done: boolean;
  project: Project;
  category: Category | null;
};
export type Habit = {
  id: string;
  title: string;
  doneToday: boolean;
  project: Project | null;
  category: Category | null;
};

export const palette = ["#C4552A", "#1D4ED8", "#7C3AED", "#BE185D", "#A16207", "#3F6212", "#0E7490", "#44403C"];

export function today(): string {
  const date = new Date();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${date.getFullYear()}-${month}-${day}`;
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(path, init);
  if (res.status === 204) return undefined as T;
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(typeof data.error === "string" ? data.error : "Can't reach Tasko.");
  return data as T;
}

function send(method: string, body?: unknown): RequestInit {
  return {
    method,
    headers: body === undefined ? undefined : { "content-type": "application/json" },
    body: body === undefined ? undefined : JSON.stringify(body),
  };
}

function query(params: Record<string, string | undefined>): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value) search.set(key, value);
  }
  const text = search.toString();
  return text ? `?${text}` : "";
}

export const api = {
  projects: () => request<Project[]>("/api/projects"),
  createProject: (name: string) => request<Project>("/api/projects", send("POST", { name })),
  deleteProject: (id: string) => request<void>(`/api/projects/${id}`, send("DELETE")),
  categories: () => request<Category[]>("/api/categories"),
  createCategory: (name: string, color: string) => request<Category>("/api/categories", send("POST", { name, color })),
  deleteCategory: (id: string) => request<void>(`/api/categories/${id}`, send("DELETE")),
  tasks: (filter: { projectId?: string; categoryId?: string; status: string; when: string }) =>
    request<Task[]>(
      `/api/tasks${query({ today: today(), status: filter.status, when: filter.when, projectId: filter.projectId, categoryId: filter.categoryId })}`,
    ),
  createTask: (body: { title: string; projectId: string; categoryId: string | null; dueOn: string | null }) =>
    request<Task>("/api/tasks", send("POST", body)),
  updateTask: (id: string, body: { title: string; projectId: string; categoryId: string | null; dueOn: string | null }) =>
    request<Task>(`/api/tasks/${id}`, send("PATCH", body)),
  toggleTask: (id: string) => request<Task>(`/api/tasks/${id}/toggle`, send("POST")),
  deleteTask: (id: string) => request<void>(`/api/tasks/${id}`, send("DELETE")),
  habits: (filter: { projectId?: string; categoryId?: string; status: string }) =>
    request<Habit[]>(
      `/api/habits${query({ today: today(), status: filter.status, projectId: filter.projectId, categoryId: filter.categoryId })}`,
    ),
  createHabit: (body: { title: string; projectId: string | null; categoryId: string | null }) =>
    request<Habit>("/api/habits", send("POST", body)),
  updateHabit: (id: string, body: { title: string; projectId: string | null; categoryId: string | null }) =>
    request<Habit>(`/api/habits/${id}`, send("PATCH", body)),
  toggleHabit: (id: string) => request<Habit>(`/api/habits/${id}/toggle`, send("POST", { day: today() })),
  deleteHabit: (id: string) => request<void>(`/api/habits/${id}`, send("DELETE")),
};
