-- =====================================================================
--  Zeituna: emails when a lesson is booked or cancelled
--  Run once in Supabase -> SQL Editor, AFTER the "lesson-emails" Edge
--  Function is deployed. Safe to run again, and safe on the live site.
-- =====================================================================
--
--  1. Booking or cancelling a lesson adds two rows to lesson_emails:
--     one for the student, one for the teacher.
--  2. The database then wakes up the "lesson-emails" function, which
--     sends every waiting row through the email service.
--  3. Every 5 minutes it checks again, in case a send failed.
--
--  An email problem can never stop a booking or a cancellation.
-- =====================================================================

create extension if not exists pg_net;
create extension if not exists pg_cron;

-- ---------- Waiting list of emails -----------------------------------
create table if not exists public.lesson_emails (
    id            uuid primary key default gen_random_uuid(),
    lesson_id     text not null,
    event         text not null check (event in ('booked', 'cancelled')),
    recipient     text not null check (recipient in ('student', 'teacher')),
    cancelled_by  text check (cancelled_by in ('student', 'teacher')),
    status        text not null default 'waiting'
                  check (status in ('waiting', 'sending', 'sent', 'failed')),
    attempts      int not null default 0,
    last_error    text,
    created_at    timestamptz not null default now(),
    claimed_at    timestamptz,
    sent_at       timestamptz
);
create index if not exists lesson_emails_open_idx
    on public.lesson_emails (created_at) where status in ('waiting', 'sending');

-- No policies: only the server can read or change this table.
alter table public.lesson_emails enable row level security;

-- ---------- Wake up the sending function -----------------------------
-- The key below is the public website key (already visible in the site).
-- It gives no extra rights; the function only sends what is waiting.
create or replace function public._zt_send_lesson_emails()
returns void language plpgsql security definer set search_path = public, pg_catalog as $$
begin
    if exists (select 1 from public.lesson_emails
               where status in ('waiting', 'sending') and created_at > now() - interval '24 hours') then
        perform net.http_post(
            url     := 'https://rdtxtuuqlqvluwuneyta.supabase.co/functions/v1/lesson-emails',
            body    := '{}'::jsonb,
            headers := jsonb_build_object(
                'Content-Type', 'application/json',
                'Authorization', 'Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InJkdHh0dXVxbHF2bHV3dW5leXRhIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NTQzOTQ5NzUsImV4cCI6MjA2OTk3MDk3NX0.KoPNxc3f47et5IVSGVdeZdqwBRWBx0pyMNw_SktKQPM')
        );
    end if;
end;
$$;
revoke all on function public._zt_send_lesson_emails() from public, anon, authenticated;

-- ---------- Add emails when a lesson changes -------------------------
create or replace function public._zt_queue_lesson_emails()
returns trigger language plpgsql security definer set search_path = public, pg_catalog as $$
declare
    v_event text;
    v_by    text;
begin
    if new.starts_at is null or new.starts_at < now() then
        return null;
    end if;
    if new.status = 'scheduled' and (tg_op = 'INSERT' or old.status is distinct from 'scheduled') then
        v_event := 'booked';
    elsif tg_op = 'UPDATE' and old.status = 'scheduled' and new.status = 'unscheduled' then
        v_event := 'cancelled';
        v_by := case when auth.uid()::text = new.user_id::text then 'student' else 'teacher' end;
    else
        return null;
    end if;

    insert into public.lesson_emails (lesson_id, event, recipient, cancelled_by)
    values (new.id::text, v_event, 'student', v_by),
           (new.id::text, v_event, 'teacher', v_by);
    begin
        perform public._zt_send_lesson_emails();
    exception when others then
        raise warning 'lesson email sender not started: %', sqlerrm;   -- the 5-minute check sends it
    end;
    return null;
exception when others then
    raise warning 'lesson email not queued: %', sqlerrm;   -- never block the booking
    return null;
end;
$$;

drop trigger if exists zt_lesson_emails on public."Bookings";
create trigger zt_lesson_emails
    after insert or update of status on public."Bookings"
    for each row execute function public._zt_queue_lesson_emails();

-- ---------- Used by the sending function -----------------------------
-- Hands out waiting emails, each to one sender at a time. A send that
-- got stuck is handed out again after 5 minutes; we give up after 5
-- tries or 24 hours, so nobody gets an old email much later.
create or replace function public.claim_lesson_emails()
returns setof public.lesson_emails
language sql volatile security definer set search_path = public, pg_catalog as $$
    update public.lesson_emails e
    set status = 'sending', attempts = e.attempts + 1, claimed_at = now()
    where e.id in (
        select w.id from public.lesson_emails w
        where w.created_at > now() - interval '24 hours'
          and w.attempts < 5
          and (w.status = 'waiting'
               or (w.status = 'sending' and w.claimed_at < now() - interval '5 minutes'))
        order by w.created_at
        limit 20
        for update skip locked)
    returning e.*;
$$;
revoke all on function public.claim_lesson_emails() from public, anon, authenticated;
grant execute on function public.claim_lesson_emails() to service_role;

-- ---------- Check again every 5 minutes ------------------------------
select cron.schedule('zeituna-lesson-emails', '*/5 * * * *', 'select public._zt_send_lesson_emails()');
