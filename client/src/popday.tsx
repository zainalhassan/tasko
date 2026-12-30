import { useState, useEffect, useRef } from "react";
import { createRoot } from "react-dom/client";
import "@fontsource/dm-sans/500.css";
import "@fontsource/dm-sans/700.css";
import "./popday.css";

const hobbies = [
  "Movies",
  "Reading",
  "Music",
  "Gaming",
  "Photography",
  "Awards",
];
const colors = [
  "#3543df",
  "#ffcb51",
  "#ffa8cb",
  "#603acc",
  "#006856",
  "#a31c40",
];
const icons = ["🍿", "📚", "🎧", "🎮", "📸", "🏆"];
const days = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
type Session = { title: string; h: number; day: number; min: number };
const seed: Session[] = [
  { title: "The Midnight Library", h: 1, day: 6, min: 30 },
  { title: "Discovery", h: 2, day: 6, min: 20 },
  { title: "Past Lives", h: 0, day: 5, min: 105 },
  { title: "The Creative Act", h: 1, day: 4, min: 20 },
  { title: "Hades", h: 3, day: 4, min: 60 },
  { title: "Street photography", h: 4, day: 3, min: 25 },
  { title: "In Rainbows", h: 2, day: 2, min: 45 },
  { title: "The Grand Budapest Hotel", h: 0, day: 1, min: 90 },
  { title: "Stardew Valley", h: 3, day: 0, min: 60 },
];
const key = "popday.preview.v1";
function read() {
  try {
    const data = JSON.parse(localStorage.getItem(key) || "null");
    if (
      Array.isArray(data) &&
      data.every(
        (s) =>
          typeof s.title === "string" &&
          hobbies.slice(0, 5)[s.h] &&
          days[s.day] &&
          Number.isInteger(s.min) &&
          s.min > 0,
      )
    )
      return data as Session[];
  } catch {}
  return seed;
}
function time(n: number) {
  return n < 60 ? n + "m" : Math.floor(n / 60) + "h " + (n % 60) + "m";
}
function sum(rows: Session[]) {
  return rows.reduce((n, s) => n + s.min, 0);
}
function badge(h: number) {
  return (
    <span className="badge" style={{ background: colors[h] }}>
      {icons[h]}
    </span>
  );
}
type Page =
  | "Today"
  | "My shelf"
  | "Collection"
  | "Weekly recap"
  | "Your milestones"
  | "Activity log"
  | "New session"
  | "Session details";
