-- =====================================================================
--  Zeituna: native booking calendar (replaces Bookiit)
--  Run once in Supabase -> SQL Editor. Safe to run again.
-- =====================================================================
--
--  What this adds
--   * teacher_availability : each teacher's repeating weekly hours
--   * teacher_time_off     : days a teacher is not available
--   * booking_settings     : notice period, how far ahead, slot step
--   * New columns on "Bookings": starts_at, ends_at, teacher_time_zone
--   * get_free_slots(service, date)          -> free start times
--   * book_lesson(package, date, time)       -> books one lesson safely
--   * cancel_lesson(lesson, reason)          -> unschedules, returns lesson
--
--  Teachers are still linked to services and bookings through the
--  existing bookitit_agenda_id column (it is just an ID now; nothing
--  talks to Bookiit any more).
-- =====================================================================

-- ---------- Settings (one row) ---------------------------------------
create table if not exists public.booking_settings (
    id                 int primary key default 1 check (id = 1),
    min_notice_hours   int not null default 20,   -- book / cancel at least this early
    max_days_ahead     int not null default 180,  -- how far ahead students can book
    slot_step_minutes  int not null default 30    -- start times every N minutes
);
insert into public.booking_settings (id) values (1) on conflict (id) do nothing;

alter table public.booking_settings enable row level security;
drop policy if exists "settings readable" on public.booking_settings;
create policy "settings readable" on public.booking_settings
    for select to authenticated using (true);

-- ---------- Weekly hours ---------------------------------------------
-- weekday: 1 = Monday ... 7 = Sunday. Times are in the teacher's time
-- zone (profiles.time_zone, default Europe/Madrid). end_time may be 24:00.
create table if not exists public.teacher_availability (
    id          uuid primary key default gen_random_uuid(),
    teacher_id  uuid not null references auth.users(id) on delete cascade,
    weekday     smallint not null check (weekday between 1 and 7),
    start_time  time not null,
    end_time    time not null,
    created_at  timestamptz not null default now(),
    check (end_time > start_time)
);
create index if not exists teacher_availability_teacher_idx
    on public.teacher_availability (teacher_id, weekday);

alter table public.teacher_availability enable row level security;
drop policy if exists "teacher manages own hours" on public.teacher_availability;
create policy "teacher manages own hours" on public.teacher_availability
    for all to authenticated
    using (teacher_id = auth.uid())
    with check (teacher_id = auth.uid());

-- ---------- Days off -------------------------------------------------
create table if not exists public.teacher_time_off (
    id          uuid primary key default gen_random_uuid(),
    teacher_id  uuid not null references auth.users(id) on delete cascade,
    day         date not null,
    note        text,
    created_at  timestamptz not null default now(),
    unique (teacher_id, day)
);

alter table public.teacher_time_off enable row level security;
drop policy if exists "teacher manages own days off" on public.teacher_time_off;
create policy "teacher manages own days off" on public.teacher_time_off
    for all to authenticated
    using (teacher_id = auth.uid())
    with check (teacher_id = auth.uid());

-- ---------- New columns on Bookings ----------------------------------
alter table public."Bookings" add column if not exists starts_at timestamptz;
alter table public."Bookings" add column if not exists ends_at timestamptz;
alter table public."Bookings" add column if not exists teacher_time_zone text;

create index if not exists bookings_agenda_starts_idx
    on public."Bookings" (bookitit_agenda_id, starts_at)
    where status = 'scheduled';

-- ---------- Helper: a teacher's time zone (always valid) -------------
create or replace function public._zt_safe_tz(p_tz text)
returns text language sql stable set search_path = public, pg_catalog as $$
    select case
        when p_tz is not null and exists (select 1 from pg_timezone_names where name = p_tz)
        then p_tz else 'Europe/Madrid' end;
$$;

