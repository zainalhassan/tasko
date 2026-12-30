import assert from "node:assert/strict";
import test from "node:test";
import { dateProgress } from "../../client/src/calendarProgress.ts";
import type { Hono } from "hono";
import { createApp } from "../src/app.ts";
import { openDatabase } from "../src/db.ts";

function app(): Hono {
  return createApp(openDatabase(":memory:"));
}

async function call(app: Hono, path: string, init?: RequestInit) {
  const res = await app.request(path, init);
  const text = await res.text();
  return { status: res.status, body: text ? JSON.parse(text) : null };
}

test("task positions drive the ungrouped widget and subtasks keep their saved order", async () => {
  const api = app();
  const date = "2026-12-11";
  const create = async (body: object, path = "/api/tasks") => {
    const result = await call(api, path, post(path, body));
    assert.equal(result.status, 201);
    return result.body;
  };
  const order = (path: string, ids: string[]) => call(api, path, { ...post(path, { ids }), method: "PUT" });
  const ids = (items: { id: string }[]) => items.map((item) => item.id);
  const group = await create({ name: "Home" }, "/api/projects");
  const inbox = await create({ title: "Alpha", dueOn: date });
  const parent = await create({ title: "Zulu", dueOn: date, projectId: group.id });
  const first = await create({ title: "First", parentId: parent.id });
  const second = await create({ title: "Second", parentId: parent.id });
  const childOrder = `/api/tasks/${parent.id}/subtasks/order`;
  const toggle = `/api/tasks/${second.id}/toggle`;
  assert.equal((await call(api, toggle, post(toggle, { done: true, today: date }))).body.done, true);
  assert.equal((await order(childOrder, [second.id, inbox.id])).status, 400);
  assert.equal((await order(childOrder, [second.id, first.id])).status, 200);
  const third = await create({ title: "Third", parentId: parent.id });
  const board = await call(api, `/api/board?today=${date}`);
  assert.deepEqual(ids(board.body.open.find((item: { id: string }) => item.id === parent.id).subtasks), [second.id, first.id, third.id]);

  assert.equal((await order("/api/tasks/order", [parent.id, inbox.id])).status, 200);
  const widget = `/api/widget?date=${date}`;
  const widgetTasks = (await call(api, widget)).body.tasks;
  assert.deepEqual(ids(widgetTasks), [parent.id, inbox.id]);
  assert.deepEqual(widgetTasks[0].subtaskChecks, [true, false, false]);
  assert.deepEqual(widgetTasks[1].subtaskChecks, []);
  assert.deepEqual(ids((await call(api, `${widget}&groupBy=true`)).body.tasks), [inbox.id, parent.id]);
});

function post(path: string, body: unknown): RequestInit {
  return { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(body) };
}

test("projects, tasks, habits, filters, and the widget", async () => {
  const api = app();
  const today = "2026-12-11";
  const project = (await call(api, "/api/projects", post("/api/projects", { name: "  Home  " }))).body;
  const work = (await call(api, "/api/projects", post("/api/projects", { name: "Work" }))).body;
  const habitHome = (await call(api, "/api/projects", post("/api/projects", { name: "Home", kind: "habit" }))).body;
  assert.equal(project.name, "Home");
  assert.equal(project.kind, "task");
  assert.equal(project.position, 0);
  assert.equal(work.position, 1);
  assert.notEqual(project.color, work.color);
  assert.equal(habitHome.kind, "habit");
  const blocked = await call(api, "/api/projects", post("/api/projects", { name: "Inbox" }));
  assert.equal(blocked.status, 400);
  const tinted = await call(api, `/api/projects/${project.id}`, {
    method: "PATCH",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ color: "#2f5d9f" }),
  });
  assert.equal(tinted.status, 200);
  assert.equal(tinted.body.color, "#2F5D9F");
  const ordered = await call(api, "/api/projects/order", {
    method: "PUT",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ kind: "task", ids: [work.id, project.id] }),
  });
  assert.deepEqual(
    ordered.body.map((item: { id: string }) => item.id),
    [work.id, project.id],
  );

  const errand = (
    await call(api, "/api/categories", post("/api/categories", { name: "Errand", color: "#1d4ed8" }))
  ).body;
  assert.equal(errand.color, "#1D4ED8");

  const inbox = (await call(api, "/api/tasks", post("/api/tasks", { title: "Loose note" }))).body;
  assert.equal(inbox.project, null);
  const unnamed = await call(api, "/api/tasks", post("/api/tasks", { title: "   " }));
  assert.equal(unnamed.status, 400);

  const milk = (
    await call(
      api,
      "/api/tasks",
      post("/api/tasks", { title: "Buy milk", projectId: project.id, categoryId: errand.id, dueOn: today }),
    )
  ).body;
  const late = (
    await call(api, "/api/tasks", post("/api/tasks", { title: "Call dentist", projectId: work.id, dueOn: "2026-12-01" }))
  ).body;
  await call(api, "/api/tasks", post("/api/tasks", { title: "Someday", projectId: project.id }));

  const open = await call(api, `/api/tasks?today=${today}&status=open`);
  assert.deepEqual(
    open.body.map((task: { title: string }) => task.title),
    ["Call dentist", "Buy milk", "Loose note", "Someday"],
  );

  const dueToday = await call(api, `/api/tasks?today=${today}&status=open&when=today&projectId=${project.id}`);
  assert.equal(dueToday.body.length, 1);
  assert.equal(dueToday.body[0].category.name, "Errand");

  const overdue = await call(api, `/api/tasks?today=${today}&status=open&when=overdue`);
  assert.equal(overdue.body.length, 1);
  assert.equal(overdue.body[0].id, late.id);

  const walk = (await call(api, "/api/habits", post("/api/habits", { title: "Walk" }))).body;
  const stretch = (
    await call(api, "/api/habits", post("/api/habits", { title: "Stretch", projectId: habitHome.id, categoryId: errand.id }))
  ).body;
  assert.equal(walk.project, null);
  assert.equal(walk.doneToday, false);

  const marked = await call(api, `/api/habits/${walk.id}/done`, post(`/api/habits/${walk.id}/done`, { day: today }));
  assert.equal(marked.body.doneToday, true);
  const again = await call(api, `/api/habits/${walk.id}/done`, post(`/api/habits/${walk.id}/done`, { day: today }));
  assert.equal(again.body.doneToday, true);

  const openHabits = await call(api, `/api/habits?today=${today}&status=open&projectId=none`);
  assert.equal(openHabits.body.length, 0);
  const doneHabits = await call(api, `/api/habits?today=${today}&status=done`);
  assert.equal(doneHabits.body[0].id, walk.id);

  const widget = await call(api, `/api/widget?date=${today}`);
  assert.deepEqual(
    widget.body.tasks.map((task: { title: string; overdue: boolean }) => [task.title, task.overdue]),
    [
      ["Call dentist", true],
      ["Buy milk", false],
    ],
  );
  assert.equal(widget.body.habits.length, 2);
  assert.equal(widget.body.habits.find((habit: { id: string }) => habit.id === walk.id).done, true);
  assert.equal(stretch.category.color, "#1D4ED8");

  const crossed = await call(api, "/api/habits", post("/api/habits", { title: "Nope", projectId: project.id }));
  assert.equal(crossed.status, 400);

  const removed = await call(api, `/api/projects/${project.id}`, { method: "DELETE" });
  assert.equal(removed.status, 204);
  const remaining = await call(api, `/api/tasks?today=${today}&status=open`);
  assert.deepEqual(
    remaining.body.map((task: { title: string }) => task.title),
    ["Call dentist", "Buy milk", "Loose note", "Someday"],
  );
  const moved = remaining.body.find((task: { title: string }) => task.title === "Buy milk");
  assert.equal(moved.project, null);
  const kept = remaining.body.find((task: { title: string }) => task.title === "Call dentist");
  assert.equal(kept.project.name, "Work");
  const habit = await call(api, `/api/habits?today=${today}&status=open`);
  assert.equal(habit.body.find((item: { id: string }) => item.id === stretch.id).project.name, "Home");
  assert.equal(habit.body.find((item: { id: string }) => item.id === stretch.id).project.kind, "habit");
  const wrong = await call(api, "/api/tasks", post("/api/tasks", { title: "Nope", projectId: habitHome.id }));
  assert.equal(wrong.status, 400);

  const water = (
    await call(
      api,
      "/api/tasks",
      post("/api/tasks", {
        title: "Water plants",
        dueOn: today,
        priority: 3,
        notes: "The fern by the window",
        repeat: "daily",
      }),
    )
  ).body;
  assert.equal(water.priority, 3);
  assert.equal(water.notes, "The fern by the window");
  assert.equal(water.repeat, "daily");
  const watered = await call(api, `/api/tasks/${water.id}/toggle`, post(`/api/tasks/${water.id}/toggle`, { today }));
  assert.equal(watered.body.done, true);
  const againOpen = await call(api, `/api/tasks?today=${today}&status=open`);
  const next = againOpen.body.find((task: { title: string }) => task.title === "Water plants");
  assert.equal(next.dueOn, "2026-12-12");
  assert.equal(next.repeat, "daily");
  assert.equal(next.priority, 3);

  const monday = (
    await call(api, "/api/habits", post("/api/habits", { title: "Piano", repeat: "days:1" }))
  ).body;
  assert.equal(monday.repeat, "days:1");
  const friday = await call(api, `/api/widget?date=${today}`);
  assert.equal(friday.body.habits.some((item: { title: string }) => item.title === "Piano"), false);
  const nextMonday = await call(api, "/api/widget?date=2026-12-14");
  assert.equal(nextMonday.body.habits.some((item: { title: string }) => item.title === "Piano"), true);
});

