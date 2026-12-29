-- =====================================================================
--  Promo codes with a percentage
--
--  New column promo_codes.discount_percent. Write 10 for "10% off".
--  Leave it empty for a code that takes off dollars (column "discount"),
--  as before. When a code has a percentage, the dollars are ignored.
--
--  Run this first, then update the "paypal" Edge Function, then publish
--  the website. Create the percentage code last.
--  Safe to run more than once, and safe while the website is live.
-- =====================================================================

alter table public.promo_codes add column if not exists discount_percent numeric;

alter table public.promo_codes drop constraint if exists promo_codes_percent_ok;
alter table public.promo_codes add constraint promo_codes_percent_ok
    check (discount_percent is null or (discount_percent > 0 and discount_percent <= 100));

-- The same check as before, now also telling the website the percentage.
drop function if exists public.check_promo_code(text);
create function public.check_promo_code(p_code text)
returns table (id bigint, code text, discount double precision, already_used boolean, discount_percent double precision)
language sql stable security definer set search_path = public, pg_catalog as $$
    select p.id::bigint, p.code::text, coalesce(p.discount, 0)::double precision,
           exists (select 1 from public.profiles pr
                   where pr.id::text = auth.uid()::text
                     and coalesce(to_jsonb(pr.used_promos) ? p.id::text, false)),
           p.discount_percent::double precision
    from public.promo_codes p
    where auth.uid() is not null
      and p.is_active
      and p.code = upper(btrim(p_code))
    order by p.id
    limit 1;
$$;

revoke all on function public.check_promo_code(text) from public, anon;
grant execute on function public.check_promo_code(text) to authenticated;

notify pgrst, 'reload schema';

-- Shows the result: how many codes take off dollars and how many a percentage.
select count(*) filter (where discount_percent is null) as dollar_codes,
       count(*) filter (where discount_percent is not null) as percent_codes
from public.promo_codes;
