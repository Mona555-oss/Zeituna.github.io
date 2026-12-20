-- =====================================================================
--  Private promo codes
--
--  * New column promo_codes.is_private. A private code never appears in
--    Learn with media, and students cannot read it from the database.
--    It only works for someone who types it in.
--  * Codes are tidied when saved: no spaces around them, capital letters.
--  * The website now asks check_promo_code() instead of reading the table.
--
--  Safe to run more than once, and safe while the website is live.
--  Tick is_private only after the new website version is published:
--  the old version cannot see private codes.
-- =====================================================================

alter table public.promo_codes add column if not exists is_private boolean not null default false;

create or replace function public._zt_clean_promo()
returns trigger language plpgsql set search_path = public, pg_catalog as $$
begin
    new.code := upper(regexp_replace(new.code,
        '^[[:space:]\u00A0\u200B-\u200F\uFEFF]+|[[:space:]\u00A0\u200B-\u200F\uFEFF]+$', '', 'g'));
    return new;
end;
$$;

drop trigger if exists zt_clean_promo on public.promo_codes;
create trigger zt_clean_promo
    before insert or update on public.promo_codes
    for each row execute function public._zt_clean_promo();

-- Tidy the codes that are already there.
update public.promo_codes set code = code where code is not null;

-- Restrictive: applies on top of every other rule on the table.
drop policy if exists "private codes stay hidden" on public.promo_codes;
create policy "private codes stay hidden" on public.promo_codes
    as restrictive for select to anon, authenticated using (not is_private);

-- Looks up one code that a logged-in student typed. No row = not valid.
create or replace function public.check_promo_code(p_code text)
returns table (id bigint, code text, discount double precision, already_used boolean)
language sql stable security definer set search_path = public, pg_catalog as $$
    select p.id::bigint, p.code::text, coalesce(p.discount, 0)::double precision,
           exists (select 1 from public.profiles pr
                   where pr.id::text = auth.uid()::text
                     and coalesce(to_jsonb(pr.used_promos) ? p.id::text, false))
    from public.promo_codes p
    where auth.uid() is not null
      and p.is_active
      and p.code = upper(btrim(p_code))
    order by p.id
    limit 1;
$$;

revoke all on function public.check_promo_code(text) from public, anon;
grant execute on function public.check_promo_code(text) to authenticated;
