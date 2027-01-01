-- =====================================================================
--  Zeituna: the teacher's lesson link (Zoom or Google Meet)
--  Run once in Supabase -> SQL Editor, AFTER the new "lesson-emails"
--  function is deployed (see SETUP_EMAILS.md, "Lesson links").
--  Needs 20261229_lesson_reminders.sql and 20270102_teacher_profiles.sql.
--  Safe to run again, and safe on the live site.
-- =====================================================================
--
--  1. Each teacher saves one link on their dashboard, used for every
--     lesson.
--  2. Only the teacher and students with a booked lesson can see it, and
--     only until that lesson ends. It is never shown to visitors.
--  3. The booking and reminder emails include it.
--  4. New: a last reminder about 1 hour before the lesson.
-- =====================================================================

create table if not exists public.lesson_links (
    teacher_id  uuid primary key references auth.users(id) on delete cascade,
    url         text not null check (length(url) <= 300),
    updated_at  timestamptz not null default now()
);

-- No policies: people only reach it through the functions below.
alter table public.lesson_links enable row level security;
revoke all on public.lesson_links from public, anon, authenticated;

-- ---------- For the teacher ------------------------------------------
create or replace function public.my_lesson_link()
returns text language sql stable security definer set search_path = public, pg_catalog as $$
    select l.url from public.lesson_links l where l.teacher_id = auth.uid() and public._zt_is_teacher();
$$;

-- An empty link removes the saved one.
create or replace function public.save_my_lesson_link(p_url text)
returns void language plpgsql security definer set search_path = public, pg_catalog as $$
declare
    v_url text := btrim(coalesce(p_url, ''));
begin
    if not public._zt_is_teacher() then
        raise exception 'Only teachers have a lesson link.';
    end if;
    if v_url = '' then
        delete from public.lesson_links where teacher_id = auth.uid();
        return;
    end if;
    -- Only links that join a meeting. A Zoom "/s/" link would start it as the host.
    if length(v_url) > 300 or not (
        v_url ~ '^https://([a-z0-9-]+\.)*zoom\.us/(j|my)/[A-Za-z0-9._-]+(\?[A-Za-z0-9=&._%-]*)?$'
        or v_url ~ '^https://meet\.google\.com/[a-z]{3}-[a-z]{4}-[a-z]{3}$') then
        raise exception 'This is not a Zoom or Google Meet link.';
    end if;
    insert into public.lesson_links as l (teacher_id, url) values (auth.uid(), v_url)
    on conflict (teacher_id) do update set url = excluded.url, updated_at = now();
end;
$$;

-- ---------- For both: links of my booked lessons ---------------------
create or replace function public.my_lesson_links()
returns table (lesson_id text, url text)
language sql stable security definer set search_path = public, pg_catalog as $$
    select b.id::text, l.url
    from public."Bookings" b
    join public.profiles t on t.role = 'teacher' and t.bookitit_agenda_id = b.bookitit_agenda_id
    join public.lesson_links l on l.teacher_id::text = t.id::text
    where b.status = 'scheduled'
      and coalesce(b.ends_at, b.starts_at + interval '1 hour') > now()
      and auth.uid()::text in (b.user_id::text, t.id::text);
$$;

revoke all on function public.my_lesson_link() from public, anon;
revoke all on function public.save_my_lesson_link(text) from public, anon;
revoke all on function public.my_lesson_links() from public, anon;
grant execute on function public.my_lesson_link() to authenticated;
grant execute on function public.save_my_lesson_link(text) to authenticated;
grant execute on function public.my_lesson_links() to authenticated;

-- ---------- Last reminder, about 1 hour before -----------------------
alter table public.lesson_emails drop constraint if exists lesson_emails_event_check;
alter table public.lesson_emails add constraint lesson_emails_event_check
    check (event in ('booked', 'cancelled', 'reminder', 'soon'));

create unique index if not exists lesson_emails_one_soon
    on public.lesson_emails (lesson_id, recipient, lesson_starts_at) where event = 'soon';

-- Not sent when the lesson was booked in the last hour (the booking email has
-- the link), or when it starts in less than 10 minutes (too late to be useful).
create or replace function public._zt_queue_soon_reminders()
returns int language plpgsql security definer set search_path = public, pg_catalog as $$
declare
    v_count int;
begin
    insert into public.lesson_emails (lesson_id, event, recipient, lesson_starts_at)
    select b.id::text, 'soon', who.recipient, b.starts_at
    from public."Bookings" b
    cross join (values ('student'), ('teacher')) as who(recipient)
    where b.status = 'scheduled'
      and b.starts_at > now() + interval '10 minutes'
      and b.starts_at <= now() + interval '1 hour'
      and not exists (select 1 from public.lesson_emails e
                      where e.lesson_id = b.id::text and e.event = 'booked'
                        and e.created_at > now() - interval '1 hour')
    on conflict (lesson_id, recipient, lesson_starts_at) where event = 'soon' do nothing;
    get diagnostics v_count = row_count;

    if v_count > 0 then
        begin
            perform public._zt_send_lesson_emails();
        exception when others then
            raise warning 'lesson email sender not started: %', sqlerrm;   -- the 5-minute check sends it
        end;
    end if;
    return v_count;
end;
$$;
revoke all on function public._zt_queue_soon_reminders() from public, anon, authenticated;

select cron.schedule('zeituna-soon-reminders', '*/5 * * * *', 'select public._zt_queue_soon_reminders()');

-- To turn the last reminder off: select cron.unschedule('zeituna-soon-reminders');
