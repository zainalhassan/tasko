-- A habit can be moved to another time for one day only ("just today"): date -> "HH:MM".
-- Existing habits get an empty map and keep their usual time.
alter table public.habits add column if not exists day_times jsonb not null default '{}'::jsonb;