-- ---------- Backfill lessons booked before this change ---------------
-- Gives existing scheduled lessons real start/end times so they block
-- those slots in the new calendar.
update public."Bookings" b
set teacher_time_zone = coalesce(b.teacher_time_zone, t.tz),
    starts_at = ((b.start_date::text || ' ' || left(b.start_time::text, 5))::timestamp at time zone t.tz),
    ends_at   = ((b.start_date::text || ' ' || left(b.start_time::text, 5))::timestamp at time zone t.tz)
                + make_interval(mins => coalesce(t.duration, 60))
from (
    select b2.id as booking_id,
           public._zt_safe_tz((select p.time_zone from public.profiles p
                               where p.role = 'teacher' and p.bookitit_agenda_id = b2.bookitit_agenda_id
                               limit 1)) as tz,
           (select s.duration from public."Services" s where s.id::text = b2.service_id::text) as duration
    from public."Bookings" b2
) t
where t.booking_id = b.id
  and b.starts_at is null
  and b.start_date is not null
  and b.start_time is not null
  and b.start_date::text ~ '^\d{4}-\d{2}-\d{2}$'
  and b.start_time::text ~ '^\d{1,2}:\d{2}';

-- ---------- Helper: find the teacher for an agenda id ----------------
create or replace function public._zt_teacher_for_agenda(p_agenda text,
    out teacher_id uuid, out tz text)
language sql stable security definer set search_path = public, pg_catalog as $$
    select p.id::text::uuid, public._zt_safe_tz(p.time_zone)
    from public.profiles p
    where p.role = 'teacher' and p.bookitit_agenda_id = p_agenda
    limit 1;
$$;
revoke all on function public._zt_teacher_for_agenda(text) from public, anon, authenticated;

