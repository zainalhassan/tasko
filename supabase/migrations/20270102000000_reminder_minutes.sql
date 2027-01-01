-- Minutes before the scheduled local time. Existing items keep their on-time alert.
alter table public.tasks add column if not exists reminder_minutes jsonb not null default '[0]'::jsonb;
alter table public.habits add column if not exists reminder_minutes jsonb not null default '[0]'::jsonb;
