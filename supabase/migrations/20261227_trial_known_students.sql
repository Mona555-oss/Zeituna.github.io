-- =====================================================================
--  No trial for students who already know the teacher
--
--  A student cannot book the trial when:
--   A. they already booked or paid for anything on Zeituna, or
--   B. the teacher ticked "trial_used" on their row in
--      Table Editor > profiles (for students from italki or elsewhere).
--  Students cannot change trial_used themselves.
--  Only Supabase changes: no need to publish the website.
--  Safe to run more than once, and safe while the website is live.
--  Run 20261226_trial_and_add_student.sql first.
-- =====================================================================

alter table public.profiles add column if not exists trial_used boolean not null default false;

-- Requests from the website cannot set or change trial_used.
-- You can still tick it in the Supabase dashboard.
create or replace function public._zt_protect_trial_used()
returns trigger language plpgsql set search_path = public, pg_catalog as $$
declare
    v_role text := coalesce(nullif(current_setting('request.jwt.claims', true), '')::jsonb ->> 'role', '');
begin
    if v_role in ('authenticated', 'anon') then
        if tg_op = 'INSERT' then
            new.trial_used := false;
        else
            new.trial_used := old.trial_used;
        end if;
    end if;
    return new;
end;
$$;

drop trigger if exists zt_protect_trial_used on public.profiles;
create trigger zt_protect_trial_used
    before insert or update on public.profiles
    for each row execute function public._zt_protect_trial_used();

-- True when the student had a trial, booked or paid for anything,
-- or was marked by the teacher.
create or replace function public._zt_trial_used(p_user text)
returns boolean language sql stable security definer set search_path = public, pg_catalog as $$
    select exists (
        select 1 from public.profiles p where p.id::text = p_user and p.trial_used
    ) or exists (
        select 1 from public.payments pay where pay.user_id::text = p_user and pay.status = 'completed'
    ) or exists (
        select 1 from public."Bookings" b where b.user_id::text = p_user
    );
$$;

revoke all on function public._zt_protect_trial_used() from public, anon, authenticated;
revoke all on function public._zt_trial_used(text) from public, anon, authenticated;

-- Shows the result: how many students can no longer book a trial.
select count(*) filter (where public._zt_trial_used(id::text)) as no_trial,
       count(*) filter (where not public._zt_trial_used(id::text)) as can_book_trial
from public.profiles where coalesce(role, '') <> 'teacher';
