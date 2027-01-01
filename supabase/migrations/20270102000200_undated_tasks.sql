-- Tasks can have no date ("do whenever"). Existing tasks keep their dates.
alter table public.tasks alter column date drop not null;
