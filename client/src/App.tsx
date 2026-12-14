import { useEffect, useState } from "react";
import { AccountForm, type AccountMode } from "./Account";
import { api, readSession, saveSession, SESSION_EXPIRED, SESSION_KEY, setSessionToken, type AccountSession } from "./api";
import { Home } from "./Home";
import { Onboarding } from "./pages";
import { readName } from "./util";

export function App() {
  const [guestName, setGuestName] = useState<string | null>(() => readName());
  const [session, setSession] = useState(readSession);
  const [mode, setMode] = useState<AccountMode | null>(null);
  const [expired, setExpired] = useState(false);

  useEffect(() => {
    function updateFromStorage(event: StorageEvent) {
      if (event.key !== SESSION_KEY && event.key !== null) return;
      const next = readSession();
      setSessionToken(next);
      setSession(next);
      setMode(null);
    }
    function expire() {
      saveSession(null);
      setSession(null);
      setExpired(true);
      setMode("sign-in");
    }
    window.addEventListener("storage", updateFromStorage);
    window.addEventListener(SESSION_EXPIRED, expire);
    return () => {
      window.removeEventListener("storage", updateFromStorage);
      window.removeEventListener(SESSION_EXPIRED, expire);
    };
  }, []);

  function openAccount(next: AccountMode) {
    setExpired(false);
    setMode(next);
  }

  function signIn(next: AccountSession) {
    saveSession(next);
    setSession(next);
    setMode(null);
    setExpired(false);
  }

  async function signOut() {
    try {
      await api.logout();
    } catch {
      // Clear the local session even when the server is unreachable.
    }
    saveSession(null);
    setSession(null);
  }

  if (mode) return <AccountForm key={mode} mode={mode} onMode={setMode} onSession={signIn} expired={expired} onBack={() => setMode(null)} />;
  if (!session && !guestName) return <Onboarding onDone={setGuestName} onAuth={openAccount} />;
  return <Home key={session?.id ?? "guest"} name={session?.name ?? guestName!} onName={setGuestName}
    session={session} onAuth={openAccount} onSignOut={signOut} />;
}