test("habits keep a streak, a calendar, an archive, and a reminder", async () => {
  const api = app();
  const today = "2026-12-11";
  const habit = (
    await call(api, "/api/habits", post("/api/habits", { title: "Read", remindAt: "21:00", remindEarly: 15 }))
  ).body;
  assert.equal(habit.remindAt, "21:00");
  assert.equal(habit.remindEarly, 15);
  assert.equal(habit.streak, 0);
  await call(api, `/api/habits/${habit.id}/toggle`, post(`/api/habits/${habit.id}/toggle`, { day: "2026-12-10" }));
  const marked = await call(api, `/api/habits/${habit.id}/toggle`, post(`/api/habits/${habit.id}/toggle`, { day: today }));
  assert.equal(marked.body.doneToday, true);
  assert.equal(marked.body.streak, 2);
  assert.equal(marked.body.total, 2);
  assert.equal(marked.body.best, 2);
  const paused = await call(api, `/api/habits/${habit.id}/toggle`, post(`/api/habits/${habit.id}/toggle`, { day: today }));
  assert.equal(paused.body.streak, 1);
  const marks = await call(api, `/api/habits/${habit.id}/marks`);
  assert.deepEqual(marks.body.days, ["2026-12-10"]);
  const archived = await call(api, `/api/habits/${habit.id}`, {
    method: "PATCH",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ archived: true }),
  });
  assert.equal(archived.body.archived, true);
  const open = await call(api, `/api/habits?today=${today}&status=open`);
  assert.equal(open.body.some((item: { id: string }) => item.id === habit.id), false);
  const stored = await call(api, `/api/habits?today=${today}&archived=1`);
  assert.equal(stored.body[0].id, habit.id);
  const bad = await call(api, "/api/habits", post("/api/habits", { title: "Nope", remindEarly: 7 }));
  assert.equal(bad.status, 400);
  const task = (
    await call(api, "/api/tasks", post("/api/tasks", { title: "Call", dueOn: today, remindAt: "09:00", remindEarly: 0 }))
  ).body;
  assert.equal(task.remindAt, "09:00");
  assert.equal(task.remindEarly, 0);
});

test("a backup can be exported and imported into a fresh server", async () => {
  const api = app();
  const today = "2026-12-11";
  await call(api, "/api/tasks", post("/api/tasks", { title: "Backup me", dueOn: today }));
  const dump = await call(api, "/api/export");
  assert.equal(dump.body.version, 1);
  assert.equal(dump.body.tasks.some((row: { title: string }) => row.title === "Backup me"), true);
  const fresh = app();
  const imported = await call(fresh, "/api/import", post("/api/import", dump.body));
  assert.equal(imported.status, 200);
  assert.ok(imported.body.imported > 0);
  const listed = await call(fresh, `/api/tasks?today=${today}&status=open`);
  assert.equal(listed.body.some((row: { title: string }) => row.title === "Backup me"), true);
});

test("stats show the last thirty days and today's work", async () => {
  const api = app();
  const today = new Date().toISOString().slice(0, 10);
  const task = (await call(api, "/api/tasks", post("/api/tasks", { title: "Ship it", dueOn: today }))).body;
  await call(api, `/api/tasks/${task.id}/toggle`, post("/api/tasks", { done: true }));
  const stats = await call(api, `/api/stats?today=${today}`);
  assert.equal(stats.body.days.length, 30);
  assert.equal(stats.body.days.at(-1).count, 1);
  assert.equal(stats.body.open, 0);
  const habit = (await call(api, "/api/habits", post("/api/habits", { title: "Walk" }))).body;
  await call(api, `/api/habits/${habit.id}/toggle`, post("/api/habits", { day: today }));
  const again = await call(api, `/api/stats?today=${today}`);
  assert.equal(again.body.habits[0].days.includes(today), true);
});

test("a deferred task stays out of the open list until its start day", async () => {
  const api = app();
  const today = "2026-12-11";
  const later = (await call(api, "/api/tasks", post("/api/tasks", { title: "Renew passport", dueOn: "2026-12-20", startOn: "2026-12-15" }))).body;
  assert.equal(later.startOn, "2026-12-15");
  const early = await call(api, `/api/tasks?today=${today}&status=open`);
  assert.equal(early.body.some((row: { id: string }) => row.id === later.id), false);
  const onDay = await call(api, `/api/tasks?today=2026-12-15&status=open`);
  assert.equal(onDay.body.some((row: { id: string }) => row.id === later.id), true);
  const widget = await call(api, `/api/widget?date=2026-12-20`);
  assert.equal(widget.body.tasks.some((row: { id: string }) => row.id === later.id), true);
  const cleared = await call(api, `/api/tasks/${later.id}`, {
    method: "PATCH",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ startOn: null }),
  });
  assert.equal(cleared.body.startOn, null);
});

test("search finds tasks and habits by title and notes", async () => {
  const api = app();
  const today = "2026-12-11";
  await call(api, "/api/tasks", post("/api/tasks", { title: "Book the ferry", dueOn: today, notes: "Passport in the blue drawer" }));
  await call(api, "/api/habits", post("/api/habits", { title: "Stretch", notes: "after the passport check" }));
  const byNote = await call(api, "/api/search?q=passport");
  assert.deepEqual(byNote.body.tasks.map((row: { title: string }) => row.title), ["Book the ferry"]);
  assert.deepEqual(byNote.body.habits.map((row: { title: string }) => row.title), ["Stretch"]);
  const byTitle = await call(api, "/api/search?q=ferry");
  assert.deepEqual(byTitle.body.tasks.map((row: { id: string }) => row.id).length, 1);
  const short = await call(api, "/api/search?q=f");
  assert.deepEqual(short.body, { tasks: [], habits: [] });
  const none = await call(api, "/api/search?q=zeppelin");
  assert.deepEqual(none.body, { tasks: [], habits: [] });
});

