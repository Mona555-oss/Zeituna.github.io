-- =====================================================================
--  Zeituna: lock the "Bookings" table (run when the new checkout is LIVE)
--  Run in Supabase -> SQL Editor right after the new website is published.
--  Safe to run again.
-- =====================================================================
--
--  After this, nobody can create, change or delete bookings from the
--  website directly; only book_lesson, cancel_lesson and the payment
--  server can. Do NOT run it while the old website (with the old PayPal
--  button) is still live: its purchases would stop saving.
-- =====================================================================

-- ---------- Bookings: read-only for users ----------------------------
-- Remove every existing policy on "Bookings" (whatever they were), then
-- allow reading only. All changes go through book_lesson, cancel_lesson
-- and complete_payment, which run with full rights.
do $$
declare r record;
begin
    for r in select policyname from pg_policies
             where schemaname = 'public' and tablename = 'Bookings'
    loop
        execute format('drop policy %I on public."Bookings"', r.policyname);
    end loop;
end $$;

alter table public."Bookings" enable row level security;

create policy "students read own bookings" on public."Bookings"
    for select to authenticated
    using (user_id::text = auth.uid()::text);

create policy "teachers read their bookings" on public."Bookings"
    for select to authenticated
    using (exists (
        select 1 from public.profiles p
        where p.id::text = auth.uid()::text
          and p.role = 'teacher'
          and p.bookitit_agenda_id is not null
          and p.bookitit_agenda_id = "Bookings".bookitit_agenda_id
    ));
