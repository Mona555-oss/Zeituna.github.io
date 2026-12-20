-- =====================================================================
--  Courses that need a level
--
--  "Services".min_level is the lowest level a student needs to buy a
--  course. Empty means everyone can buy it. The level is the one the
--  teacher set, in Egyptian or in Fusha: one of the two is enough.
--  Packages that are already bought are not affected.
--  Safe to run more than once, and safe while the website is live.
-- =====================================================================

alter table public."Services" add column if not exists min_level text
    check (min_level in ('A1', 'A2', 'B1', 'B2', 'C1'));

-- "Conversational Practice (Egyptian Arabic/MSA)", 10 lessons
update public."Services" set min_level = 'B2'
where id::text = '370d29ed-5b2a-4d24-a84c-2a933aa0a00f';

-- The website shows a friendly message first. This stops a purchase before
-- any money moves, whatever the browser sends. Levels sort by name: A1 < ... < C1.
create or replace function public._zt_check_course_level()
returns trigger language plpgsql security definer set search_path = public, pg_catalog as $$
declare v_min text;
begin
    select s.min_level into v_min from public."Services" s where s.id::text = new.service_id::text;
    if v_min is not null and not exists (
        select 1 from public.student_progress g
        where g.user_id::text = new.user_id::text and g.level >= v_min
    ) then
        raise exception 'This course is for level % and above. Please ask your teacher to confirm your level first.', v_min;
    end if;
    return new;
end;
$$;

revoke all on function public._zt_check_course_level() from public, anon, authenticated;

drop trigger if exists zt_check_course_level on public.payments;
create trigger zt_check_course_level before insert on public.payments
    for each row execute function public._zt_check_course_level();

-- Shows the result. You should see 1 row: the conversation course with B2.
select course_name, count as lessons, price, min_level from public."Services" where min_level is not null;