test("a task can be set aside as won't do and restored", async () => {
  const api = app();
  const today = "2026-12-11";
  const task = (await call(api, "/api/tasks", post("/api/tasks", { title: "Renew the lease", dueOn: today }))).body;
  const setAside = await call(api, `/api/tasks/${task.id}/wont`, post("/api/tasks", { wontDo: true }));
  assert.equal(setAside.status, 200);
  assert.equal(setAside.body.wontDo, true);
  assert.equal(setAside.body.done, false);
  const open = await call(api, `/api/tasks?today=${today}&status=open`);
  assert.deepEqual(open.body.map((row: { id: string }) => row.id), []);
  const setAsideList = await call(api, `/api/tasks?today=${today}&status=wontdo`);
  assert.deepEqual(setAsideList.body.map((row: { id: string }) => row.id), [task.id]);
  const widget = await call(api, `/api/widget?date=${today}`);
  assert.deepEqual(widget.body.tasks.map((row: { id: string }) => row.id), []);
  const restored = await call(api, `/api/tasks/${task.id}/wont`, post("/api/tasks", { wontDo: false }));
  assert.equal(restored.body.wontDo, false);
  const back = await call(api, `/api/tasks?today=${today}&status=open`);
  assert.deepEqual(back.body.map((row: { id: string }) => row.id), [task.id]);
});

test("tasks keep the order they were given", async () => {
  const api = app();
  const today = "2026-12-11";
  const first = (await call(api, "/api/tasks", post("/api/tasks", { title: "Alpha", dueOn: today }))).body;
  const second = (await call(api, "/api/tasks", post("/api/tasks", { title: "Beta", dueOn: today }))).body;
  const listed = await call(api, `/api/tasks?today=${today}&status=open`);
  assert.deepEqual(
    listed.body.map((task: { title: string }) => task.title),
    ["Alpha", "Beta"],
  );
  const moved = await call(api, "/api/tasks/order", {
    method: "PUT",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ ids: [second.id, first.id] }),
  });
  assert.equal(moved.status, 200);
  assert.deepEqual(
    moved.body.map((task: { title: string }) => task.title),
    ["Beta", "Alpha"],
  );
  const again = await call(api, `/api/tasks?today=${today}&status=open`);
  assert.deepEqual(
    again.body.map((task: { id: string }) => task.id),
    [second.id, first.id],
  );
  const bad = await call(api, "/api/tasks/order", {
    method: "PUT",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ ids: [first.id] }),
  });
  assert.equal(bad.status, 400);
});

test("habits keep the order they were given", async () => {
  const api = app();
  const today = "2026-12-11";
  const first = (await call(api, "/api/habits", post("/api/habits", { title: "Alpha" }))).body;
  const second = (await call(api, "/api/habits", post("/api/habits", { title: "Beta" }))).body;
  const listed = await call(api, `/api/habits?today=${today}`);
  assert.deepEqual(
    listed.body.map((item: { title: string }) => item.title),
    ["Alpha", "Beta"],
  );
  const moved = await call(api, "/api/habits/order", {
    method: "PUT",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ ids: [second.id, first.id] }),
  });
  assert.equal(moved.status, 200);
  assert.deepEqual(
    moved.body.map((item: { title: string }) => item.title),
    ["Beta", "Alpha"],
  );
  const again = await call(api, `/api/habits?today=${today}`);
  assert.deepEqual(
    again.body.map((item: { id: string }) => item.id),
    [second.id, first.id],
  );
  const bad = await call(api, "/api/habits/order", {
    method: "PUT",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ ids: [first.id] }),
  });
  assert.equal(bad.status, 400);
});

test("an account can sign in, and collaboration stays closed without one", async () => {
  const api = app();
  const anonymous = await call(api, "/api/collaborate", { method: "POST" });
  assert.equal(anonymous.status, 401);
  const missing = await call(api, "/api/account", post("/api/account", { username: "zain", password: "longenough" }));
  assert.equal(missing.status, 400);
  const photo = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";
  const created = await call(api, "/api/account", post("/api/account", {
    username: "zain_h",
    email: "Zain@Example.com",
    password: "longenough",
    displayName: "  Zain  ",
    avatar: photo,
  }));
  assert.equal(created.status, 201);
  assert.equal(created.body.username, "zain_h");
  assert.equal(created.body.email, "zain@example.com");
  assert.equal(created.body.displayName, "Zain");
  assert.equal(created.body.name, "Zain");
  assert.equal(created.body.avatar, photo);
  const plain = await call(api, "/api/account", post("/api/account", { username: "ada", email: "ada@example.com", password: "longenough" }));
  assert.equal(plain.status, 201);
  assert.equal(plain.body.displayName, null);
  assert.equal(plain.body.avatar, null);
  assert.equal(plain.body.name, "ada");
  const duplicate = await call(api, "/api/account", post("/api/account", { username: "Zain_H", email: "other@example.com", password: "anotherone" }));
  assert.equal(duplicate.status, 409);
  const signed = await call(api, "/api/account/login", post("/api/account/login", { username: "zain@example.com", password: "longenough" }));
  assert.equal(signed.status, 200);
  const auth = { authorization: `Bearer ${signed.body.token}` };
  const me = await call(api, "/api/account", { headers: auth });
  assert.equal(me.body.name, "Zain");
  const together = await call(api, "/api/collaborate", { method: "POST", headers: auth });
  assert.equal(together.status, 200);
  assert.equal(together.body.ready, false);
  const wrong = await call(api, "/api/account/login", post("/api/account/login", { username: "zain_h", password: "nope-nope" }));
  assert.equal(wrong.status, 401);
});

test("shared groups and habits keep each person's marks", async () => {
  const api = app();
  const ada = (await call(api, "/api/account", post("/api/account", { username: "ada", email: "ada@example.com", password: "longenough" }))).body;
  const beau = (await call(api, "/api/account", post("/api/account", { username: "beau", email: "beau@example.com", password: "longenough" }))).body;
  const asUser = (token: string, body: unknown) => ({
    method: "POST",
    headers: { "content-type": "application/json", authorization: `Bearer ${token}` },
    body: JSON.stringify(body),
  });
  const closed = await call(api, "/api/habits/missing/share", post("/api/habits/missing/share", { username: "beau" }));
  assert.equal(closed.status, 401);
  const group = (await call(api, "/api/projects", asUser(ada.token, { name: "Islam", kind: "habit" }))).body;
  const habit = (await call(api, "/api/habits", asUser(ada.token, { title: "Fajr", projectId: group.id, repeat: "daily", doneWhen: "each" }))).body;
  assert.equal(habit.doneWhen, "each");
  const sharedGroup = await call(api, `/api/projects/${group.id}/share`, asUser(ada.token, { username: "beau" }));
  assert.equal(sharedGroup.status, 200);
  assert.equal(sharedGroup.body[0].username, "beau");
  const sharedHabit = await call(api, `/api/habits/${habit.id}/share`, asUser(ada.token, { username: "beau" }));
  assert.equal(sharedHabit.status, 200);
  const today = "2026-12-12";
  const marked = await call(api, `/api/habits/${habit.id}/toggle`, asUser(beau.token, { day: today }));
  assert.equal(marked.status, 200);
  assert.equal(marked.body.doneToday, true);
  const ownerView = await call(api, `/api/habits?today=${today}`, { headers: { authorization: `Bearer ${ada.token}` } });
  const fajr = ownerView.body.find((item: { title: string }) => item.title === "Fajr");
  assert.equal(fajr.doneToday, false);
  assert.equal(fajr.partners[0].username, "beau");
  assert.equal(fajr.partners[0].doneToday, true);
  const stranger = await call(api, "/api/projects");
  assert.equal(stranger.body.length, 0);
});

