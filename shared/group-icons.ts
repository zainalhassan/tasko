import { habitIcons } from "./habit-icons.ts";

export const groupIcons = [
  { id: null, label: "Folder", path: "M3 7h7l2 2h9v11H3zM3 7V4h7l2 3" },
  { id: "home", label: "Home", path: "M3 11l9-8l9 8M5 10v11h14V10M9 21v-7h6v7" },
  { id: "work", label: "Work", path: "M3 7h18v14H3zM8 7V3h8v4M3 12c6 4 12 4 18 0M10 14h4" },
  { id: "people", label: "People", path: "M9 11a4 4 0 1 0 0-8a4 4 0 1 0 0 8zM2 21v-2a7 7 0 0 1 14 0v2M17 4a4 4 0 0 1 0 8M19 15a6 6 0 0 1 3 6" },
  { id: "faith", label: "Faith", path: "M12 3l2.7 5.5l6.1.9l-4.4 4.3l1 6.1l-5.4-2.9l-5.4 2.9l1-6.1l-4.4-4.3l6.1-.9z" },
  { id: "travel", label: "Travel", path: "M3 8h18v13H3zM8 8V3h8v5M7 8v13M17 8v13" },
  ...habitIcons.filter((icon) => icon.id !== null),
];
