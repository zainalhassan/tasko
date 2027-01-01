-- Connection check: one row that anyone (even signed out) can read.
-- Temporary. Drop it with a later migration once the app has read it.
create table public.todos (
  id bigint generated always as identity primary key,
  title text not null
);

alter table public.todos enable row level security;

create policy "Anyone can read todos" on public.todos for select to anon, authenticated using (true);

grant select on public.todos to anon, authenticated;

insert into public.todos (title) values ('Hello from Supabase');