test("a habit owner can remove and restore a member inherited from a group", async () => {
  const api = app();
  const today = "2026-12-12";
  const photo = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";
  async function register(username: string, avatar?: string) {
    const created = await call(api, "/api/account", post("/api/account", { username, email: `${username}@example.com`, password: "longenough", avatar }));
    assert.equal(created.status, 201);
    return { authorization: `Bearer ${created.body.token}` };
  }
  const owner = await register("habit_owner");
  const member = await register("habit_member", photo);
  const outsider = await register("habit_outsider");
  const write = (path: string, headers: Record<string, string>, body: object) =>
    call(api, path, { ...post(path, body), headers: { ...headers, "content-type": "application/json" } });
  const group = (await write("/api/projects", owner, { name: "Fitness", kind: "habit" })).body;
  const shared = await write(`/api/projects/${group.id}/share`, owner, { username: "habit_member" });
  const personId = shared.body[0].id;
  const habit = (await write("/api/habits", owner, { title: "Stretch", projectId: group.id, doneWhen: "anyone" })).body;
  const other = (await write("/api/habits", owner, { title: "Walk", projectId: group.id })).body;
  const share = `/api/habits/${habit.id}/share`;
  const remove = `${share}/${personId}`;
  const marks = `/api/habits/${habit.id}/marks`;
  const avatarPath = `/api/habits/${habit.id}/partners/${personId}/avatar`;
  const board = `/api/board?today=${today}`;
  const marked = await write(`/api/habits/${habit.id}/toggle`, member, { day: today, done: true });
  assert.equal(marked.body.doneToday, true);
  const ownerHabit = () => call(api, board, { headers: owner }).then((res) => res.body.habits.find((item: { id: string }) => item.id === habit.id));
  assert.deepEqual((await ownerHabit()).partners.map((person: { viaGroup: boolean; removable: boolean }) => [person.viaGroup, person.removable]), [[true, true]]);
  const [partner] = (await ownerHabit()).partners;
  assert.equal(partner.hasAvatar, true);
  assert.equal(partner.avatar, undefined);
  assert.equal((await call(api, avatarPath, { headers: owner })).body.avatar, photo);
  assert.equal((await call(api, avatarPath)).status, 401);
  assert.equal((await call(api, avatarPath, { headers: outsider })).status, 404);
  assert.equal((await call(api, remove, { method: "DELETE", headers: member })).status, 404);
  assert.equal((await call(api, remove, { method: "DELETE", headers: owner })).status, 204);
  const after = await ownerHabit();
  assert.deepEqual(after.partners, []);
  assert.equal(after.doneToday, false);
  const memberList = await call(api, board, { headers: member });
  assert.deepEqual(memberList.body.habits.map((item: { id: string }) => item.id), [other.id]);
  assert.equal((await call(api, marks, { headers: member })).status, 404);
  assert.equal((await call(api, avatarPath, { headers: owner })).status, 404);
  assert.equal((await write(`/api/habits/${habit.id}/toggle`, member, { day: today })).status, 404);
  await write(`/api/habits/${habit.id}/toggle`, owner, { day: today, done: true });
  await write(`/api/habits/${habit.id}/toggle`, owner, { day: today, done: false });
  assert.equal((await write(share, owner, { username: "habit_member" })).status, 200);
  assert.deepEqual((await call(api, marks, { headers: member })).body.days, [today]);
  assert.equal((await call(api, avatarPath, { headers: owner })).body.avatar, photo);
  assert.equal((await ownerHabit()).doneToday, true);
});

test("done when anyone finishes a shared chore for everyone", async () => {
  const api = app();
  const ada = (await call(api, "/api/account", post("/api/account", { username: "bed_ada", email: "bed_ada@example.com", password: "longenough" }))).body;
  const beau = (await call(api, "/api/account", post("/api/account", { username: "bed_beau", email: "bed_beau@example.com", password: "longenough" }))).body;
  const asUser = (token: string, body: unknown) => ({
    method: "POST",
    headers: { "content-type": "application/json", authorization: `Bearer ${token}` },
    body: JSON.stringify(body),
  });
  const patch = (token: string, body: unknown) => ({
    method: "PATCH",
    headers: { "content-type": "application/json", authorization: `Bearer ${token}` },
    body: JSON.stringify(body),
  });
  const group = (await call(api, "/api/projects", asUser(ada.token, { name: "Home", kind: "habit" }))).body;
  await call(api, `/api/projects/${group.id}/share`, asUser(ada.token, { username: "bed_beau" }));
  const habit = (await call(api, "/api/habits", asUser(ada.token, { title: "Change bedding", projectId: group.id, repeat: "daily" }))).body;
  assert.equal(habit.doneWhen, "anyone");
  const today = "2026-12-14";
  const marked = await call(api, `/api/habits/${habit.id}/toggle`, asUser(beau.token, { day: today }));
  assert.equal(marked.status, 200);
  assert.equal(marked.body.doneToday, true);
  const view = await call(api, `/api/habits?today=${today}&status=done`, { headers: { authorization: `Bearer ${ada.token}` } });
  assert.ok(view.body.some((item: { title: string; doneToday: boolean }) => item.title === "Change bedding" && item.doneToday));
  const taskGroup = (await call(api, "/api/projects", asUser(ada.token, { name: "Chores", kind: "task" }))).body;
  await call(api, `/api/projects/${taskGroup.id}/share`, asUser(ada.token, { username: "bed_beau" }));
  const task = (await call(api, "/api/tasks", asUser(ada.token, { title: "Take bins out", projectId: taskGroup.id, dueOn: today }))).body;
  assert.equal(task.doneWhen, "anyone");
  const finished = await call(api, `/api/tasks/${task.id}/toggle`, asUser(beau.token, { done: true, today }));
  assert.equal(finished.status, 200);
  assert.equal(finished.body.done, true);
  const adaOpen = await call(api, `/api/tasks?status=open&when=any&today=${today}`, { headers: { authorization: `Bearer ${ada.token}` } });
  assert.ok(!adaOpen.body.some((item: { id: string }) => item.id === task.id));
  const walk = (await call(api, "/api/habits", asUser(ada.token, { title: "Evening walk", projectId: group.id, repeat: "daily", doneWhen: "everyone" }))).body;
  assert.equal(walk.doneWhen, "everyone");
  const firstCheck = await call(api, `/api/habits/${walk.id}/toggle`, asUser(ada.token, { day: today }));
  assert.equal(firstCheck.body.checkedByMe, true);
  assert.equal(firstCheck.body.doneToday, false);
  const habitUndo = await call(api, `/api/habits/${walk.id}/toggle`, asUser(ada.token, { day: today, done: false }));
  assert.equal(habitUndo.body.checkedByMe, false);
  await call(api, `/api/habits/${walk.id}/toggle`, asUser(ada.token, { day: today, done: true }));
  const mid = await call(api, `/api/habits?today=${today}&status=open`, { headers: { authorization: `Bearer ${beau.token}` } });
  const midWalk = mid.body.find((item: { title: string }) => item.title === "Evening walk");
  assert.equal(midWalk.doneToday, false);
  assert.equal(midWalk.partners.find((p: { username: string }) => p.username === "bed_ada").doneToday, true);
  await call(api, `/api/habits/${walk.id}/toggle`, asUser(beau.token, { day: today }));
  const doneWalk = await call(api, `/api/habits?today=${today}&status=done`, { headers: { authorization: `Bearer ${ada.token}` } });
  assert.ok(doneWalk.body.some((item: { title: string; doneToday: boolean }) => item.title === "Evening walk" && item.doneToday));
  const everyoneTask = (await call(api, "/api/tasks", asUser(ada.token, { title: "Shared walk plan", projectId: taskGroup.id, dueOn: today, doneWhen: "everyone" }))).body;
  const firstTaskCheck = await call(api, `/api/tasks/${everyoneTask.id}/toggle`, asUser(ada.token, { done: true, today }));
  assert.equal(firstTaskCheck.body.checkedByMe, true);
  assert.equal(firstTaskCheck.body.done, false);
  const taskUndo = await call(api, `/api/tasks/${everyoneTask.id}/toggle`, asUser(ada.token, { done: false, today }));
  assert.equal(taskUndo.body.checkedByMe, false);
  await call(api, `/api/tasks/${everyoneTask.id}/toggle`, asUser(ada.token, { done: true, today }));
  const half = await call(api, `/api/tasks?status=open&when=any&today=${today}`, { headers: { authorization: `Bearer ${beau.token}` } });
  const halfTask = half.body.find((item: { id: string }) => item.id === everyoneTask.id);
  assert.ok(halfTask);
  assert.equal(halfTask.done, false);
  assert.equal(halfTask.partners.find((p: { username: string }) => p.username === "bed_ada").doneToday, true);
  await call(api, `/api/tasks/${everyoneTask.id}/toggle`, asUser(beau.token, { done: true, today }));
  const closed = await call(api, `/api/tasks?status=done&when=any&today=${today}`, { headers: { authorization: `Bearer ${ada.token}` } });
  assert.ok(closed.body.some((item: { id: string; done: boolean }) => item.id === everyoneTask.id && item.done));
  const retarget = await call(api, `/api/habits/${walk.id}`, patch(ada.token, { doneWhen: "each", title: "Evening walk" }));
  assert.equal(retarget.status, 200);
  assert.equal(retarget.body.doneWhen, "each");
});

