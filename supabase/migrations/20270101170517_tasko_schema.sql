-- Tasko: cloud backup and sync for categories, tasks, habits and habit check-ins.
--
-- The phone keeps the main copy. Each row here mirrors one item on the phone, keyed by the
-- phone's own id plus the owner's user id. Deleted items stay as rows with deleted = true so
-- other devices learn about the delete. updated_at is set by the server on every write and is
-- what devices use to ask "what changed since I last looked?".
--
-- Row Level Security: every table only lets a signed-in user see and change their own rows.

-- ---------- shared helpers ----------

create or replace function public.tasko_touch()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  new.updated_at := now();
  return new;
end;
$$;

-- ---------- profiles ----------

create table public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  name text not null default '',
  username text unique check (username ~ '^[a-z0-9_.]{3,20}$'),
  -- App preferences (tab, sort, swipe actions, week start, ...), kept as one document.
  settings jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now()
);

-- ---------- categories ----------

create table public.categories (
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  id text not null,
  name text not null,
  color text not null,
  icon text not null,
  parent text,
  position integer not null default 0,
  deleted boolean not null default false,
  updated_at timestamptz not null default now(),
  primary key (user_id, id)
);

-- ---------- tasks ----------

create table public.tasks (
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  id text not null,
  title text not null,
  cat text not null,
  date date not null,
  time text,
  prio text check (prio in ('low', 'med', 'high')),
  loc text,
  notes text,
  done boolean not null default false,
  wont boolean not null default false,
  done_on date,
  done_at bigint,
  subs jsonb not null default '[]'::jsonb,
  deleted boolean not null default false,
  updated_at timestamptz not null default now(),
  primary key (user_id, id)
);

-- ---------- habits ----------

create table public.habits (
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  id text not null,
  title text not null,
  cat text not null,
  target integer not null default 1 check (target between 1 and 100),
  period text not null default 'day' check (period in ('day', 'week', 'month')),
  time text,
  reminders jsonb not null default '[]'::jsonb,
  steps jsonb not null default '[]'::jsonb,
  since date not null,
  deleted boolean not null default false,
  updated_at timestamptz not null default now(),
  primary key (user_id, id)
);

-- ---------- habit marks ----------
-- One row per habit per period ("water|2027-01-01", "gym|w2026-12-28"): how many check-ins,
-- whether it was skipped, and which steps were ticked.

create table public.habit_marks (
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  key text not null,
  count integer not null default 0 check (count >= 0),
  skipped boolean not null default false,
  steps jsonb not null default '[]'::jsonb,
  updated_at timestamptz not null default now(),
  primary key (user_id, key)
);

-- Devices fetch "rows changed since X", so index by owner and time.
create index categories_user_updated on public.categories (user_id, updated_at);
create index tasks_user_updated on public.tasks (user_id, updated_at);
create index habits_user_updated on public.habits (user_id, updated_at);
create index habit_marks_user_updated on public.habit_marks (user_id, updated_at);

create trigger profiles_touch before insert or update on public.profiles for each row execute function public.tasko_touch();
create trigger categories_touch before insert or update on public.categories for each row execute function public.tasko_touch();
create trigger tasks_touch before insert or update on public.tasks for each row execute function public.tasko_touch();
create trigger habits_touch before insert or update on public.habits for each row execute function public.tasko_touch();
create trigger habit_marks_touch before insert or update on public.habit_marks for each row execute function public.tasko_touch();

-- ---------- Row Level Security: owners only ----------

alter table public.profiles enable row level security;
alter table public.categories enable row level security;
alter table public.tasks enable row level security;
alter table public.habits enable row level security;
alter table public.habit_marks enable row level security;

create policy "Own profile: read" on public.profiles for select to authenticated using ((select auth.uid()) = id);
create policy "Own profile: create" on public.profiles for insert to authenticated with check ((select auth.uid()) = id);
create policy "Own profile: update" on public.profiles for update to authenticated using ((select auth.uid()) = id) with check ((select auth.uid()) = id);

create policy "Own categories" on public.categories for all to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "Own tasks" on public.tasks for all to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "Own habits" on public.habits for all to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "Own habit marks" on public.habit_marks for all to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

-- Signed-in users get table access (RLS above still limits them to their own rows).
-- Signed-out visitors (anon) get nothing.
revoke all on public.profiles, public.categories, public.tasks, public.habits, public.habit_marks from anon;
grant select, insert, update on public.profiles to authenticated;
grant select, insert, update, delete on public.categories, public.tasks, public.habits, public.habit_marks to authenticated;

-- ---------- username check ----------
-- Lets the onboarding screen say whether a username is free without exposing anyone's profile.

create or replace function public.username_available(name text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select name ~ '^[a-z0-9_.]{3,20}$'
    and name not in ('admin', 'tasko', 'support', 'help')
    and not exists (
      select 1 from public.profiles p
      where p.username = name and p.id is distinct from (select auth.uid())
    );
$$;

revoke all on function public.username_available(text) from public;
grant execute on function public.username_available(text) to anon, authenticated;

-- ---------- Realtime ----------
-- Changes on one device reach the user's other devices straight away (RLS applies).

alter publication supabase_realtime add table public.categories, public.tasks, public.habits, public.habit_marks, public.profiles;
