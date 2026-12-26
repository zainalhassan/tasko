import { habitIcons } from "../../shared/habit-icons.ts";
import { groupIcons } from "../../shared/group-icons.ts";

type IconProps = { size?: number; className?: string };

export function HabitIcon({ id }: { id: string | null }) {
  const icon = habitIcons.find((entry) => entry.id === id);
  if (!icon) return null;
  return (
    <svg className="habit-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d={icon.path} />
    </svg>
  );
}

function Glyph({ path, size = 22, className }: IconProps & { path: string }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="currentColor" aria-hidden="true" className={className}>
      <path d={path} />
    </svg>
  );
}

export const CalendarIcon = (props: IconProps) => (
  <Glyph {...props} path="M19 4h-1V2h-2v2H8V2H6v2H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2zm0 16H5V10h14zM7 12h2v2H7zm4 0h2v2h-2zm4 0h2v2h-2z" />
);

export const SearchIcon = (props: IconProps) => (
  <Glyph {...props} path="M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5C16,5.91 13.09,3 9.5,3S3,5.91 3,9.5S5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19L15.5,14zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5S14,7.01 14,9.5S11.99,14 9.5,14z" />
);
export const MoreIcon = (props: IconProps) => (
  <Glyph {...props} path="M12,8c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM12,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM12,16c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z" />
);
export const InfinityIcon = (props: IconProps) => (
  <Glyph {...props} path="M18.6,6.62c-1.44,0 -2.8,0.56 -3.77,1.53L12,10.66 10.48,12h0.01L7.8,14.39c-0.64,0.64 -1.49,0.99 -2.4,0.99 -1.87,0 -3.39,-1.51 -3.39,-3.38S3.53,8.62 5.4,8.62c0.91,0 1.76,0.35 2.44,1.03l1.13,1 1.51,-1.34L9.22,8.2C8.2,7.18 6.84,6.62 5.4,6.62 2.42,6.62 0,9.04 0,12s2.42,5.38 5.4,5.38c1.44,0 2.8,-0.56 3.77,-1.53l2.83,-2.5 0.01,0.01L13.52,12h-0.01l2.69,-2.39c0.64,-0.64 1.49,-0.99 2.4,-0.99 1.87,0 3.39,1.51 3.39,3.38s-1.52,3.38 -3.39,3.38c-0.9,0 -1.76,-0.35 -2.44,-1.03l-1.14,-1.01 -1.51,1.34 1.27,1.12c1.02,1.01 2.37,1.57 3.82,1.57 2.98,0 5.4,-2.41 5.4,-5.38s-2.42,-5.37 -5.4,-5.37z" />
);
export const GroupTasksIcon = (props: IconProps) => (
  <Glyph {...props} path="M3,4h4v4H3z M9,5h12v2H9z M3,10h4v4H3z M9,11h12v2H9z M3,16h4v4H3z M9,17h12v2H9z" />
);
const priorityFlags = {
  1: "M5 3h2v2l13 4.5L7 14v7H5z",
  2: "M5 3h2v2h13v9H7v7H5z",
  3: "M5 3h2v2h15l-5 5 5 5H7v6H5z",
};

export const PriorityIcon = ({ level, ...props }: IconProps & { level: 1 | 2 | 3 }) => (
  <Glyph {...props} path={priorityFlags[level]} />
);
export const BellIcon = (props: IconProps) => (
  <Glyph {...props} path="M12,22c1.1,0 2,-0.9 2,-2h-4c0,1.1 0.9,2 2,2zM18,16v-5c0,-3.07 -1.63,-5.64 -4.5,-6.32V4c0,-0.83 -0.67,-1.5 -1.5,-1.5s-1.5,0.67 -1.5,1.5v0.68C7.64,5.36 6,7.92 6,11v5l-2,2v1h16v-1l-2,-2z" />
);
export const LateIcon = (props: IconProps) => (
  <Glyph {...props} path="M11,3h2v12h-2z M11,18h2v3h-2z" />
);
export const TasksIcon = (props: IconProps) => (
  <Glyph {...props} path="M19,3H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM10.71,16.29L7.41,13l1.41,-1.41 1.89,1.88 4.47,-4.47L16.59,10.4l-5.88,5.89z" />
);
export const NotesIcon = (props: IconProps) => (
  <Glyph {...props} path="M4 3h16v18H4z M6 5v14h12V5z M8 8h8v2H8z M8 12h8v2H8z M8 16h5v1H8z" />
);
export const HabitsIcon = (props: IconProps) => (
  <Glyph {...props} path="M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -7.99,3.58 -7.99,8s3.57,8 7.99,8c3.73,0 6.84,-2.55 7.73,-6h-2.08c-0.82,2.33 -3.04,4 -5.65,4 -3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4l-2.35,2.35z" />
);
export const ProjectsIcon = (props: IconProps) => (
  <Glyph {...props} path="M4,6h16v2H4V6zm0,5h10v2H4v-2zm0,5h16v2H4v-2zm13.5,-6.5L19,12l-1.5,2.5L16,12l1.5,-2.5z" />
);

export function Chevron({ open }: { open: boolean }) {
  return (
    <svg width="18" height="10" viewBox="0 0 18 10" aria-hidden="true" className="chev" data-open={open}>
      <path d="M1 1.6 9 8.4 17 1.6" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

export function Caret() {
  return (
    <svg width="12" height="12" viewBox="0 0 16 16" aria-hidden="true">
      <path d="M4 6.2 8 10.2 12 6.2" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" />
    </svg>
  );
}

export function CheckIcon({ size = 12 }: { size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 16 16" aria-hidden="true">
      <path d="M3.4 8.2 6.5 11.2 12.6 4.8" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

export function PlusIcon() {
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true">
      <path d="M12 5.5v13M5.5 12h13" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
    </svg>
  );
}

export function BackIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 16 16" aria-hidden="true">
      <path d="M10 3.2 5.2 8 10 12.8" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

export const GroupIcon = ({ id, ...props }: IconProps & { id?: string | null }) => id ? (
  <svg width={props.size ?? 22} height={props.size ?? 22} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={groupIcons.find((icon) => icon.id === id)?.path} /></svg>
) : (
  <Glyph {...props} path="M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z" />
);

function OutlineIcon({ path, size = 22 }: IconProps & { path: string }) {
  return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={path} /></svg>;
}
export const ProgressIcon = (props: IconProps) => <OutlineIcon {...props} path="M4 20V10M10 20V4M16 20v-8M22 20H2" />;
export const SettingsIcon = (props: IconProps) => <OutlineIcon {...props} path="M4 7h2m6 0h8M4 17h8m6 0h2M12 7a3 3 0 1 1-6 0a3 3 0 0 1 6 0ZM18 17a3 3 0 1 1-6 0a3 3 0 0 1 6 0Z" />;
export const SunIcon = (props: IconProps) => <OutlineIcon {...props} path="M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8zM12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.5 1.5M17.5 17.5L19 19M5 19l1.5-1.5M17.5 6.5L19 5" />;

export function StreakIcon({ size = 14 }: { size?: number }) { return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.65" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d="M13 3c1 5-4 6-4 10 0 2 1 3 3 3-1-3 3-4 3-7 3 3 5 6 4 9-1 3-4 4-7 4s-7-3-7-7c0-5 4-8 8-12Z" /></svg>; }
