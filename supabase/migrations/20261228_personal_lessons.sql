-- =====================================================================
--  Personal lessons ("Made for you")
--
--  The teacher uploads a lesson (an HTML page) for one student. Only
--  that student and their teacher can see it. Students open it while
--  they have or had a lesson package; others see the title with a hint.
--  Nobody can read the table directly: only through the functions below.
--  Safe to run more than once, and safe while the website is live.
-- =====================================================================

create table if not exists public.personal_lessons (
    id          uuid primary key default gen_random_uuid(),
    student_id  uuid not null references auth.users(id) on delete cascade,
    teacher_id  uuid references auth.users(id) on delete set null,
    title       text not null check (length(btrim(title)) between 1 and 120),
    practises   text check (practises is null or length(practises) <= 120),
    html        text not null check (length(html) between 1 and 3000000),
    created_at  timestamptz not null default now()
);
create index if not exists personal_lessons_student_idx on public.personal_lessons (student_id, created_at desc);

alter table public.personal_lessons enable row level security;
revoke all on public.personal_lessons from public, anon, authenticated;

-- Same rule as the paid course lessons: a course of more than one lesson,
-- also when it is used up or expired.
create or replace function public._zt_has_package(p_user text)
returns boolean language sql stable security definer set search_path = public, pg_catalog as $$
    select exists (
        select 1 from public."Bookings" b
        join public."Services" s on s.id::text = b.service_id::text
        where b.user_id::text = p_user and b.parent_package_id is null and s."count" > 1
    );
$$;

-- The student's own list, newest first. No lesson text here.
create or replace function public.my_personal_lessons()
returns table (id text, title text, practises text, created_at timestamptz, can_open boolean)
language sql stable security definer set search_path = public, pg_catalog as $$
    select l.id::text, l.title, l.practises, l.created_at, public._zt_has_package(auth.uid()::text)
    from public.personal_lessons l
    where auth.uid() is not null and l.student_id = auth.uid()
    order by l.created_at desc;
$$;

-- The teacher's list for one of their students.
create or replace function public.student_personal_lessons(p_student text)
returns table (id text, title text, practises text, created_at timestamptz, can_open boolean)
language plpgsql stable security definer set search_path = public, pg_catalog as $$
begin
    if not public._zt_is_my_student(p_student) then
        raise exception 'You can only see the lessons of your own students.';
    end if;
    return query
        select l.id::text, l.title, l.practises, l.created_at, true
        from public.personal_lessons l
        where l.student_id::text = p_student
        order by l.created_at desc;
end;
$$;

-- The lesson itself, for the student (with a package) or their teacher.
create or replace function public.open_personal_lesson(p_id text)
returns text language plpgsql stable security definer set search_path = public, pg_catalog as $$
declare v public.personal_lessons;
begin
    select * into v from public.personal_lessons where id::text = p_id;
    if v.id is null then
        raise exception 'This lesson does not exist any more.';
    end if;
    if v.student_id = auth.uid() then
        if not public._zt_has_package(auth.uid()::text) then
            raise exception 'Personal lessons come with a lesson package.';
        end if;
    elsif not public._zt_is_my_student(v.student_id::text) then
        raise exception 'This lesson is not yours.';
    end if;
    return v.html;
end;
$$;

create or replace function public.add_personal_lesson(p_student text, p_title text, p_practises text, p_html text)
returns text language plpgsql security definer set search_path = public, pg_catalog as $$
declare v_id uuid;
begin
    if not public._zt_is_my_student(p_student) then
        raise exception 'You can only add lessons for your own students.';
    end if;
    if coalesce(btrim(p_title), '') = '' then
        raise exception 'Please give the lesson a title.';
    end if;
    if coalesce(length(p_html), 0) = 0 then
        raise exception 'The file is empty.';
    end if;
    if length(p_html) > 3000000 then
        raise exception 'The file is too big. It can be up to 3 MB.';
    end if;
    insert into public.personal_lessons (student_id, teacher_id, title, practises, html)
    values (p_student::uuid, auth.uid(), btrim(p_title), nullif(btrim(coalesce(p_practises, '')), ''), p_html)
    returning id into v_id;
    return v_id::text;
end;
$$;

create or replace function public.delete_personal_lesson(p_id text)
returns void language plpgsql security definer set search_path = public, pg_catalog as $$
declare v_student text;
begin
    select student_id::text into v_student from public.personal_lessons where id::text = p_id;
    if v_student is null then
        return;
    end if;
    if not public._zt_is_my_student(v_student) then
        raise exception 'You can only delete lessons of your own students.';
    end if;
    delete from public.personal_lessons where id::text = p_id;
end;
$$;

revoke all on function public._zt_has_package(text) from public, anon, authenticated;
revoke all on function public.my_personal_lessons() from public, anon;
revoke all on function public.student_personal_lessons(text) from public, anon;
revoke all on function public.open_personal_lesson(text) from public, anon;
revoke all on function public.add_personal_lesson(text, text, text, text) from public, anon;
revoke all on function public.delete_personal_lesson(text) from public, anon;
grant execute on function public.my_personal_lessons() to authenticated;
grant execute on function public.student_personal_lessons(text) to authenticated;
grant execute on function public.open_personal_lesson(text) to authenticated;
grant execute on function public.add_personal_lesson(text, text, text, text) to authenticated;
grant execute on function public.delete_personal_lesson(text) to authenticated;

-- Shows the result: the number of personal lessons (0 the first time).
select count(*) as personal_lessons from public.personal_lessons;