test("habit icons survive ordinary edits and can be removed", async () => {
  const api = app();
  const created = await call(api, "/api/habits", post("/api/habits", { title: "Morning pages", icon: "journal" }));
  assert.equal(created.status, 201);
  assert.equal(created.body.icon, "journal");
  const edit = (body: unknown) => call(api, `/api/habits/${created.body.id}`, {
    method: "PATCH",
    headers: { "content-type": "application/json" },
    body: JSON.stringify(body),
  });
  assert.equal((await edit({ title: "Write morning pages" })).body.icon, "journal");
  assert.equal((await edit({ icon: "invalid" })).status, 400);
  const listed = await call(api, "/api/habits");
  assert.equal(listed.body.find((habit: { id: string }) => habit.id === created.body.id).icon, "journal");
  assert.equal((await edit({ icon: null })).body.icon, null);
});

test("board updates reach collaborators for tasks, subtasks, and habits", { timeout: 5_000 }, async () => {
  const api = app();
  const day = "2026-12-15";
  async function register(username: string) {
    const result = await call(api, "/api/account", post("/api/account", {
      username, email: `${username}@example.com`, password: "longenough",
    }));
    assert.equal(result.status, 201);
    return result.body.token as string;
  }
  function auth(token: string) {
    return { authorization: `Bearer ${token}`, "x-tasko-client": "pwa" };
  }
  function write(token: string, body: unknown) {
    return {
      method: "POST",
      headers: { ...auth(token), "content-type": "application/json" },
      body: JSON.stringify(body),
    };
  }
  async function subscribe(token: string, pwa: boolean) {
    const response = await api.request("/api/board/updates", {
      headers: pwa ? auth(token) : { authorization: `Bearer ${token}` },
    });
    assert.equal(response.status, 200);
    assert.match(response.headers.get("content-type") ?? "", /^text\/event-stream/);
    return response.body!.getReader();
  }
  async function expectRefresh(reader: ReadableStreamDefaultReader<Uint8Array>) {
    const event = await reader.read();
    assert.equal(new TextDecoder().decode(event.value), "data: refresh\n\n");
  }
  function snapshot(token: string) {
    return call(api, `/api/board?today=${day}`, { headers: auth(token) }).then((result) => result.body);
  }
  const owner = await register("live_owner");
  const partner = await register("live_partner");
  const unrelated = await register("live_unrelated");
  const denied = await call(api, "/api/board/updates", { headers: auth("expired") });
  assert.equal(denied.status, 401);
  const group = (await call(api, "/api/projects", write(owner, { name: "Live chores" }))).body;
  const parent = (await call(api, "/api/tasks", write(owner, { title: "Wash dishes", projectId: group.id, dueOn: day }))).body;
  const child = (await call(api, "/api/tasks", write(owner, { title: "Empty the sink", parentId: parent.id }))).body;
  const habit = (await call(api, "/api/habits", write(owner, { title: "Water plants" }))).body;
  await call(api, `/api/projects/${group.id}/share`, write(owner, { username: "live_partner" }));
  await call(api, `/api/habits/${habit.id}/share`, write(owner, { username: "live_partner" }));
  const pwa = await subscribe(owner, true);
  const android = await subscribe(partner, false);
  const outsider = await subscribe(unrelated, true);
  try {
    await Promise.all([expectRefresh(pwa), expectRefresh(android), expectRefresh(outsider)]);
    assert.equal((await call(api, `/api/tasks/${child.id}/toggle`, write(partner, { done: true, today: day }))).status, 200);
    await Promise.all([expectRefresh(pwa), expectRefresh(android)]);
    const first = await snapshot(owner);
    assert.equal(first.open.find((task: { id: string }) => task.id === parent.id).subtasks[0].done, true);

    assert.equal((await call(api, `/api/tasks/${parent.id}/toggle`, write(owner, { done: true, today: day }))).status, 200);
    await Promise.all([expectRefresh(pwa), expectRefresh(android)]);
    const second = await snapshot(partner);
    assert.ok(second.done.some((task: { id: string }) => task.id === parent.id));
    assert.ok(!second.open.some((task: { id: string }) => task.id === parent.id));

    assert.equal((await call(api, `/api/habits/${habit.id}/done`, write(partner, { day }))).status, 200);
    await Promise.all([expectRefresh(pwa), expectRefresh(android)]);
    assert.equal((await snapshot(owner)).habits.find((item: { id: string }) => item.id === habit.id).doneToday, true);

    const leaked = await Promise.race([
      outsider.read().then(() => true),
      new Promise<false>((resolve) => setImmediate(() => resolve(false))),
    ]);
    assert.equal(leaked, false);
  } finally {
    await Promise.all([pwa.cancel(), android.cancel(), outsider.cancel()]);
  }
  assert.equal((await call(api, `/api/habits/${habit.id}/toggle`, write(owner, { day, done: false }))).status, 200);
  const reconnected = await subscribe(partner, false);
  try {
    await expectRefresh(reconnected);
    assert.equal((await snapshot(partner)).habits.find((item: { id: string }) => item.id === habit.id).doneToday, false);
  } finally {
    await reconnected.cancel();
  }
});

