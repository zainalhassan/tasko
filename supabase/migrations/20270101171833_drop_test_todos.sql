-- Remove the temporary connection-check table (the app read its row on 2027-01-01).
drop table if exists public.todos;
