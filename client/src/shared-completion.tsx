import { useState } from "react";
import type { Habit, Task } from "./api";
import { Disclosure } from "./motion";

type Entry = Task | Habit;

function completed(item: Entry): boolean {
  return "done" in item ? item.done : item.doneToday;
}

export function isChecked(item: Entry): boolean {
  return item.doneWhen === "everyone" || item.doneWhen === "each" ? item.checkedByMe ?? completed(item) : completed(item);
}

export function completionAfterCheck(item: Entry, checkedByMe: boolean) {
  const partners = item.partners?.map((person) =>
    (!item.doneWhen || item.doneWhen === "anyone") && !checkedByMe ? { ...person, doneToday: false } : person,
  );
  const done = checkedByMe && (item.doneWhen !== "everyone" || (partners ?? []).every((person) => person.doneToday));
  return { checkedByMe, partners, done };
}

function checkSummary(item: Entry) {
  const partners = item.partners ?? [];
  const self = item.checkedByMe ?? (
    item.doneWhen === "each" ||
    (item.doneWhen === "everyone" ? completed(item) : !completed(item) || partners.every((person) => !person.doneToday))
      ? completed(item)
      : null
  );
  const checked = partners.filter((person) => person.doneToday).length + Number(self === true);
  const people = partners.length + Number(self !== null);
  return { partners, self, checked, people, label: `${checked}/${people}${self === null ? " partners" : ""} checked` };
}

function CheckAvatar({ name, checked }: { name: string; checked: boolean | null }) {
  return <span className="check-avatar" data-checked={checked || undefined} aria-hidden="true">{[...name].find((char) => /\p{L}|\p{N}/u.test(char))?.toUpperCase() ?? "?"}{checked && <i>✓</i>}</span>;
}

export function SharedBadge({ item }: { item: Entry }) {
  if (!item.partners?.length) return null;
  const { partners, self, label } = checkSummary(item);
  return (
    <span className="shared-badge">
      <CheckAvatar name="You" checked={self} />
      {partners.slice(0, 2).map((person) => <CheckAvatar key={person.id} name={person.name} checked={person.doneToday} />)}
      {partners.length > 2 && <span aria-hidden="true">+{partners.length - 2}</span>}
      <span>{item.doneWhen !== "everyone" && item.doneWhen !== "each" && completed(item) ? "Group done" : label}</span>
    </span>
  );
}

export function SharedPanel({ item }: { item: Entry }) {
  const [expanded, setExpanded] = useState(false);
  const [limit, setLimit] = useState(8);
  if (!item.partners?.length) return null;
  const { partners, self, checked, people, label } = checkSummary(item);
  const roster = [{ id: "", name: "You", username: "", doneToday: self }, ...partners.slice().sort((a, b) => a.name.localeCompare(b.name))];
  const anyone = item.doneWhen !== "everyone" && item.doneWhen !== "each";
  return (
    <section className="shared-panel" aria-label="Shared progress">
      <div className="shared-panel-heading">
        <strong>Shared progress</strong>
        <span>{anyone && completed(item) ? `Group done · ${label}` : label}</span>
      </div>
      <progress aria-label="Shared progress" max={anyone ? 1 : people} value={anyone ? Number(completed(item)) : checked} />
      <p>{item.doneWhen === "each" ? "Each person tracks their own progress" : item.doneWhen === "everyone" ? "Everyone checks in" : "One check completes it for the group"}</p>
      <button type="button" className="text-btn" aria-expanded={expanded} onClick={() => { if (!expanded) setLimit(8); setExpanded(!expanded); }}>
        {expanded ? "Hide people" : `Show people (${roster.length})`}
      </button>
      <Disclosure open={expanded}>
        <ul className="shared-people">
          {roster.slice(0, limit).map((person) => (
            <li key={person.id}>
              <CheckAvatar name={person.name} checked={person.doneToday} />
              <span>{person.name}{person.username && <small>@{person.username}</small>}</span>
              <span>{person.doneToday === null ? "Unknown" : person.doneToday ? "Checked" : "Pending"}</span>
            </li>
          ))}
        </ul>
        {limit < roster.length && (
          <button className="text-btn" type="button" onClick={() => setLimit(limit + 8)}>Show {Math.min(8, roster.length - limit)} more</button>
        )}
      </Disclosure>
    </section>
  );
}
