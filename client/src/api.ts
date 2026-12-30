export type ProgressPeriod = "week" | "month" | "all";
export type ProgressData = {
  period?: ProgressPeriod;
  today: string;
  days: { day: string; count: number }[];
  open: number;
  overdue: number;
  habits: { id: string; title: string; archived?: boolean; streak: number; best: number; total: number; days: string[] }[];
};
export type GroupKind = "task" | "habit";
export type Project = { id: string; name: string; kind: GroupKind; color: string; position: number; icon?: string | null; mine?: boolean };
export type MilestoneRef = { id: string; name: string; dueOn: string | null; position: number };
export type Milestone = MilestoneRef & {
  projectId: string;
  complete: boolean;
  current: boolean;
  behind: boolean;
  open: number;
  done: number;
  total: number;
};
export type Category = { id: string; name: string; color: string };
export type Priority = 0 | 1 | 2 | 3;
type CompletionMode = "anyone" | "everyone" | "each";
export type Partner = { id: string; name: string; username: string; doneToday: boolean; streak: number; removable?: boolean; viaGroup?: boolean; hasAvatar?: boolean };
type SharedCheck = { dayTimes?: Record<string, string>; doneWhen?: CompletionMode; checkedByMe?: boolean; partners?: Partner[] };

export type Task = SharedCheck & {
  id: string;
  title: string;
  dueOn: string | null;
  startOn: string | null;
  position: number;
  done: boolean;
  wontDo: boolean;
  priority: Priority;
  notes: string | null;
  repeat: string | null;
  remindAt: string | null;
  remindEarly: number | null;
  project: Project | null;
  milestone?: MilestoneRef | null;
  category: Category | null;
  subtasks?: Task[];
  assignee?: Pick<Partner, "id" | "name" | "username"> | null;
};
export type TaskStatus = "open" | "done" | "wontdo" | "deferred";
export type TaskPatch = Partial<ItemBody> & { startOn?: string | null; wontDo?: boolean; done?: boolean };
export type Actor = { id: string; username: string; name: string };
export type AccountSession = Actor & { token: string };
export const SESSION_KEY = "tasko.account";
export const SESSION_EXPIRED = "tasko:session-expired";

export function readSession(): AccountSession | null {
  try {
    const saved = JSON.parse(localStorage.getItem(SESSION_KEY) ?? "null");
    if (saved && [saved.token, saved.id, saved.username, saved.name].every((value) => typeof value === "string" && value.length > 0)) {
      return { token: saved.token, id: saved.id, username: saved.username, name: saved.name };
    }
  } catch {
    return null;
  }
  return null;
}

let sessionToken = readSession()?.token;
export function setSessionToken(next: AccountSession | null) {
  sessionToken = next?.token;
}

export function saveSession(next: AccountSession | null) {
  setSessionToken(next);
  try {
    if (next) {
      const { token, id, username, name } = next;
      localStorage.setItem(SESSION_KEY, JSON.stringify({ token, id, username, name }));
    } else localStorage.removeItem(SESSION_KEY);
  } catch {
    // The session remains usable in this tab.
  }
}
export type ActivityEvent = {
  id: string;
  kind: string;
  body: string | null;
  createdAt: number;
  taskId: string | null;
  habitId: string | null;
  projectId: string | null;
  title: string | null;
  actor: Actor;
};
export type SearchHit = { tasks: Task[]; habits: Habit[] };
export type Habit = SharedCheck & {
  id: string;
  title: string;
  doneToday: boolean;
  countToday: number;
  calendarCounts?: Record<string, number>;
  priority: Priority;
  notes: string | null;
  repeat: string | null;
  remindAt: string | null;
  remindEarly: number | null;
  archived: boolean;
  createdAt: number;
  position: number;
  streak: number;
  best: number;
  total: number;
  project: Project | null;
  category: Category | null;
  icon?: string | null;
  mine?: boolean;
};

export type BoardRoster = {
  open: Task[];
  done: Task[];
  wont: Task[];
  deferred: Task[];
  habits: Habit[];
  archived: Habit[];
  milestones?: Milestone[];
};

export type ItemBody = {
  title: string;
  projectId: string | null;
  milestoneId?: string | null;
  categoryId?: string | null;
  dueOn?: string | null;
  priority: Priority;
  icon?: string | null;
  notes: string | null;
  repeat: string | null;
  remindAt?: string | null;
  remindEarly?: number | null;
};

export const palette = ["#C05638", "#31436F", "#2F6A4E", "#8A4B3C", "#5C4A78", "#8A6A2A", "#3E5C68", "#6E655C"];

