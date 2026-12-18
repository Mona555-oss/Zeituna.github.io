-- =====================================================================
--  Zeituna: finish PayPal purchases on the server
--  Run once in Supabase -> SQL Editor (after 20261218_verified_payments.sql).
--  Safe to run again, and safe while the current website is live.
-- =====================================================================
--
--  The lesson time a student picks is now saved with the payment, so the
--  server can book it by itself when PayPal says the payment was approved,
--  even if the student never comes back to the website.
-- =====================================================================

-- ---------- The chosen lesson time, saved with the payment -----------
alter table public.payments add column if not exists lesson_date  date;
alter table public.payments add column if not exists lesson_time  text;  -- "HH:MM", teacher's time zone
alter table public.payments add column if not exists lesson_id    text;  -- the booked lesson
alter table public.payments add column if not exists lesson_error text;  -- why the time could not be booked

-- ---------- Booking for a given student (internal) -------------------
-- Same rules as before; the student is now passed in, so the payment
-- server can use it too. Not callable from the website.
create or replace function public._zt_book_lesson(
    p_user_id uuid, p_package_id text, p_date date, p_time text)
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
    if p_user_id is null then
        raise exception 'Your session has expired. Please log in again.';
    end if;
    if p_time !~ '^\d{1,2}:\d{2}$' then
        raise exception 'Invalid time.';
    end if;

    select * into v_pkg from public."Bookings"
    where id::text = p_package_id and parent_package_id is null
    for update;

    if v_pkg.id is null or v_pkg.user_id::text <> p_user_id::text then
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

    select full_name into v_name from public.profiles where id::text = p_user_id::text;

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

revoke all on function public._zt_book_lesson(uuid, text, date, text) from public, anon, authenticated;

-- ---------- book_lesson (website) ------------------------------------
-- Always books for the logged-in student.
create or replace function public.book_lesson(p_package_id text, p_date date, p_time text)
returns text
language sql volatile security definer set search_path = public, pg_catalog as $$
    select public._zt_book_lesson(auth.uid(), p_package_id, p_date, p_time);
$$;
revoke all on function public.book_lesson(text, date, text) from public, anon;
grant execute on function public.book_lesson(text, date, text) to authenticated;

-- ---------- book_paid_lesson (payment server only) -------------------
-- Books the time saved with a completed payment, once. If the time is no
-- longer possible, the reason is saved and the student keeps the package.
create or replace function public.book_paid_lesson(p_payment_id uuid)
returns jsonb
language plpgsql volatile security definer set search_path = public, pg_catalog as $$
declare
    v_pay public.payments;
begin
    select * into v_pay from public.payments where id = p_payment_id for update;
    if v_pay.id is null or v_pay.status <> 'completed' then
        raise exception 'This payment is not completed.';
    end if;

    if v_pay.lesson_id is null and v_pay.lesson_error is null
       and v_pay.lesson_date is not null and v_pay.lesson_time is not null then
        begin
            v_pay.lesson_id := public._zt_book_lesson(
                v_pay.user_id, v_pay.booking_id, v_pay.lesson_date, v_pay.lesson_time);
        exception when others then
            v_pay.lesson_error := sqlerrm;
        end;
        update public.payments
        set lesson_id = v_pay.lesson_id, lesson_error = v_pay.lesson_error
        where id = v_pay.id;
    end if;

    return jsonb_build_object('lesson_id', v_pay.lesson_id, 'lesson_error', v_pay.lesson_error);
end;
$$;
revoke all on function public.book_paid_lesson(uuid) from public, anon, authenticated;
grant execute on function public.book_paid_lesson(uuid) to service_role;
