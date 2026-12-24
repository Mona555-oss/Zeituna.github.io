-- =====================================================================
--  Promo codes only work on packages
--
--  A package is a course with more than one lesson. Codes do not work on
--  the trial lesson or on a single lesson. The website no longer offers
--  it, and this stops it on the server too, before any money moves.
--
--  Purchases that were already made do not change.
--  Safe to run more than once.
-- =====================================================================

create or replace function public._zt_check_promo_package()
returns trigger language plpgsql security definer set search_path = public, pg_catalog as $$
begin
    if new.promo_id is not null and not exists (
        select 1 from public."Services" s
        where s.id::text = new.service_id::text
          and s.count > 1 and not coalesce(s.is_trial, false)
    ) then
        raise exception 'Promo codes only work on packages of lessons.';
    end if;
    return new;
end;
$$;

revoke all on function public._zt_check_promo_package() from public, anon, authenticated;

drop trigger if exists zt_check_promo_package on public.payments;
create trigger zt_check_promo_package before insert on public.payments
    for each row execute function public._zt_check_promo_package();

-- Shows the result: which courses accept promo codes.
select course_name, count as lessons, price,
       case when count > 1 and not coalesce(is_trial, false) then 'yes' else 'no' end as promo_codes
from public."Services"
order by 4 desc, course_name;
