import { useEffect, useState, type FormEvent } from "react";
import { api, type AccountSession, type Actor, type Project } from "./api";
import { failure } from "./data";
import { Disclosure } from "./motion";

export type AccountMode = "sign-in" | "create";

export function AccountForm({ mode, onMode, onSession, onBack, expired }: {
  mode: AccountMode;
  onMode: (mode: AccountMode) => void;
  onSession: (session: AccountSession) => void;
  onBack: () => void;
  expired: boolean;
}) {
  const creating = mode === "create";
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    const fields = new FormData(event.currentTarget);
    const username = String(fields.get("username") ?? "").trim();
    const password = String(fields.get("password") ?? "");
    setBusy(true);
    setMessage("");
    try {
      const session = creating
        ? await api.register({ username, email: String(fields.get("email") ?? "").trim(), password, displayName: String(fields.get("displayName") ?? "").trim() })
        : await api.login(username, password);
      onSession(session);
    } catch (reason) {
      setMessage(failure(reason));
      setBusy(false);
    }
  }

  return (
    <div className="app onboard account-screen">
      <button type="button" className="back" onClick={onBack} disabled={busy}>Back</button>
      <h1>{creating ? "Create an account" : "Sign in"}</h1>
      {expired && !creating && <p className="note" role="status">Your session ended. Sign in to open your account again.</p>}
      <form onSubmit={(event) => void submit(event)} className="account-fields">
        <label>{creating ? "Username" : "Username or email"}
          <input className="field" name="username" autoComplete="username" required autoFocus
            pattern={creating ? "[A-Za-z0-9_]{3,20}" : undefined} maxLength={creating ? 20 : 80}
            title={creating ? "3 to 20 letters, numbers, or underscores" : undefined} />
        </label>
        {creating && <>
          <label>Email<input className="field" name="email" type="email" autoComplete="email" maxLength={80} required /></label>
          <label>Display name (optional)<input className="field" name="displayName" autoComplete="nickname" maxLength={40} /></label>
        </>}
        <label>Password<input className="field" name="password" type="password"
          autoComplete={creating ? "new-password" : "current-password"} required minLength={creating ? 8 : undefined} /></label>
        {message && <p className="sheet-error" role="status">{message}</p>}
        <button className="add-pill wide" type="submit" disabled={busy}>{busy ? "Please wait…" : creating ? "Create account" : "Sign in"}</button>
      </form>
      <button className="page-close" type="button" disabled={busy} onClick={() => onMode(creating ? "sign-in" : "create")}>
        {creating ? "Already have an account? Sign in" : "Create an account"}
      </button>
    </div>
  );
}

export function AccountSettings({ session, onAuth, onSignOut, projects }: {
  session: AccountSession | null;
  onAuth: (mode: AccountMode) => void;
  onSignOut: () => Promise<void>;
  projects: Project[];
}) {
  const [signingOut, setSigningOut] = useState(false);
  const owned = projects.filter((project) => project.mine !== false);
  return (
    <>
      <section className="settings-card">
        <h2>Account</h2>
        {session ? <>
          <p className="note">Signed in as @{session.username}</p>
          <button type="button" className="page-close" disabled={signingOut} onClick={() => {
            setSigningOut(true);
            void onSignOut();
          }}>{signingOut ? "Signing out…" : "Sign out"}</button>
        </> : <>
          <p className="note">Sign in to share task and habit groups by username. Your account and the guest list are separate.</p>
          <div className="account-actions">
            <button type="button" className="page-close" onClick={() => onAuth("sign-in")}>Sign in</button>
            <button type="button" className="page-close" onClick={() => onAuth("create")}>Create an account</button>
          </div>
        </>}
      </section>
      {session && <section className="settings-card">
        <h2>Collaboration</h2>
        {owned.length === 0
          ? <p className="note">Create a group below to share it.</p>
          : <p className="note">Share a group by username. It will appear on that person’s Tasko board.</p>}
        {owned.map((project) => <ShareGroup key={project.id} project={project} />)}
      </section>}
    </>
  );
}

function ShareGroup({ project }: { project: Project }) {
  const [isOpen, setOpen] = useState(false);
  return (
    <section className="share-group">
      <button type="button" aria-expanded={isOpen} onClick={() => setOpen(!isOpen)}>
        {project.name} <small>{project.kind === "habit" ? "Habit group" : "Task group"}</small>
      </button>
      <Disclosure open={isOpen}><GroupMembers projectId={project.id} /></Disclosure>
    </section>
  );
}

function GroupMembers({ projectId }: { projectId: string }) {
  const [people, setPeople] = useState<Actor[]>([]);
  const [username, setUsername] = useState("");
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const [retry, setRetry] = useState(0);

  useEffect(() => {
    let ignore = false;
    setLoading(true);
    setMessage("");
    api.projectShares(projectId).then((result) => {
      if (!ignore) setPeople(result);
    }).catch((reason: unknown) => {
      if (!ignore) setMessage(failure(reason));
    }).finally(() => {
      if (!ignore) setLoading(false);
    });
    return () => { ignore = true; };
  }, [projectId, retry]);

  async function change(member?: Actor) {
    if (busy) return;
    setBusy(true);
    setMessage("");
    try {
      if (member) {
        await api.unshareProject(projectId, member.id);
        setPeople((current) => current.filter((person) => person.id !== member.id));
      } else {
        setPeople(await api.shareProject(projectId, username.trim()));
        setUsername("");
      }
    } catch (reason) {
      setMessage(failure(reason));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="share-members">
      {loading && <p className="note" role="status">Loading collaborators…</p>}
      {people.length > 0 && <ul className="plain">
        {people.map((person) => (
          <li key={person.id} className="share-person">
            <span>{person.name} <small>@{person.username}</small></span>
            <button type="button" className="page-close" disabled={busy} aria-label={`Remove @${person.username}`} onClick={() => void change(person)}>Remove</button>
          </li>
        ))}
      </ul>}
      {message && <div className="board-status" role="status">
        <p>{message}</p>
        <button type="button" onClick={() => setRetry(retry + 1)}>Refresh</button>
      </div>}
      <form className="inline-add" onSubmit={(event) => { event.preventDefault(); void change(); }}>
        <input className="field" aria-label="Collaborator username" placeholder="Username" value={username}
          pattern="[A-Za-z0-9_]{3,20}" maxLength={20} required onChange={(event) => setUsername(event.target.value)} />
        <button type="submit" className="add-pill" disabled={loading || busy}>Share</button>
      </form>
    </div>
  );
}