test("a task can be assigned and split into subtasks", async () => {
  const api = app();
  const ada = (await call(api, "/api/account", post("/api/account", { username: "ada2", email: "ada2@example.com", password: "longenough" }))).body;
  const beau = (await call(api, "/api/account", post("/api/account", { username: "beau2", email: "beau2@example.com", password: "longenough" }))).body;
  const asUser = (token: string, body: unknown) => ({
    method: "POST",
    headers: { "content-type": "application/json", authorization: `Bearer ${token}` },
    body: JSON.stringify(body),
  });
  const group = (await call(api, "/api/projects", asUser(ada.token, { name: "Home", kind: "task" }))).body;
  await call(api, `/api/projects/${group.id}/share`, asUser(ada.token, { username: "beau2" }));
  const task = (await call(api, "/api/tasks", asUser(ada.token, {
    id: "11111111-1111-4111-8111-111111111111",
    title: "Pack",
    projectId: group.id,
    assigneeId: beau.id,
  }))).body;
  assert.equal(task.assignee.username, "beau2");
  const again = await call(api, "/api/tasks", asUser(ada.token, { id: task.id, title: "Pack", projectId: group.id }));
  assert.equal(again.body.id, task.id);
  const child = await call(api, "/api/tasks", asUser(ada.token, { title: "Passport", parentId: task.id }));
  assert.equal(child.status, 201);
  assert.equal(child.body.title, "Passport");
  assert.notEqual(child.body.id, task.id);
  const listed = await call(api, "/api/tasks?status=open&when=any", { headers: { authorization: `Bearer ${ada.token}` } });
  assert.equal(listed.body.length, 1);
  assert.equal(listed.body[0].subtasks[0].title, "Passport");
  const beauList = await call(api, "/api/tasks?status=open&when=any", { headers: { authorization: `Bearer ${beau.token}` } });
  assert.equal(beauList.body[0].assignee.username, "beau2");
});

test("activity records done and notes, and hides private tasks from others", async () => {
  const api = app();
  const ada = (await call(api, "/api/account", post("/api/account", { username: "act_ada", email: "act_ada@example.com", password: "longenough" }))).body;
  const beau = (await call(api, "/api/account", post("/api/account", { username: "act_beau", email: "act_beau@example.com", password: "longenough" }))).body;
  const asUser = (token: string, body: unknown) => ({
    method: "POST",
    headers: { "content-type": "application/json", authorization: `Bearer ${token}` },
    body: JSON.stringify(body),
  });
  const group = (await call(api, "/api/projects", asUser(ada.token, { name: "Shared", kind: "task" }))).body;
  await call(api, `/api/projects/${group.id}/share`, asUser(ada.token, { username: "act_beau" }));
  const shared = (await call(api, "/api/tasks", asUser(ada.token, { title: "Shared chore", projectId: group.id, dueOn: "2026-12-14" }))).body;
  const privateTask = (await call(api, "/api/tasks", asUser(ada.token, { title: "Private note", dueOn: "2026-12-14" }))).body;
  const done = await call(api, `/api/tasks/${shared.id}/toggle`, asUser(ada.token, { done: true, today: "2026-12-14" }));
  assert.equal(done.status, 200);
  const note = await call(api, "/api/activity", asUser(beau.token, { taskId: shared.id, body: "  I can take this  " }));
  assert.equal(note.status, 201);
  assert.equal(note.body.kind, "note");
  assert.equal(note.body.body, "I can take this");
  assert.equal(note.body.taskId, shared.id);
  const hidden = await call(api, "/api/activity", asUser(beau.token, { taskId: privateTask.id, body: "secret" }));
  assert.equal(hidden.status, 404);
  const feed = await call(api, "/api/activity", { headers: { authorization: `Bearer ${beau.token}` } });
  assert.equal(feed.status, 200);
  assert.ok(feed.body.some((row: { kind: string; taskId: string }) => row.kind === "done" && row.taskId === shared.id));
  assert.ok(feed.body.some((row: { kind: string; body: string }) => row.kind === "note" && row.body === "I can take this"));
  assert.ok(feed.body.every((row: { taskId: string | null }) => row.taskId !== privateTask.id));
  const item = await call(api, `/api/activity/item?taskId=${shared.id}`, { headers: { authorization: `Bearer ${ada.token}` } });
  assert.equal(item.status, 200);
  assert.ok(item.body.length >= 2);
});

test("PWA sign-ins preserve the guest board and revoked sessions cannot fall back to it", async () => {
  const api = app();
  const guest = await call(api, "/api/tasks", post("/api/tasks", { title: "Guest task" }));
  assert.equal(guest.status, 201);
  const account = await call(api, "/api/account", post("/api/account", {
    username: "pwa_member",
    email: "pwa@example.com",
    password: "long-enough-pwa-test",
  }));
  assert.equal(account.status, 201);
  const headers = { "x-tasko-client": "pwa", authorization: `Bearer ${account.body.token}` };
  const tasks = "/api/tasks?status=open&when=any";
  assert.deepEqual((await call(api, tasks, { headers })).body, []);
  assert.equal((await call(api, tasks)).body[0].id, guest.body.id);
  assert.equal((await call(api, "/api/account/session", { method: "DELETE", headers })).status, 204);
  assert.equal((await call(api, tasks, { headers })).status, 401);
  assert.equal((await call(api, tasks)).body[0].id, guest.body.id);
});

test("group icons persist through edits, ordering, and nested task and habit responses", async () => {
  const api = app();
  for (const kind of ["task", "habit"]) {
    const group = (await call(api, "/api/projects", post("/api/projects", { name: `Icon ${kind}`, kind }))).body;
    const edit = (body: unknown) => call(api, `/api/projects/${group.id}`, { ...post("", body), method: "PATCH" });
    assert.equal(group.icon, null);
    assert.equal((await edit({ icon: "book" })).body.icon, "book");
    assert.equal((await edit({ name: `Renamed ${kind}`, color: "#31436F" })).body.icon, "book");
    assert.equal((await edit({ icon: "not-an-icon" })).status, 400);
    const path = kind === "task" ? "/api/tasks" : "/api/habits";
    const item = await call(api, path, post(path, { title: "Icon inheritance", projectId: group.id }));
    assert.equal(item.status, 201);
    assert.equal(item.body.project.icon, "book");
    const listed = await call(api, "/api/projects");
    assert.equal(listed.body.find((project: { id: string }) => project.id === group.id).icon, "book");
    const ordered = await call(api, "/api/projects/order", { ...post("", { kind, ids: [group.id] }), method: "PUT" });
    assert.equal(ordered.body[0].icon, "book");
    const items = await call(api, path);
    assert.equal(items.body.find((entry: { id: string }) => entry.id === item.body.id).project.icon, "book");
    assert.equal((await edit({ icon: null })).body.icon, null);
    assert.equal((await call(api, path)).body.find((entry: { id: string }) => entry.id === item.body.id).project.icon, null);
  }
});

test("shared group icons are visible to members but only the owner can change them", async () => {
  const api = app();
  async function register(username: string) {
    return (await call(api, "/api/account", post("", { username, email: `${username}@example.com`, password: "longenough" }))).body.token as string;
  }
  const owner = await register("group_icons_owner");
  const member = await register("group_icons_member");
  const write = (token: string, body: unknown, method = "POST") => ({ ...post("", body), method, headers: { authorization: `Bearer ${token}`, "content-type": "application/json" } });
  const group = (await call(api, "/api/projects", write(owner, { name: "Household", icon: "home" }))).body;
  assert.equal(group.icon, "home");
  assert.equal((await call(api, `/api/projects/${group.id}/share`, write(owner, { username: "group_icons_member" }))).status, 200);
  const visible = await call(api, "/api/projects", { headers: { authorization: `Bearer ${member}` } });
  assert.equal(visible.body[0].icon, "home");
  assert.equal(visible.body[0].mine, false);
  assert.equal((await call(api, `/api/projects/${group.id}`, write(member, { icon: "work", name: "Changed" }, "PATCH"))).status, 404);
  assert.equal((await call(api, `/api/projects/${group.id}`, write(owner, { color: "#31436F" }, "PATCH"))).body.icon, "home");
  assert.equal((await call(api, "/api/projects", write(owner, { name: "Invalid", icon: "invalid" }))).status, 400);
});