function Phone({
  start,
  rows,
  save,
}: {
  start: Page;
  rows: Session[];
  save: (data: Session, original?: Session) => void;
}) {
  const [stack, setStack] = useState<Page[]>([start]);
  const page = stack[stack.length - 1];
  const push = (p: Page) => setStack([...stack, p]);
  const back = () => setStack(stack.slice(0, -1));
  const [day, setDay] = useState(6);
  const [index, select] = useState(0);
  const [query, search] = useState("");
  const [draft, edit] = useState(seed[0]);
  const [original, setOriginal] = useState<Session>();
  const [notice, show] = useState("");
  const [busy, lock] = useState(false);
  const drag = useRef(0);
  const [offset, move] = useState(0);
  const panel = useRef<HTMLDivElement>(null);
  const timer = useRef<number>(0);
  useEffect(() => () => clearTimeout(timer.current), []);
  useEffect(() => {
    panel.current?.scrollTo(0, 0);
    panel.current?.focus({ preventScroll: true });
  }, [page]);
  function openForm(s?: Session) {
    setOriginal(s);
    edit(
      s ?? {
        title: "",
        h: index % 5,
        day: page === "Today" ? day : 6,
        min: 45,
      },
    );
    push(s ? "Session details" : "New session");
  }
  function submit() {
    if (busy || !draft.title.trim()) return;
    lock(true);
    timer.current = window.setTimeout(
      () => {
        const updated = { ...draft, title: draft.title.trim() };
        save(updated, original);
        select(updated.h);
        setDay(updated.day);
        back();
        lock(false);
        show(original ? "Changes saved" : "✓ " + time(updated.min) + " logged");
        timer.current = window.setTimeout(() => show(""), 1700);
      },
      matchMedia("(prefers-reduced-motion: reduce)").matches ? 0 : 520,
    );
  }
  const total = sum(rows);
  const percent = Math.round((total / 480) * 100);
  const daily = days.map((_, i) => sum(rows.filter((s) => s.day === i)));
  const totals = hobbies
    .slice(0, 5)
    .map((_, i) => sum(rows.filter((s) => s.h === i)));
  const awards = [
    totals.every(Boolean),
    rows.length >= 8,
    totals[1] >= 90,
    total >= 480,
  ];
  const count = awards.filter(Boolean).length;
  const collection = rows.filter((s) => s.h === index);
  const home = page === "Today" || page === "My shelf";
  function list(items: Session[], details = true) {
    return items.length ? (
      items.map((s) => (
        <button
          className="row"
          key={rows.indexOf(s)}
          onClick={() => openForm(s)}
        >
          {badge(s.h)}
          <span className="name">
            {s.title}
            <small>
              {details ? hobbies[s.h] + " · " : ""}
              {s.day === 6 ? "Today" : days[s.day]}
            </small>
          </span>
          <b>{time(s.min)}</b> ›
        </button>
      ))
    ) : (
      <p>No sessions found</p>
    );
  }
  function card(h: number, value: string, subtitle: string) {
    return (
      <div
        className="summary"
        style={{
          background: colors[h],
          color: [0, 3, 4, 5].includes(h) ? "white" : "black",
        }}
      >
        <strong>{hobbies[h]}</strong>
        <h2>{value}</h2>
        <small>{subtitle}</small>
        <i>{icons[h]}</i>
      </div>
    );
  }
  function shift(n: number) {
    select((index + n + 6) % 6);
  }
  const form = page === "New session" || page === "Session details";
  return (
    <article className="phone" aria-label={start}>
      <div className="status">
        9:41 <em /> ▴ ◒ ▰
      </div>
      <div
        className={home ? "panel home" : "panel"}
        key={page}
        ref={panel}
        tabIndex={-1}
      >
        {page === "Today" ? (
          <>
            <div className="sun">
              <header>
                <strong>☻ popday</strong>
                <button
                  aria-label="Weekly recap"
                  onClick={() => push("Weekly recap")}
                >
                  ◷
                </button>
              </header>
              <button className="hero" onClick={() => push("Weekly recap")}>
                <label>This week</label>
                <h1>{time(total)}</h1>
                <i key={total}>{icons[rows[0].h]}</i>
              </button>
              <button className="chip" onClick={() => push("Your milestones")}>
                ✓ {count}/4 awards　›
              </button>
              <button className="goal" onClick={() => push("Weekly recap")}>
                Weekly goal <span>{percent}% of 8h</span>
                <div>
                  <div style={{ width: Math.min(percent, 100) + "%" }} />
                </div>
              </button>
            </div>
            <section>
              <header>
                Daily log
                <button onClick={() => push("Activity log")}>
                  All sessions ›
                </button>
              </header>
              <div className="week">
                {days.map((d, j) => (
                  <button
                    key={d}
                    aria-pressed={day === j}
                    onClick={() => setDay(j)}
                  >
                    {d}
                    <b
                      style={{
                        background:
                          "conic-gradient(#fc7151 " +
                          (daily[j] / 60) * 100 +
                          "%,#eee 0)",
                      }}
                    >
                      <span>{14 + j}</span>
                    </b>
                  </button>
                ))}
              </div>
              <h3>
                {day === 6
                  ? "Today"
                  : [
                      "Monday",
                      "Tuesday",
                      "Wednesday",
                      "Thursday",
                      "Friday",
                      "Saturday",
                    ][day]}
                <small>{time(daily[day])} logged</small>
              </h3>
              <div key={day} className="entries">
                {list(rows.filter((s) => s.day === day))}
              </div>
            </section>
          </>
        ) : page === "My shelf" ? (
          <>
            <header>
              <strong>My shelf</strong>
              <button aria-label="Search" onClick={() => push("Activity log")}>
                ⚲
              </button>
            </header>
            <div
              className="deck"
              role="button"
              tabIndex={0}
              aria-label={"Open " + hobbies[index]}
              onKeyDown={(e) => {
                if (e.key === "ArrowLeft") shift(-1);
                if (e.key === "ArrowRight") shift(1);
                if (e.key === "Enter" || e.key === " ") {
                  e.preventDefault();
                  push(index === 5 ? "Your milestones" : "Collection");
                }
              }}
              onPointerDown={(e) => {
                drag.current = e.clientX;
                e.currentTarget.setPointerCapture(e.pointerId);
              }}
              onPointerMove={(e) => {
                if (e.currentTarget.hasPointerCapture(e.pointerId))
                  move(e.clientX - drag.current);
              }}
              onPointerCancel={() => move(0)}
              onPointerUp={(e) => {
                const dx = e.clientX - drag.current;
                if (Math.abs(dx) > 32) shift(-Math.sign(dx));
                else if (Math.abs(dx) < 7) {
                  const r = e.currentTarget.getBoundingClientRect();
                  const x = (e.clientX - r.left) / r.width;
                  if (x < 0.16) shift(-1);
                  else if (x > 0.84) shift(1);
                  else push(index === 5 ? "Your milestones" : "Collection");
                }
                move(0);
              }}
            >
              {hobbies.map((name, h) => {
                const pos = ((h - index + 9) % 6) - 3;
                return (
                  <div
                    key={name}
                    className="cover"
                    style={{
                      background: colors[h],
                      color: h === 1 || h === 2 ? "black" : "white",
                      transform:
                        "translateX(calc(" +
                        pos * 105 +
                        "% + " +
                        offset +
                        "px)) rotate(" +
                        (pos * 9 + offset * 0.04) +
                        "deg)",
                      transition: offset ? "none" : undefined,
                    }}
                  >
                    <label>
                      Vol. 0{h + 1}
                      <span>↗</span>
                    </label>
                    <strong>{name}</strong>
                    <i>{icons[h]}</i>
                    <footer>
                      {h === 5
                        ? "Weekly"
                        : rows.filter((s) => s.h === h).length + " sessions"}
                      <b>┃▏▍┃▎┃▏▌┃</b>
                      {h === 5 ? count + "/4" : time(totals[h])}
                    </footer>
                  </div>
                );
              })}
            </div>
            <div className="pager">
              <button aria-label="Previous" onClick={() => shift(-1)}>
                ‹
              </button>
              {hobbies.map((name, j) => (
                <button
                  key={name}
                  aria-label={name}
                  aria-pressed={j === index}
                  onClick={() => select(j)}
                />
              ))}
              <button aria-label="Next" onClick={() => shift(1)}>
                ›
              </button>
            </div>
            <h3>
              {index === 5 ? "Weekly awards" : "In this collection"}
              <button
                onClick={() =>
                  push(index === 5 ? "Your milestones" : "Collection")
                }
              >
                Open ↗
              </button>
            </h3>
            {index === 5 ? (
              awardList()
            ) : (
              <div key={index} className="entries">
                {list(collection, false)}
              </div>
            )}
          </>
        ) : (
          <>
            <header className="sub">
              <button disabled={busy} aria-label="Back" onClick={back}>
                ‹
              </button>
              {page}
            </header>
            {page === "Collection" && (
              <>
                {card(index, time(totals[index]), "This week")}
                <button className="primary" onClick={() => openForm()}>
                  ＋ Log session
                </button>
                <h3>In this collection</h3>
                {list(collection, false)}
              </>
            )}
            {page === "Activity log" && (
              <>
                <input
                  type="search"
                  placeholder="Search sessions"
                  value={query}
                  onChange={(e) => search(e.target.value)}
                />
                {list(
                  rows.filter((s) =>
                    (s.title + " " + hobbies[s.h])
                      .toLowerCase()
                      .includes(query.trim().toLowerCase()),
                  ),
                )}
              </>
            )}
            {page === "Your milestones" && (
              <>
                {card(5, count + "/4", time(total) + " this week")}
                <h3>Weekly awards</h3>
                {awardList()}
                <button className="primary" onClick={back}>
                  Done
                </button>
              </>
            )}
            {page === "Weekly recap" && (
              <>
                <div className="chart">
                  <label>Dec 14 – 20</label>
                  <h1>{time(total)}</h1>
                  {rows.length} sessions · {percent}% of goal{" "}
                  {percent >= 100 && "🏆"}
                  <div>
                    {daily.map((n, j) => (
                      <button
                        key={j}
                        onClick={() => {
                          setDay(j);
                          setStack(["Today"]);
                        }}
                      >
                        {time(n)}
                        <b
                          style={{
                            height: (65 * n) / Math.max(...daily) + "px",
                            background: colors[j % 3],
                          }}
                        />
                        {days[j]}
                      </button>
                    ))}
                  </div>
                </div>
                <h3>Time by hobby</h3>
                {totals.map((n, h) => (
                  <button
                    className="row"
                    key={h}
                    onClick={() => {
                      select(h);
                      push("Collection");
                    }}
                  >
                    {badge(h)}
                    <span className="name">
                      {hobbies[h]}
                      <progress value={n} max={total} />
                    </span>
                    {time(n)} ›
                  </button>
                ))}
              </>
            )}
            {form && (
              <form
                className={busy ? "saving" : ""}
                onSubmit={(e) => {
                  e.preventDefault();
                  submit();
                }}
              >
                {card(
                  draft.h,
                  time(draft.min),
                  draft.day === 6 ? "Today" : days[draft.day],
                )}
                <div className="options">
                  {hobbies.slice(0, 5).map((name, h) => (
                    <button
                      type="button"
                      aria-label={name}
                      aria-pressed={draft.h === h}
                      key={name}
                      onClick={() => edit({ ...draft, h })}
                    >
                      {badge(h)}
                    </button>
                  ))}
                </div>
                Title
                <input
                  required
                  pattern={".*\\S.*"}
                  value={draft.title}
                  aria-label="Title"
                  placeholder="What did you do?"
                  onChange={(e) => edit({ ...draft, title: e.target.value })}
                />
                <div className="duration">
                  <button
                    type="button"
                    aria-label="Decrease"
                    onClick={() =>
                      edit({ ...draft, min: Math.max(5, draft.min - 5) })
                    }
                  >
                    −
                  </button>
                  {time(draft.min)}
                  <button
                    type="button"
                    aria-label="Increase"
                    onClick={() => edit({ ...draft, min: draft.min + 5 })}
                  >
                    +
                  </button>
                </div>
                <div className="options">
                  {[15, 30, 45, 60].map((min) => (
                    <button
                      type="button"
                      key={min}
                      aria-pressed={draft.min === min}
                      onClick={() => edit({ ...draft, min })}
                    >
                      {min} min
                    </button>
                  ))}
                </div>
                <button className="primary" disabled={busy}>
                  {busy ? "✓" : original ? "✓ Save changes" : "✓ Log session"}
                </button>
              </form>
            )}
          </>
        )}
      </div>
      {home && (
        <nav>
          <button
            aria-pressed={page === "Today"}
            onClick={() => setStack(["Today"])}
          >
            ⌂　Today
          </button>
          <button aria-label="New session" onClick={() => openForm()}>
            ＋
          </button>
          <button
            aria-pressed={page === "My shelf"}
            onClick={() => setStack(["My shelf"])}
          >
            ▥　My shelf
          </button>
        </nav>
      )}
      {notice && <aside role="status">{notice}</aside>}
      {notice && page === "My shelf" && <i className="fly">{icons[index]}</i>}
    </article>
  );
  function awardList() {
    return [
      "Try all five hobbies",
      "Log eight sessions",
      "Read for 90 minutes",
      "Reach eight hours",
    ].map((name, j) => (
      <div key={name} className="row">
        {badge([4, 3, 1, 5][j])}
        <span className="name">{name}</span>
        {awards[j] ? "✓" : "○"}
      </div>
    ));
  }
}
function Preview() {
  const [rows, set] = useState(read);
  const [version, reset] = useState(0);
  const current = useRef(rows);
  function save(updated: Session, original?: Session) {
    const latest = current.current;
    persist(
      original
        ? latest.map((row) => (row === original ? updated : row))
        : [updated, ...latest],
    );
  }
  function persist(next: Session[]) {
    current.current = next;
    set(next);
    try {
      localStorage.setItem(key, JSON.stringify(next));
    } catch {
      /* Keep the in-memory demo usable. */
    }
  }
  return (
    <main key={version}>
      <Phone start="Today" rows={rows} save={save} />
      <Phone start="My shelf" rows={rows} save={save} />
      <button
        className="reset"
        onClick={() => {
          persist(seed);
          reset(version + 1);
        }}
      >
        ↺ Reset demo
      </button>
    </main>
  );
}
document.title = "Popday · Preview";
createRoot(document.getElementById("root")!).render(<Preview />);
