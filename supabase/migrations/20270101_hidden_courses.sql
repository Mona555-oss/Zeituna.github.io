-- =====================================================================
--  Hidden courses
--
--  "Services".is_hidden takes a course off the website and stops new
--  purchases of it. Packages that are already bought keep working.
--  The course used for testing payments is hidden here.
--  Safe to run more than once, and safe while the website is live.
-- =====================================================================

alter table public."Services" add column if not exists is_hidden boolean not null default false;

-- "Testing (only for developers/testers)", $0.05
update public."Services" set is_hidden = true
where id::text = '64e58fad-a30d-4674-86e5-e91ae1fe8d47';

-- Stops a purchase before any money moves, whatever the browser sends.
create or replace function public._zt_check_hidden_course()
returns trigger language plpgsql security definer set search_path = public, pg_catalog as $$
begin
    if exists (select 1 from public."Services" s where s.id::text = new.service_id::text and s.is_hidden) then
        raise exception 'This course is not for sale.';
    end if;
    return new;
end;
$$;

revoke all on function public._zt_check_hidden_course() from public, anon, authenticated;

drop trigger if exists zt_check_hidden_course on public.payments;
create trigger zt_check_hidden_course before insert on public.payments
    for each row execute function public._zt_check_hidden_course();

-- Shows the result. You should see 1 row: the test course, hidden, and how many people have bought it.
select s.course_name, s.is_hidden,
       (select count(distinct b.user_id) from public."Bookings" b
        where b.service_id::text = s.id::text and b.parent_package_id is null) as people_who_have_it
from public."Services" s where s.is_hidden;