test("progress counts personal activity, computes real streaks and preserves archived history", async () => {
  const api = app();
  const today = new Date().toISOString().slice(0, 10);
  const day = (offset: number) => new Date(Date.parse(`${today}T12:00:00Z`) + offset * 86400000).toISOString().slice(0, 10);
  const register = async (username: string) => (await call(api, "/api/account", post("", { username, email: `${username}@example.com`, password: "longenough" }))).body.token as string;
  const owner = await register("progress_owner"), partner = await register("progress_partner");
  const write = (token: string, body: unknown, method = "POST") => ({ ...post("", body), method, headers: { authorization: `Bearer ${token}`, "content-type": "application/json" } });
  const group = (await call(api, "/api/projects", write(owner, { name: "Together", kind: "task" }))).body;
  await call(api, `/api/projects/${group.id}/share`, write(owner, { username: "progress_partner" }));
  const task = (await call(api, "/api/tasks", write(owner, { title: "Check together", projectId: group.id, doneWhen: "everyone" }))).body;
  const toggled = await call(api, `/api/tasks/${task.id}/toggle`, write(owner, { done: true, today }));
  assert.equal(toggled.body.done, false);
  const stats = (token: string, period = "week") => call(api, `/api/stats?today=${today}&period=${period}`, { headers: { authorization: `Bearer ${token}` } });
  assert.equal((await stats(owner)).body.days.at(-1).count, 1);
  assert.equal((await stats(partner)).body.days.at(-1).count, 0);
  const habit = (await call(api, "/api/habits", write(owner, { title: "Daily personal streak", repeat: "daily", doneWhen: "everyone" }))).body;
  await call(api, `/api/habits/${habit.id}/share`, write(owner, { username: "progress_partner" }));
  for (const offset of [-100, -1, 0, 1]) await call(api, `/api/habits/${habit.id}/toggle`, write(owner, { day: day(offset), done: true }));
  const current = (await stats(owner)).body.habits.find((entry: { id: string }) => entry.id === habit.id);
  assert.equal(current.streak, 2);
  assert.equal(current.best, 2);
  assert.equal(current.total, 3);
  assert.equal(current.days.includes(day(1)), false);
  assert.equal((await stats(partner)).body.habits[0].total, 0);
  await call(api, `/api/habits/${habit.id}`, write(owner, { archived: true }, "PATCH"));
  const history = await stats(owner, "all");
  assert.equal(history.body.period, "all");
  assert.equal(history.body.days[0].day, day(-100));
  assert.equal(history.body.habits[0].archived, true);
  assert.equal(history.body.habits[0].days.includes(day(-100)), true);
  assert.equal((await stats(owner, "invalid")).status, 400);
});

test("twice-daily habits persist partial check-ins and count only complete days", async () => {
  const db = openDatabase(":memory:");
  const api = createApp(db);
  const date = "2026-12-11";
  const created = await call(api, "/api/habits", post("", { title: "Brush teeth", repeat: "daily:2" }));
  assert.equal(created.status, 201);
  const id = created.body.id;
  const path = `/api/habits/${id}/toggle`;
  const check = async (extra = {}) => (await call(api, path, post(path, { day: date, ...extra }))).body;
  const first = await check();
  assert.equal(first.countToday, 1);
  assert.equal(first.doneToday, false);
  assert.equal(first.streak, 0);
  assert.equal(first.total, 0);
  assert.equal(db.prepare("SELECT count FROM habit_marks WHERE habit_id = ?").get(id)?.count, 1);
  assert.equal((await call(api, `/api/habits?today=${date}&status=open`)).body.some((habit: { id: string }) => habit.id === id), true);
  assert.deepEqual((await call(api, `/api/habits/${id}/marks`)).body, { days: [], counts: { [date]: 1 } });
  assert.equal((await call(api, `/api/stats?today=${date}`)).body.habits[0].total, 0);
  const second = await check();
  assert.equal(second.countToday, 2);
  assert.equal(second.doneToday, true);
  assert.equal(second.checkedByMe, true);
  assert.equal(second.streak, 1);
  assert.equal(second.total, 1);
  assert.deepEqual((await call(api, `/api/habits/${id}/marks`)).body.days, [date]);
  assert.equal((await call(api, `/api/stats?today=${date}`)).body.habits[0].total, 1);
  assert.equal((await call(api, `/api/habits?today=2026-12-12&status=open`)).body[0].countToday, 0);
  assert.equal((await call(api, path, post(path, { day: date, count: 3 }))).status, 400);
  assert.equal((await call(api, path, post(path, { day: date, count: 0.5 }))).status, 400);
  const cleared = await check();
  assert.equal(cleared.countToday, 0);
  assert.equal(cleared.doneToday, false);
  assert.equal(cleared.total, 0);
  // An explicit count makes Undo and retries restore the exact progress.
  assert.equal((await check({ count: 1 })).countToday, 1);
  assert.equal((await check({ count: 1 })).countToday, 1);
  assert.equal((await check({ done: true })).countToday, 2);
  assert.equal((await check({ done: false })).countToday, 0);
});

test("twice-daily history survives export and import, including partial days", async () => {
  const api = app();
  const habit = (await call(api, "/api/habits", post("", { title: "Brush teeth", repeat: "daily:2" }))).body;
  await call(api, `/api/habits/${habit.id}/toggle`, post("", { day: "2026-12-10", count: 2 }));
  await call(api, `/api/habits/${habit.id}/toggle`, post("", { day: "2026-12-11", count: 1 }));
  const exported = (await call(api, "/api/export")).body;
  const restored = app();
  assert.equal((await call(restored, "/api/import", post("", exported))).status, 200);
  assert.deepEqual((await call(restored, `/api/habits/${habit.id}/marks`)).body, {
    days: ["2026-12-10"], counts: { "2026-12-10": 2, "2026-12-11": 1 },
  });
});

test("task projects keep existing groups and milestones track placement and progress", async () => {
  const api = app();
  const today = "2026-12-11";
  const project = (await call(api, "/api/projects", post("", { name: "Kitchen" }))).body;
  const habitGroup = (await call(api, "/api/projects", post("", { name: "Kitchen", kind: "habit" }))).body;
  assert.equal(project.kind, "task");
  assert.equal((await call(api, `/api/projects/${habitGroup.id}/milestones`, post("", { name: "Nope" }))).status, 404);

  const blockedHabit = await call(api, `/api/projects/${habitGroup.id}/milestones?today=${today}`);
  assert.equal(blockedHabit.status, 404);

  const prep = (await call(api, `/api/projects/${project.id}/milestones`, post("", { name: "Prep", dueOn: "2026-12-01" }))).body;
  const finish = (await call(api, `/api/projects/${project.id}/milestones`, post("", { name: "Finish" }))).body;
  assert.equal(prep.dueOn, "2026-12-01");
  assert.equal(prep.complete, false);
  assert.equal(prep.current, true);
  assert.equal(prep.behind, true);
  assert.equal(finish.current, false);

  const listed = (await call(api, `/api/projects/${project.id}/milestones?today=${today}`)).body;
  assert.deepEqual(listed.map((item: { id: string }) => item.id), [prep.id, finish.id]);

  const loose = (await call(api, "/api/tasks", post("", { title: "Buy tiles", projectId: project.id }))).body;
  assert.equal(loose.project.id, project.id);
  assert.equal(loose.milestone, null);

  const placed = (await call(api, "/api/tasks", post("", { title: "Measure", milestoneId: prep.id }))).body;
  assert.equal(placed.project.id, project.id);
  assert.equal(placed.milestone.id, prep.id);

  const child = (await call(api, "/api/tasks", post("", { title: "Tape", parentId: placed.id }))).body;
  assert.equal(child.project.id, project.id);
  assert.equal(child.milestone.id, prep.id);

  const moved = (await call(api, `/api/tasks/${placed.id}`, {
    method: "PATCH",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ projectId: null }),
  })).body;
  assert.equal(moved.project, null);
  assert.equal(moved.milestone, null);
  const childAfter = (await call(api, `/api/board?today=${today}`)).body.open
    .concat((await call(api, `/api/board?today=${today}`)).body.done)
    .find((item: { id: string }) => item.id === placed.id);
  assert.equal(childAfter.subtasks[0].milestone, null);

  const again = (await call(api, `/api/tasks/${placed.id}`, {
    method: "PATCH",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ milestoneId: prep.id }),
  })).body;
  assert.equal(again.project.id, project.id);
  assert.equal(again.milestone.id, prep.id);

  await call(api, `/api/tasks/${placed.id}/toggle`, post("", { done: true, today }));
  const afterDone = (await call(api, `/api/projects/${project.id}/milestones?today=${today}`)).body;
  assert.equal(afterDone[0].complete, true);
  assert.equal(afterDone[0].behind, false);
  assert.equal(afterDone[1].current, true);

  const board = (await call(api, `/api/board?today=${today}`)).body;
  assert.equal(board.milestones.length, 2);
  assert.equal(board.open.find((item: { id: string }) => item.id === loose.id).milestone, null);

  const ordered = await call(api, `/api/projects/${project.id}/milestones/order`, {
    method: "PUT",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ ids: [finish.id, prep.id] }),
  });
  assert.deepEqual(ordered.body.map((item: { id: string }) => item.id), [finish.id, prep.id]);

  assert.equal((await call(api, `/api/milestones/${finish.id}`, { method: "DELETE" })).status, 204);
  const leftover = (await call(api, `/api/tasks?today=${today}&status=open&when=any`)).body.find((item: { id: string }) => item.id === loose.id);
  assert.equal(leftover.project.id, project.id);

  await call(api, `/api/projects/${project.id}`, { method: "DELETE" });
  const inbox = (await call(api, `/api/tasks?today=${today}&status=done&when=any`)).body.find((item: { id: string }) => item.id === placed.id);
  assert.equal(inbox.project, null);
  assert.equal(inbox.milestone, null);
  assert.equal((await call(api, `/api/milestones?today=${today}`)).body.length, 0);
});

