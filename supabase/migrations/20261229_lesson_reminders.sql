-- =====================================================================
--  Zeituna: lesson reminders by email, to the student and the teacher
--  Run once in Supabase -> SQL Editor, AFTER the new "lesson-emails"
--  function is deployed (see SETUP_EMAILS.md, "Lesson reminders").
--  Needs 20261220_lesson_emails.sql. Safe to run again.
-- =====================================================================
--
--  Every 10 minutes the database looks for lessons that start in the
--  next 24 hours and adds one reminder for the student and one for the
--  teacher. The "lesson-emails" function sends them, in each person's
--  own time zone, like the booking emails.
--
--  No reminder when:
--    * the lesson starts in less than 1 hour (too late to be useful),
--    * it was booked less than 24 hours before it starts (the booking
--      email has just told them),
--    * it was already reminded for this start time.
--  A lesson cancelled after its reminder was added is not sent.
-- =====================================================================

alter table public.lesson_emails add column if not exists lesson_starts_at timestamptz;

alter table public.lesson_emails drop constraint if exists lesson_emails_event_check;
alter table public.lesson_emails add constraint lesson_emails_event_check
    check (event in ('booked', 'cancelled', 'reminder'));

-- One reminder per lesson, person and start time, even if two checks run at once.
create unique index if not exists lesson_emails_one_reminder
    on public.lesson_emails (lesson_id, recipient, lesson_starts_at) where event = 'reminder';

create or replace function public._zt_queue_lesson_reminders()
returns int language plpgsql security definer set search_path = public, pg_catalog as $$
declare
    v_count int;
begin
    insert into public.lesson_emails (lesson_id, event, recipient, lesson_starts_at)
    select b.id::text, 'reminder', who.recipient, b.starts_at
    from public."Bookings" b
    cross join (values ('student'), ('teacher')) as who(recipient)
    where b.status = 'scheduled'
      and b.starts_at > now() + interval '1 hour'
      and b.starts_at <= now() + interval '24 hours'
      and not exists (select 1 from public.lesson_emails e
                      where e.lesson_id = b.id::text and e.event = 'booked'
                        and e.created_at > b.starts_at - interval '24 hours')
    on conflict (lesson_id, recipient, lesson_starts_at) where event = 'reminder' do nothing;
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
revoke all on function public._zt_queue_lesson_reminders() from public, anon, authenticated;

select cron.schedule('zeituna-lesson-reminders', '*/10 * * * *', 'select public._zt_queue_lesson_reminders()');

-- To turn reminders off: select cron.unschedule('zeituna-lesson-reminders');
