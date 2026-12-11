import assert from "node:assert/strict";
import test from "node:test";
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
