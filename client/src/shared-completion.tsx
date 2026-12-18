import { useEffect, useState } from "react";
import { api, type Habit, type Partner, type Task } from "./api";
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

export function sharedCardProgress(item: Entry) {
  const { self, partners } = checkSummary(item);
  if (partners.length === 0) return null;
  const checks = partners.map((person) => person.doneToday);
  if (self !== null) checks.unshift(self);
  const waiting = partners.filter((person) => !person.doneToday).map((person) => person.name);
  if (waiting.length === 0 && self === true) return { checks, label: "Everyone checked in" };
  if ((!item.doneWhen || item.doneWhen === "anyone") && completed(item)) return { checks, label: "Group done" };
  if (waiting.length === 0) return { checks, label: self === false ? "Your turn" : "Partners checked in" };
  if (self === false) waiting.unshift("you");
  const remaining = waiting.length - 2;
  return { checks, label: `Waiting for ${waiting.slice(0, 2).join(", ")}${remaining > 0 ? ` +${remaining}` : ""}` };
}

function CheckAvatar({ name, checked, habitId, partnerId }: {
  name: string; checked: boolean | null; habitId?: string; partnerId?: string;
}) {
  const [photo, setPhoto] = useState<string | null>(null);
  useEffect(() => {
    if (!habitId || !partnerId) return;
    const controller = new AbortController();
    void api.habitPartnerAvatar(habitId, partnerId, controller.signal).then(({ avatar }) => {
      if (!controller.signal.aborted) setPhoto(avatar);
    }).catch(() => {});
    return () => controller.abort();
  }, [habitId, partnerId]);
  const letter = [...name].find((char) => /\p{L}|\p{N}/u.test(char))?.toUpperCase() ?? "?";
  return (
    <span className="check-avatar" data-checked={checked || undefined} aria-hidden="true">
      {partnerId && photo ? <img src={photo} alt="" decoding="async" onError={() => setPhoto(null)} /> : letter}
      {checked && <i>✓</i>}
    </span>
  );
}

export function HabitPartnerAvatars({ habit }: { habit: Habit }) {
  const partners = habit.partners ?? [];
  if (!partners.length) return null;
  const shown = partners.slice(0, 3);
  const remaining = partners.length - shown.length;
  const label = (partner: Partner) => `${partner.name}: ${partner.doneToday ? "checked in" : "pending"}`;
  const summary = shown.map(label);
  if (remaining > 0) {
    const checked = partners.slice(shown.length).filter((partner) => partner.doneToday).length;
    summary.push(`${remaining} more, ${checked} checked in`);
  }
  return (
    <span className="habit-partners" role="img" aria-label={summary.join(". ")}>
      {shown.map((partner) => (
        <span key={partner.id} title={label(partner)}>
          <CheckAvatar name={partner.name} checked={partner.doneToday} habitId={habit.id} partnerId={partner.hasAvatar ? partner.id : undefined} />
        </span>
      ))}
      {remaining > 0 && <span className="check-avatar" aria-hidden="true">+{remaining}</span>}
    </span>
  );
}

export function TaskPartnerAvatars({ task }: { task: Task }) {
  const partners = task.partners ?? [];
  if (!partners.length) return null;
  const shown = partners.slice(0, 2);
  return <span className="habit-card-details"><span className="habit-partners" role="img" aria-label={partners.map((person) => `${person.name}: ${person.doneToday ? "checked in" : "pending"}`).join(". ")}>
    {shown.map((person) => <CheckAvatar key={person.id} name={person.name} checked={person.doneToday} />)}
    {partners.length > shown.length && <span className="check-avatar" aria-hidden="true">+{partners.length - shown.length}</span>}
  </span></span>;
}

export function SharedPanel({ item, onRemove, pendingRemoval }: { item: Entry; onRemove?: (id: string) => void; pendingRemoval?: boolean }) {
  const [expanded, setExpanded] = useState("doneToday" in item);
  const [limit, setLimit] = useState(8);
  if (!item.partners?.length) return null;
  const { partners, self, checked, people, label } = checkSummary(item);
  const roster = [{ id: "", name: "You", username: "", doneToday: self, viaGroup: false, removable: false, streak: "streak" in item ? item.streak : 0, hasAvatar: false }, ...partners.slice().sort((a, b) => a.name.localeCompare(b.name))];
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
              <CheckAvatar name={person.name} checked={person.doneToday} habitId={"doneToday" in item ? item.id : undefined}
                partnerId={person.hasAvatar ? person.id : undefined} />
              <span>{person.name}{person.username && <small>
                @{person.username}{person.viaGroup && ` · Via ${item.project?.name ?? "group"}`}
                {person.streak > 0 && ` · ${person.streak} day streak`}
              </small>}</span>
              <span>{person.doneToday === null ? "Unknown" : person.doneToday ? "Checked" : "Pending"}</span>
              {onRemove && person.removable && (
                <button type="button" className="text-btn" aria-label={`Remove ${person.name} from this habit`}
                  disabled={pendingRemoval} onClick={() => onRemove(person.id)}>Remove</button>
              )}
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
