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
  assert.equal(project.name, "Home");

  const errand = (
    await call(api, "/api/categories", post("/api/categories", { name: "Errand", color: "#1d4ed8" }))
  ).body;
  assert.equal(errand.color, "#1D4ED8");

  const missing = await call(api, "/api/tasks", post("/api/tasks", { title: "Buy milk" }));
  assert.equal(missing.status, 400);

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
    ["Call dentist", "Buy milk", "Someday"],
  );

  const dueToday = await call(api, `/api/tasks?today=${today}&status=open&when=today&projectId=${project.id}`);
  assert.equal(dueToday.body.length, 1);
  assert.equal(dueToday.body[0].category.name, "Errand");

  const overdue = await call(api, `/api/tasks?today=${today}&status=open&when=overdue`);
  assert.equal(overdue.body.length, 1);
  assert.equal(overdue.body[0].id, late.id);

  const walk = (await call(api, "/api/habits", post("/api/habits", { title: "Walk" }))).body;
  const stretch = (
    await call(api, "/api/habits", post("/api/habits", { title: "Stretch", projectId: project.id, categoryId: errand.id }))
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

  const removed = await call(api, `/api/projects/${project.id}`, { method: "DELETE" });
  assert.equal(removed.status, 204);
  const remaining = await call(api, `/api/tasks?today=${today}&status=open`);
  assert.deepEqual(
    remaining.body.map((task: { title: string }) => task.title),
    ["Call dentist"],
  );
  const habit = await call(api, `/api/habits?today=${today}&status=open`);
  assert.equal(habit.body.find((item: { id: string }) => item.id === stretch.id).project, null);
});
