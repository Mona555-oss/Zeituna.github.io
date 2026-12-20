-- =====================================================================
--  Paid lessons
--
--  Lesson 1 of each kind of Arabic is free and lives in the website.
--  Every other lesson lives in this table. Nobody can read the table
--  directly: get_course_lessons() gives the titles to everyone who is
--  logged in, and the lesson itself only to package students and teachers.
--
--  The lessons themselves are NOT in this file, because this project is
--  public. They are kept in a private file on the teacher's computer.
--  Safe to run more than once, and safe while the website is live.
-- =====================================================================

create table if not exists public.course_lessons (
    id          text primary key,
    kind        text not null check (kind in ('arz', 'arb')),
    level       text not null check (level in ('A1', 'A2', 'B1', 'B2', 'C1')),
    number      integer not null check (number > 0),
    title       text not null,
    summary     text not null,
    content     jsonb not null,
    unique (kind, level, number)
);

alter table public.course_lessons enable row level security;
revoke all on public.course_lessons from public, anon, authenticated;

-- A package is a course of more than one lesson. It counts for good, also when it is used up or expired.
create or replace function public.get_course_lessons()
returns table (id text, kind text, level text, number integer, title text, summary text, content jsonb)
language sql stable security definer set search_path = public, pg_catalog as $$
    with me as (
        select exists (
            select 1 from public.profiles p
            where p.id::text = auth.uid()::text and p.role = 'teacher'
        ) or exists (
            select 1 from public."Bookings" b
            join public."Services" s on s.id::text = b.service_id::text
            where b.user_id::text = auth.uid()::text
              and b.parent_package_id is null
              and s."count" > 1
        ) as may_read
    )
    select l.id, l.kind, l.level, l.number, l.title, l.summary,
           case when me.may_read then l.content end
    from public.course_lessons l cross join me
    where auth.uid() is not null
    order by l.kind, l.level, l.number;
$$;

revoke all on function public.get_course_lessons() from public, anon;
grant execute on function public.get_course_lessons() to authenticated;
