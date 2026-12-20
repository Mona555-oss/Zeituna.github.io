-- =====================================================================
--  Trial lesson, and adding a student by email
--
--  1. A teacher can add a student by the email of their Zeituna account.
--     The student then appears in "My students and levels", so the
--     teacher can set their level before they ever book.
--  2. A trial lesson for $6, 30 minutes, once per student. Students who
--     book it appear in the teacher's list right away, so the teacher can
--     set their level after the trial.
--  Safe to run more than once, and safe while the website is live.
-- =====================================================================

-- ---------- 1. Students added by email ----------------------------------
create table if not exists public.teacher_added_students (
    teacher_id  uuid not null references auth.users(id) on delete cascade,
    student_id  uuid not null references auth.users(id) on delete cascade,
    created_at  timestamptz not null default now(),
    primary key (teacher_id, student_id)
);
alter table public.teacher_added_students enable row level security;
revoke all on public.teacher_added_students from anon, authenticated;

-- Only teachers can call it. Returns the student's id.
create or replace function public.add_student_by_email(p_email text)
returns text language plpgsql security definer set search_path = public, pg_catalog as $$
declare v_student uuid;
begin
    if not exists (select 1 from public.profiles t where t.id::text = auth.uid()::text and t.role = 'teacher') then
        raise exception 'Only teachers can add students.';
    end if;
    select u.id into v_student from auth.users u
    where lower(u.email) = lower(btrim(coalesce(p_email, ''))) limit 1;
    if v_student is null then
        raise exception 'No Zeituna account uses this email. Ask the student to register first, with this email.';
    end if;
    if v_student = auth.uid() then
        raise exception 'This is your own email.';
    end if;
    insert into public.teacher_added_students (teacher_id, student_id)
    values (auth.uid(), v_student) on conflict do nothing;
    return v_student::text;
end;
$$;

-- True when the logged-in person is a teacher and this student booked with them or was added by them.
create or replace function public._zt_is_my_student(p_student text)
returns boolean language sql stable security definer set search_path = public, pg_catalog as $$
    select exists (
        select 1 from public.profiles t
        join public."Bookings" b on b.bookitit_agenda_id::text = t.bookitit_agenda_id::text
        where t.id::text = auth.uid()::text
          and t.role = 'teacher'
          and b.user_id::text = p_student
    ) or exists (
        select 1 from public.teacher_added_students a
        join public.profiles t on t.id::text = a.teacher_id::text and t.role = 'teacher'
        where a.teacher_id::text = auth.uid()::text
          and a.student_id::text = p_student
    );
$$;

-- The teacher's students, with their courses and levels.
create or replace function public.teacher_students()
returns table (user_id text, name text, courses text[], progress jsonb)
language sql stable security definer set search_path = public, pg_catalog as $$
    with me as (
        select t.id::text as id, t.bookitit_agenda_id::text as agenda
        from public.profiles t where t.id::text = auth.uid()::text and t.role = 'teacher'
    ),
    mine as (
        select b.user_id::text as uid from public."Bookings" b join me on me.agenda = b.bookitit_agenda_id::text
        where b.user_id is not null
        union
        select a.student_id::text from public.teacher_added_students a join me on me.id = a.teacher_id::text
    )
    select m.uid,
           coalesce(
               nullif(btrim(p.full_name), ''),
               (select max(nullif(btrim(b.student_name), '')) from public."Bookings" b where b.user_id::text = m.uid),
               (select max(b.email) from public."Bookings" b where b.user_id::text = m.uid),
               (select u.email::text from auth.users u where u.id::text = m.uid),
               'Student'),
           coalesce((select array_agg(distinct btrim(s.course_name, E' \n\r\t'))
                       from public."Bookings" b
                       join me on me.agenda = b.bookitit_agenda_id::text
                       join public."Services" s on s.id::text = b.service_id::text
                      where b.user_id::text = m.uid and s.course_name is not null), '{}')::text[],
           coalesce((select jsonb_agg(jsonb_build_object('kind', g.kind, 'level', g.level, 'book_done', g.book_done))
                       from public.student_progress g where g.user_id::text = m.uid), '[]'::jsonb)
    from mine m
    left join public.profiles p on p.id::text = m.uid
    order by 2;
$$;

revoke all on function public.add_student_by_email(text) from public, anon;
revoke all on function public._zt_is_my_student(text) from public, anon, authenticated;
revoke all on function public.teacher_students() from public, anon;
grant execute on function public.add_student_by_email(text) to authenticated;
grant execute on function public.teacher_students() to authenticated;

-- ---------- 2. Trial lesson ---------------------------------------------
alter table public."Services" add column if not exists is_trial boolean not null default false;

-- Adds the trial once, as a copy of the conversation course row, so it
-- belongs to the same teacher. Change name, price or minutes later in
-- Table Editor > Services if you like.
do $$
begin
    if not exists (select 1 from public."Services" where is_trial) then
        create temp table zt_trial on commit drop as
            select * from public."Services" where id::text = '370d29ed-5b2a-4d24-a84c-2a933aa0a00f';
        update zt_trial set
            id = gen_random_uuid(),
            course_name = 'Trial Lesson',
            count = 1,
            duration = 30,
            price = 6,
            validity_days = 30,
            min_level = null,
            is_trial = true,
            description = 'A first 30-minute lesson to meet your teacher and find your level together. One trial per student.';
        insert into public."Services" select * from zt_trial;
    end if;
end $$;

-- True when the logged-in student already bought or booked a trial.
create or replace function public._zt_trial_used(p_user text)
returns boolean language sql stable security definer set search_path = public, pg_catalog as $$
    select exists (
        select 1 from public.payments pay join public."Services" s on s.id::text = pay.service_id::text
        where pay.user_id::text = p_user and pay.status = 'completed' and s.is_trial
    ) or exists (
        select 1 from public."Bookings" b join public."Services" s on s.id::text = b.service_id::text
        where b.user_id::text = p_user and s.is_trial
    );
$$;

create or replace function public.trial_used()
returns boolean language sql stable security definer set search_path = public, pg_catalog as $$
    select public._zt_trial_used(auth.uid()::text);
$$;

-- Stops a second trial before any money moves.
create or replace function public._zt_check_trial()
returns trigger language plpgsql security definer set search_path = public, pg_catalog as $$
begin
    if exists (select 1 from public."Services" s where s.id::text = new.service_id::text and s.is_trial)
       and public._zt_trial_used(new.user_id::text) then
        raise exception 'You have already had your trial lesson.';
    end if;
    return new;
end;
$$;

revoke all on function public._zt_trial_used(text) from public, anon, authenticated;
revoke all on function public._zt_check_trial() from public, anon, authenticated;
revoke all on function public.trial_used() from public, anon;
grant execute on function public.trial_used() to authenticated;

drop trigger if exists zt_check_trial on public.payments;
create trigger zt_check_trial before insert on public.payments
    for each row execute function public._zt_check_trial();

-- Shows the result. You should see 1 row: Trial Lesson, 1 lesson, 30 minutes, 6.
select course_name, count as lessons, duration as minutes, price from public."Services" where is_trial;
