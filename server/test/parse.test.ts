import assert from "node:assert/strict";
import test from "node:test";
import { parse } from "../../shared/parse.ts";
import { nextAfter, occursOn, onOrAfter, repeatLabel } from "../../shared/schedule.ts";

const today = "2026-12-11";

test("everyday language becomes a daily habit", () => {
  const draft = parse("shower everyday", { today, prefer: "task" });
  assert.equal(draft.title, "shower");
  assert.equal(draft.kind, "habit");
  assert.equal(draft.repeat, "daily");
  assert.equal(draft.priority, 0);
  assert.equal(draft.dueOn, null);
});

test("a sentence can carry a date, a priority, and a group", () => {
  const draft = parse("call dentist tomorrow high in Work", { today, groups: ["Work", "Home"], prefer: "auto" });
  assert.equal(draft.title, "call dentist");
  assert.equal(draft.dueOn, "2026-12-12");
  assert.equal(draft.priority, 3);
  assert.equal(draft.group, "Work");
  assert.equal(draft.kind, "task");
});

test("priority words stay in the title when they describe it", () => {
  const draft = parse("high five tomorrow", { today });
  assert.equal(draft.title, "high five");
  assert.equal(draft.priority, 0);
  assert.equal(draft.dueOn, "2026-12-12");
});

test("specific days become a habit schedule", () => {
  const draft = parse("gym every monday and wednesday", { today, prefer: "task" });
  assert.equal(draft.title, "gym");
  assert.equal(draft.kind, "habit");
  assert.equal(draft.repeat, "days:1,3");
  assert.equal(occursOn(draft.repeat, "2026-12-14"), true);
  assert.equal(occursOn(draft.repeat, "2026-12-15"), false);
});

test("monthly language stays a repeating task", () => {
  const draft = parse("pay rent every month", { today, prefer: "auto" });
  assert.equal(draft.title, "pay rent");
  assert.equal(draft.kind, "task");
  assert.equal(draft.repeat, "monthly:11");
  assert.equal(onOrAfter(draft.repeat!, today), today);
  assert.equal(nextAfter(draft.repeat!, today), "2027-01-11");
});

test("a colon starts the description", () => {
  const draft = parse("email Sam: send the file", { today });
  assert.equal(draft.title, "email Sam");
  assert.equal(draft.notes, "send the file");
});

test("dates roll forward and weekdays land on the coming day", () => {
  assert.equal(parse("dentist friday", { today }).dueOn, today);
  assert.equal(parse("dentist monday", { today }).dueOn, "2026-12-14");
  assert.equal(parse("dentist next friday", { today }).dueOn, "2026-12-18");
  assert.equal(parse("file May 5", { today }).dueOn, "2027-05-05");
  assert.equal(parse("party Dec 20", { today }).dueOn, "2026-12-20");
  assert.equal(parse("cards 12/24", { today }).dueOn, "2026-12-24");
  assert.equal(parse("rent on the 1st", { today }).dueOn, "2027-01-01");
});

test("habits are the default only from the habits list", () => {
  assert.equal(parse("stretch", { today, prefer: "habit" }).kind, "habit");
  assert.equal(parse("stretch", { today, prefer: "auto" }).kind, "task");
});

test("a written time becomes the reminder", () => {
  const call = parse("call mom at 3pm tomorrow", { today });
  assert.equal(call.title, "call mom");
  assert.equal(call.dueOn, "2026-12-12");
  assert.equal(call.remindAt, "15:00");
  assert.equal(call.remindEarly, 0);
  const stretch = parse("stretch at 7:30 15 min early", { today, prefer: "habit" });
  assert.equal(stretch.title, "stretch");
  assert.equal(stretch.kind, "habit");
  assert.equal(stretch.remindAt, "07:30");
  assert.equal(stretch.remindEarly, 15);
  assert.equal(parse("lunch at noon", { today }).remindAt, "12:00");
  assert.equal(parse("meds at midnight", { today }).remindAt, "00:00");
  assert.equal(parse("meet at 15:00", { today }).remindAt, "15:00");
  assert.equal(parse("call at 9am an hour early", { today }).remindEarly, 60);
  assert.equal(parse("call at 9am a day early", { today }).remindEarly, 1440);
  const plain = parse("arrive 15 min early", { today });
  assert.equal(plain.title, "arrive 15 min early");
  assert.equal(plain.remindAt, null);
});

test("repeat labels stay short", () => {
  assert.equal(repeatLabel("daily"), "Every day");
  assert.equal(repeatLabel("days:1"), "Every Monday");
  assert.equal(repeatLabel("days:1,3"), "Every Mon and Wed");
  assert.equal(repeatLabel("weekdays"), "Weekdays");
  assert.equal(repeatLabel("every:2:week:2026-12-12"), "Every 2 weeks");
  assert.equal(repeatLabel("every:1:year:2026-12-12"), "Every year");
});

test("a counted interval repeats from its start date", () => {
  const draft = parse("oil change every 6 months", { today, prefer: "auto" });
  assert.equal(draft.title, "oil change");
  assert.equal(draft.kind, "task");
  assert.equal(draft.repeat, "every:6:month:2026-12-11");
  const habit = parse("stretch every other day", { today, prefer: "habit" });
  assert.equal(habit.title, "stretch");
  assert.equal(habit.kind, "habit");
  assert.equal(habit.repeat, "every:2:day:2026-12-11");
  assert.equal(occursOn("every:2:day:2026-12-12", "2026-12-12"), true);
  assert.equal(occursOn("every:2:day:2026-12-12", "2026-12-13"), false);
  assert.equal(occursOn("every:2:day:2026-12-12", "2026-12-14"), true);
  assert.equal(occursOn("every:2:day:2026-12-12", "2026-12-11"), false);
  assert.equal(nextAfter("every:2:week:2026-12-12", "2026-12-12"), "2026-12-26");
  assert.equal(occursOn("every:2:week:2026-12-12", "2026-12-19"), false);
  assert.equal(occursOn("every:2:month:2026-01-31", "2026-01-31"), true);
  assert.equal(occursOn("every:2:month:2026-01-31", "2026-02-28"), false);
  assert.equal(occursOn("every:2:month:2026-01-31", "2026-03-31"), true);
  assert.equal(nextAfter("every:2:month:2026-01-31", "2026-02-10"), "2026-03-31");
  assert.equal(occursOn("every:1:year:2024-02-29", "2025-02-28"), true);
  assert.equal(occursOn("every:1:year:2024-02-29", "2028-02-29"), true);
  assert.equal(nextAfter("every:1:year:2024-02-29", "2024-02-29"), "2025-02-28");
  assert.equal(parse("gym every 0 days", { today }).repeat, null);
});

test("twice a day becomes a daily habit with two check-ins", () => {
  for (const phrase of ["twice a day", "twice daily", "2 times per day"]) {
    const draft = parse(`brush teeth ${phrase}`, { today, prefer: "task" });
    assert.equal(draft.title, "brush teeth");
    assert.equal(draft.kind, "habit");
    assert.equal(draft.repeat, "daily:2");
    assert.equal(repeatLabel(draft.repeat), "Twice a day");
    assert.equal(occursOn(draft.repeat, "2026-12-12"), true);
    assert.equal(nextAfter(draft.repeat!, today), "2026-12-12");
  }
});