-- ---------- get_free_slots ------------------------------------------
-- Returns free start times ("HH:MM", in the teacher's time zone) for a
-- service on a date, plus that time zone so the app can convert it.
create or replace function public.get_free_slots(p_service_id text, p_date date)
returns table (slot_time text, teacher_time_zone text)
language plpgsql stable security definer set search_path = public, pg_catalog as $$
declare
    v_agenda   text;
    v_duration int;
    v_teacher  uuid;
    v_tz       text;
    v_set      public.booking_settings;
begin
    if auth.uid() is null then
        raise exception 'Please log in to see available times.';
    end if;

    select s.bookitit_agenda_id, s.duration into v_agenda, v_duration
    from public."Services" s where s.id::text = p_service_id;
    if v_agenda is null then return; end if;

    select t.teacher_id, t.tz into v_teacher, v_tz from public._zt_teacher_for_agenda(v_agenda) t;
    if v_teacher is null then return; end if;

    select * into v_set from public.booking_settings where id = 1;
    v_duration := coalesce(nullif(v_duration, 0), 60);

    -- Too far ahead, or a day off?
    if p_date > (now() at time zone v_tz)::date + v_set.max_days_ahead then return; end if;
    if exists (select 1 from public.teacher_time_off o where o.teacher_id = v_teacher and o.day = p_date) then
        return;
    end if;

    return query
    with windows as (
        select (extract(epoch from a.start_time) / 60)::int as s_min,
               (case when a.end_time = '00:00'::time then 1440
                     else (extract(epoch from a.end_time) / 60)::int end) as e_min
        from public.teacher_availability a
        where a.teacher_id = v_teacher
          and a.weekday = extract(isodow from p_date)::int
    ), candidates as (
        select distinct m
        from windows w,
             generate_series(w.s_min, w.e_min - v_duration, v_set.slot_step_minutes) as m
    ), timed as (
        select c.m,
               ((p_date::timestamp + make_interval(mins => c.m)) at time zone v_tz) as s_at
        from candidates c
    )
    select to_char(make_time(t.m / 60, t.m % 60, 0), 'HH24:MI'), v_tz
    from timed t
    where t.s_at >= now() + make_interval(hours => v_set.min_notice_hours)
      and not exists (
          select 1 from public."Bookings" b
          where b.bookitit_agenda_id = v_agenda
            and b.status = 'scheduled'
            and b.starts_at is not null
            and tstzrange(b.starts_at, b.ends_at) && tstzrange(t.s_at, t.s_at + make_interval(mins => v_duration))
      )
    order by t.m;
end;
$$;

-- ---------- book_lesson ---------------------------------------------
-- Books one lesson from a package the student owns. Checks everything
-- again on the server and locks the teacher's calendar while it works,
-- so two students can never get the same slot.
create or replace function public.book_lesson(p_package_id text, p_date date, p_time text)
returns text
language plpgsql volatile security definer set search_path = public, pg_catalog as $$
declare
    v_pkg      public."Bookings";
    v_agenda   text;
    v_duration int;
    v_teacher  uuid;
    v_tz       text;
    v_set      public.booking_settings;
    v_min      int;
    v_start    timestamptz;
    v_end      timestamptz;
    v_lesson_id uuid := gen_random_uuid();
    v_name     text;
begin
    if auth.uid() is null then
        raise exception 'Your session has expired. Please log in again.';
    end if;
    if p_time !~ '^\d{1,2}:\d{2}$' then
        raise exception 'Invalid time.';
    end if;

    select * into v_pkg from public."Bookings"
    where id::text = p_package_id and parent_package_id is null
    for update;

    if v_pkg.id is null or v_pkg.user_id::text <> auth.uid()::text then
        raise exception 'The selected package could not be found.';
    end if;
    if coalesce(v_pkg.remaining_lessons, 0) <= 0 then
        raise exception 'There are no lessons left in this package.';
    end if;

    v_agenda := v_pkg.bookitit_agenda_id;
    select s.duration, coalesce(v_agenda, s.bookitit_agenda_id) into v_duration, v_agenda
    from public."Services" s where s.id::text = v_pkg.service_id::text;
    v_duration := coalesce(nullif(v_duration, 0), 60);

    select t.teacher_id, t.tz into v_teacher, v_tz from public._zt_teacher_for_agenda(v_agenda) t;
    if v_teacher is null then
        raise exception 'This course has no teacher calendar yet. Please contact us.';
    end if;

    -- One booking at a time per teacher.
    perform pg_advisory_xact_lock(hashtext('zeituna-book:' || v_agenda));

    select * into v_set from public.booking_settings where id = 1;
    v_min   := split_part(p_time, ':', 1)::int * 60 + split_part(p_time, ':', 2)::int;
    v_start := (p_date::timestamp + make_interval(mins => v_min)) at time zone v_tz;
    v_end   := v_start + make_interval(mins => v_duration);

    if v_start < now() + make_interval(hours => v_set.min_notice_hours) then
        raise exception 'Lessons must be scheduled at least % hours in advance.', v_set.min_notice_hours;
    end if;
    if p_date > (now() at time zone v_tz)::date + v_set.max_days_ahead then
        raise exception 'This date is too far ahead to book.';
    end if;
    if v_pkg.expires_at is not null and v_start > v_pkg.expires_at::text::timestamptz then
        raise exception 'The lesson date is past the package expiration date.';
    end if;
    if exists (select 1 from public.teacher_time_off o where o.teacher_id = v_teacher and o.day = p_date) then
        raise exception 'The teacher is not available on this day.';
    end if;
    if not exists (
        select 1 from public.teacher_availability a
        where a.teacher_id = v_teacher
          and a.weekday = extract(isodow from p_date)::int
          and (extract(epoch from a.start_time) / 60)::int <= v_min
          and (case when a.end_time = '00:00'::time then 1440
                    else (extract(epoch from a.end_time) / 60)::int end) >= v_min + v_duration
    ) then
        raise exception 'This time is outside the teacher''s available hours.';
    end if;
    if exists (
        select 1 from public."Bookings" b
        where b.bookitit_agenda_id = v_agenda
          and b.status = 'scheduled'
          and b.starts_at is not null
          and tstzrange(b.starts_at, b.ends_at) && tstzrange(v_start, v_end)
    ) then
        raise exception 'Sorry, this time was just booked by someone else. Please choose another time.';
    end if;

    select full_name into v_name from public.profiles where id::text = auth.uid()::text;

    update public."Bookings" set remaining_lessons = remaining_lessons - 1 where id = v_pkg.id;

    -- Dynamic insert so values fit whatever column types "Bookings" uses.
    execute format(
        'insert into public."Bookings" (id, user_id, service_id, status, remaining_lessons, email,
            start_date, start_time, end_time, parent_package_id, expires_at, bookitit_agenda_id,
            student_name, starts_at, ends_at, teacher_time_zone)
         values (%L, %L, %L, ''scheduled'', 0, %L, %L, %L, %L, %L, %L, %L, %L, %L, %L, %L)',
        v_lesson_id, v_pkg.user_id, v_pkg.service_id, v_pkg.email,
        p_date::text,
        to_char(make_time(v_min / 60, v_min % 60, 0), 'HH24:MI'),
        to_char(make_time(((v_min + v_duration) / 60) % 24, (v_min + v_duration) % 60, 0), 'HH24:MI'),
        v_pkg.id, v_pkg.expires_at, v_agenda,
        coalesce(v_name, v_pkg.student_name), v_start, v_end, v_tz);

    return v_lesson_id::text;
