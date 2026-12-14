import { useState } from "react";
import { Home } from "./Home";
import { Onboarding } from "./pages";
import { readName } from "./util";

/** Thin shell: Tasko has one theme (night charcoal), set in styles.css and index.html. */
export function App() {
  const [name, setName] = useState<string | null>(() => readName());
  if (!name) return <Onboarding onDone={setName} />;
  return <Home name={name} onName={setName} />;
}