test("twice-daily shared habits require both check-ins from every participant", async () => {
  const api = app();
  const register = async (username: string) => (await call(api, "/api/account", post("", { username, email: `${username}@example.com`, password: "longenough" }))).body.token as string;
  const owner = await register("brush_owner"), partner = await register("brush_partner");
  const write = (token: string, body: object): RequestInit => ({ ...post("", body), headers: { "content-type": "application/json", authorization: `Bearer ${token}` } });
  const habit = (await call(api, "/api/habits", write(owner, { title: "Brush teeth", repeat: "daily:2", doneWhen: "everyone" }))).body;
  await call(api, `/api/habits/${habit.id}/share`, write(owner, { username: "brush_partner" }));
  const toggle = (token: string, count: number) => call(api, `/api/habits/${habit.id}/toggle`, write(token, { day: "2026-12-11", count }));
  assert.equal((await toggle(owner, 1)).body.checkedByMe, false);
  assert.equal((await toggle(owner, 2)).body.doneToday, false);
  const partialPartner = (await toggle(partner, 1)).body;
  assert.equal(partialPartner.doneToday, false);
  assert.equal(partialPartner.partners[0].doneToday, true);
  assert.equal((await toggle(partner, 2)).body.doneToday, true);
  assert.equal((await toggle(owner, 0)).body.doneToday, false);
});

test("Day overrides leave the recurring schedule intact and board counts include partial days", async () => {
  const api = app();
  const day = "2026-12-29";
  const habit = (await call(api, "/api/habits", post("", { title: "Walk", repeat: "daily:2", remindAt: "08:00" }))).body;
  const save = (time: string | null) => call(api, "/api/day-time", { ...post("", { kind: "habit", id: habit.id, day, time }), method: "PUT" });
  const board = async () => (await call(api, "/api/board?today=2026-12-30")).body.habits[0];
  assert.equal((await save("25:00")).status, 400);
  assert.equal((await save("13:15")).status, 200);
  await call(api, `/api/habits/${habit.id}/toggle`, post("", { day, count: 1 }));
  const row = await board();
  assert.deepEqual(row.calendarCounts, { [day]: 1 });
  assert.deepEqual(row.dayTimes, { [day]: "13:15" });
  assert.equal(row.remindAt, "08:00");
  assert.equal(row.countToday, 0);
  assert.equal((await save(null)).status, 200);
  assert.equal((await board()).dayTimes, undefined);
});

test("Day times for shared habits are personal", async () => {
  const api = app();
  const account = async (username: string) => (await call(api, "/api/account", post("", { username, email: username + "@example.org", password: "longenough" }))).body.token;
  const owner = await account("tester_one");
  const partner = await account("tester_two");
  const headers = (token: string) => ({ authorization: `Bearer ${token}`, "content-type": "application/json" });
  const habit = (await call(api, "/api/habits", { ...post("", { title: "Read", repeat: "daily", doneWhen: "each" }), headers: headers(owner) })).body;
  const day = "2026-12-30";
  const setTime = () => call(api, "/api/day-time", { ...post("", { kind: "habit", id: habit.id, day, time: "11:00" }), method: "PUT", headers: headers(partner) });
  assert.equal((await setTime()).status, 404);
  await call(api, `/api/habits/${habit.id}/share`, { ...post("", { username: "tester_two" }), headers: headers(owner) });
  assert.equal((await setTime()).status, 200);
  await call(api, `/api/habits/${habit.id}/toggle`, { ...post("", { day }), headers: headers(partner) });
  const board = async (token: string) => (await call(api, `/api/board?today=${day}`, { headers: headers(token) })).body.habits[0];
  assert.deepEqual((await board(partner)).dayTimes, { [day]: "11:00" });
  assert.equal((await board(owner)).dayTimes, undefined);
  assert.deepEqual((await board(owner)).calendarCounts, {});
});

test("An untimed task can get a reminder on its due date and Undo clears it", async () => {
  const api = app();
  const day = "2026-12-30";
  const task = (await call(api, "/api/tasks", post("", { title: "Read", dueOn: day }))).body;
  const save = (date: string, time: string | null) => call(api, "/api/day-time", {
    ...post("", { kind: "task", id: task.id, day: date, time }), method: "PUT",
  });
  const read = async () => (await call(api, "/api/board?today=" + day)).body.open[0];
  assert.equal((await save("2026-12-31", "09:00")).status, 409);
  assert.equal((await save(day, "09:00")).status, 200);
  const moved = await read();
  assert.deepEqual(moved.dayTimes, { [day]: "09:00" });
  assert.equal(moved.remindAt, null);
  assert.equal((await save(day, null)).status, 200);
  assert.equal((await read()).dayTimes, undefined);
});

test("Week rings combine historical check-ins with tasks due on that date", async () => {
  const api = app();
  const day = "2026-12-29";
  const today = "2026-12-30";
  const habit = (await call(api, "/api/habits", post("", { title: "Walk", repeat: "daily:2" }))).body;
  await call(api, `/api/habits/${habit.id}/toggle`, post("", { day, count: 1 }));
  const task = (await call(api, "/api/tasks", post("", { title: "Read", dueOn: day }))).body;
  await call(api, "/api/tasks", post("", { title: "No date" }));
  const progress = async () => {
    const board = (await call(api, "/api/board?today=" + today)).body;
    return dateProgress(day, today, [...board.open, ...board.done, ...board.deferred], board.habits);
  };
  assert.deepEqual(await progress(), { earned: 0.5, total: 2, overdue: true, known: true });
  await call(api, `/api/tasks/${task.id}/toggle`, post("", { done: true, today }));
  await call(api, `/api/habits/${habit.id}/toggle`, post("", { day, count: 2 }));
  assert.deepEqual(await progress(), { earned: 2, total: 2, overdue: false, known: true });
});