export function today(): string {
  const date = new Date();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${date.getFullYear()}-${month}-${day}`;
}

class ApiError extends Error {
  constructor(readonly status: number, message: string) {
    super(message);
  }
}

async function request<T>(path: string, init?: RequestInit, authenticated = true): Promise<T> {
  const token = authenticated ? sessionToken : undefined;
  const headers = new Headers(init?.headers);
  if (token) {
    headers.set("authorization", `Bearer ${token}`);
    headers.set("x-tasko-client", "pwa");
  }
  const res = await fetch(path, { ...init, headers, cache: token ? "no-store" : init?.cache });
  if (res.status === 401 && token && token === sessionToken) window.dispatchEvent(new Event(SESSION_EXPIRED));
  if (res.status === 204) return undefined as T;
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new ApiError(res.status, typeof data.error === "string" ? data.error : "Can't reach Tasko.");
  return data as T;
}

export async function watchBoardUpdates(token: string, signal: AbortSignal, onRefresh: () => void) {
  let retryMs = 1_000;
  while (!signal.aborted) {
    const connection = new AbortController();
    const disconnect = () => connection.abort();
    signal.addEventListener("abort", disconnect, { once: true });
    let timeout: number | undefined;
    const renewTimeout = () => {
      window.clearTimeout(timeout);
      timeout = window.setTimeout(disconnect, 35_000);
    };
    try {
      renewTimeout();
      const response = await fetch("/api/board/updates", {
        headers: { accept: "text/event-stream", authorization: `Bearer ${token}`, "x-tasko-client": "pwa" },
        cache: "no-store",
        signal: connection.signal,
      });
      if (response.status === 401) {
        if (token === sessionToken && !signal.aborted) window.dispatchEvent(new Event(SESSION_EXPIRED));
        return;
      }
      if (response.ok && response.body && response.headers.get("content-type")?.startsWith("text/event-stream")) {
        const reader = response.body.getReader();
        const decoder = new TextDecoder();
        let buffered = "";
        try {
          while (!signal.aborted) {
            const { done, value } = await reader.read();
            if (done) break;
            renewTimeout();
            const lines = (buffered + decoder.decode(value, { stream: true })).split("\n");
            buffered = lines.pop() ?? "";
            if (buffered.length > 1024) break;
            for (const line of lines) {
              if (line.trimEnd() === "data: refresh" && !signal.aborted) {
                retryMs = 1_000;
                onRefresh();
              }
            }
          }
        } finally {
          reader.releaseLock();
        }
      }
    } catch {
      // A dropped connection falls back to the normal board request while it reconnects.
    } finally {
      window.clearTimeout(timeout);
      signal.removeEventListener("abort", disconnect);
      disconnect();
    }
    if (signal.aborted) return;
    onRefresh();
    await new Promise<void>((resolve) => {
      const finish = () => {
        window.clearTimeout(timer);
        signal.removeEventListener("abort", finish);
        resolve();
      };
      const timer = window.setTimeout(finish, retryMs);
      signal.addEventListener("abort", finish, { once: true });
    });
    retryMs = Math.min(retryMs * 2, 30_000);
  }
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
  setDayTime: (kind: "task" | "habit", id: string, day: string, time: string | null) =>
    request<{ ok: true }>("/api/day-time", send("PUT", { kind, id, day, time })),
  board: () => request<BoardRoster>(`/api/board${query({ today: today() })}`).catch((error: unknown) => {
    if (error instanceof ApiError && error.status === 404) return undefined;
    throw error;
  }),
  register: (body: { username: string; email: string; password: string; displayName?: string }) =>
    request<AccountSession>("/api/account", send("POST", body), false),
  login: (username: string, password: string) =>
    request<AccountSession>("/api/account/login", send("POST", { username, password }), false),
  logout: () => request<void>("/api/account/session", send("DELETE")),
  projectShares: (id: string) => request<Actor[]>(`/api/projects/${id}/share`),
  shareProject: (id: string, username: string) => request<Actor[]>(`/api/projects/${id}/share`, send("POST", { username })),
  unshareProject: (id: string, userId: string) => request<void>(`/api/projects/${id}/share/${userId}`, send("DELETE")),
  stats: (period: ProgressPeriod = "week") => request<ProgressData>(`/api/stats${query({ today: today(), period })}`),
  projects: () => request<Project[]>("/api/projects"),
  createProject: (name: string, kind: GroupKind) => request<Project>("/api/projects", send("POST", { name, kind })),
  updateProject: (id: string, body: { name?: string; color?: string; icon?: string | null }) => request<Project>(`/api/projects/${id}`, send("PATCH", body)),
  orderProjects: (kind: GroupKind, ids: string[]) => request<Project[]>("/api/projects/order", send("PUT", { kind, ids })),
  deleteProject: (id: string) => request<void>(`/api/projects/${id}`, send("DELETE")),
  milestones: () => request<Milestone[]>(`/api/milestones${query({ today: today() })}`),
  projectMilestones: (id: string) => request<Milestone[]>(`/api/projects/${id}/milestones${query({ today: today() })}`),
  createMilestone: (projectId: string, body: { name: string; dueOn?: string | null }) =>
    request<Milestone>(`/api/projects/${projectId}/milestones`, send("POST", body)),
  updateMilestone: (id: string, body: { name?: string; dueOn?: string | null }) =>
    request<Milestone>(`/api/milestones/${id}`, send("PATCH", body)),
  orderMilestones: (projectId: string, ids: string[]) =>
    request<Milestone[]>(`/api/projects/${projectId}/milestones/order`, send("PUT", { ids })),
  deleteMilestone: (id: string) => request<void>(`/api/milestones/${id}`, send("DELETE")),
  categories: () => request<Category[]>("/api/categories"),
  createCategory: (name: string, color: string) => request<Category>("/api/categories", send("POST", { name, color })),
  deleteCategory: (id: string) => request<void>(`/api/categories/${id}`, send("DELETE")),
  tasks: (filter: { projectId?: string; categoryId?: string; status: TaskStatus; when: string }) =>
    request<Task[]>(
      `/api/tasks${query({ today: today(), status: filter.status, when: filter.when, projectId: filter.projectId, categoryId: filter.categoryId })}`,
    ),
  createTask: (body: ItemBody & { parentId?: string; id?: string }) => request<Task>("/api/tasks", send("POST", body)),
  updateTask: (id: string, body: TaskPatch) => request<Task>(`/api/tasks/${id}`, send("PATCH", body)),
  wontDoTask: (id: string, wontDo = true) => request<Task>(`/api/tasks/${id}/wont`, send("POST", { wontDo })),
  orderTasks: (ids: string[]) => request<Task[]>("/api/tasks/order", send("PUT", { ids })),
  orderSubtasks: (parentId: string, ids: string[]) =>
    request<Task>(`/api/tasks/${encodeURIComponent(parentId)}/subtasks/order`, send("PUT", { ids })),
  orderHabits: (ids: string[]) => request<Habit[]>("/api/habits/order", send("PUT", { ids })),
  search: (q: string) => request<SearchHit>(`/api/search${query({ q })}`),
  activity: (before?: number) => request<ActivityEvent[]>(`/api/activity${query({ limit: "40", before: before ? String(before) : undefined })}`),
  itemActivity: (ref: { taskId?: string; habitId?: string }) => request<ActivityEvent[]>(`/api/activity/item${query(ref)}`),
  postNote: (body: string, ref: { taskId?: string; habitId?: string }) => request<ActivityEvent>("/api/activity", send("POST", { body, ...ref })),
  toggleTask: (id: string, done?: boolean) => request<Task>(`/api/tasks/${id}/toggle`, send("POST", { today: today(), done })),
  deleteTask: (id: string) => request<void>(`/api/tasks/${id}`, send("DELETE")),
  habits: (filter: { projectId?: string; categoryId?: string; status: string; archived?: boolean }) =>
    request<Habit[]>(
      `/api/habits${query({
        today: today(),
        status: filter.archived ? undefined : filter.status,
        archived: filter.archived ? "1" : undefined,
        projectId: filter.projectId,
        categoryId: filter.categoryId,
      })}`,
    ),
  createHabit: (body: ItemBody) => request<Habit>("/api/habits", send("POST", body)),
  shareHabit: (id: string, username: string) => request<Habit>(`/api/habits/${encodeURIComponent(id)}/share`, send("POST", { username })),
  unshareHabit: (id: string, userId: string) => request<void>(`/api/habits/${encodeURIComponent(id)}/share/${encodeURIComponent(userId)}`, send("DELETE")),
  updateHabit: (id: string, body: ItemBody) => request<Habit>(`/api/habits/${id}`, send("PATCH", body)),
  archiveHabit: (id: string, archived: boolean) => request<Habit>(`/api/habits/${id}`, send("PATCH", { archived })),
  habitMarks: (id: string) => request<{ days: string[]; counts: Record<string, number> }>(`/api/habits/${id}/marks`),
  habitPartnerAvatar: (habitId: string, partnerId: string, signal: AbortSignal) =>
    request<{ avatar: string }>(`/api/habits/${encodeURIComponent(habitId)}/partners/${encodeURIComponent(partnerId)}/avatar`, { signal }),
  toggleHabit: (id: string, day = today(), done?: boolean, count?: number) => request<Habit>(`/api/habits/${id}/toggle`, send("POST", { day, done, count })),
  deleteHabit: (id: string) => request<void>(`/api/habits/${id}`, send("DELETE")),
};