end;
$$;

-- ---------- cancel_lesson -------------------------------------------
-- Student (own lesson, before the notice period) or the lesson's
-- teacher (any time) can unschedule. The lesson goes back to the package.
create or replace function public.cancel_lesson(p_lesson_id text, p_reason text default null)
returns void
language plpgsql volatile security definer set search_path = public, pg_catalog as $$
declare
    v_lesson     public."Bookings";
    v_is_teacher boolean;
    v_set        public.booking_settings;
begin
    if auth.uid() is null then
        raise exception 'Your session has expired. Please log in again.';
    end if;

    select * into v_lesson from public."Bookings" where id::text = p_lesson_id for update;
    if v_lesson.id is null then
        raise exception 'Lesson not found.';
    end if;

    select exists (
        select 1 from public.profiles p
        where p.id::text = auth.uid()::text and p.role = 'teacher'
          and p.bookitit_agenda_id = v_lesson.bookitit_agenda_id
    ) into v_is_teacher;

    if not v_is_teacher and v_lesson.user_id::text <> auth.uid()::text then
        raise exception 'You cannot change this lesson.';
    end if;
    if v_lesson.status <> 'scheduled' then
        raise exception 'This lesson is not scheduled.';
    end if;

    select * into v_set from public.booking_settings where id = 1;
    if not v_is_teacher and v_lesson.starts_at is not null
       and v_lesson.starts_at < now() + make_interval(hours => v_set.min_notice_hours) then
        raise exception 'Lessons can only be unscheduled more than % hours before they start.', v_set.min_notice_hours;
    end if;

    if v_lesson.parent_package_id is not null then
        update public."Bookings" set remaining_lessons = remaining_lessons + 1
        where id::text = v_lesson.parent_package_id::text;
        update public."Bookings"
        set status = 'unscheduled', unschedule_reason = p_reason, bookitit_event_id = null
        where id = v_lesson.id;
    else
        update public."Bookings"
        set status = 'unscheduled', unschedule_reason = p_reason, bookitit_event_id = null,
            remaining_lessons = remaining_lessons + 1
        where id = v_lesson.id;
    end if;
end;
$$;

-- ---------- Permissions ---------------------------------------------
revoke all on function public.get_free_slots(text, date)        from public, anon;
revoke all on function public.book_lesson(text, date, text)     from public, anon;
revoke all on function public.cancel_lesson(text, text)         from public, anon;
grant execute on function public.get_free_slots(text, date)     to authenticated;
grant execute on function public.book_lesson(text, date, text)  to authenticated;
grant execute on function public.cancel_lesson(text, text)      to authenticated;
