-- =====================================================================
--  Zeituna: verified PayPal payments
--  Run once in Supabase -> SQL Editor (after 20261216_native_booking.sql).
--  Safe to run again.
-- =====================================================================
--
--  Before this, the website created lesson packages itself after the
--  student came back from PayPal, and the database let any logged-in
--  user do the same. Now:
--   * Only the "paypal" Edge Function (server) can create packages, and
--     only after PayPal confirms the money was received.
--   * The price and promo discount are worked out on the server.
--   * Promo codes are marked as used when the payment completes.
--   * Users can no longer give themselves the teacher role, change their
--     teacher link, or clear their used-promo list.
--
--  Safe to run while the old website is live: it only adds things and
--  protects Services and profiles. The step that stops the website from
--  writing to "Bookings" is in 20261218b_lock_bookings.sql, which you run
--  only when the new checkout goes live.
-- =====================================================================

-- ---------- Payments --------------------------------------------------
create table if not exists public.payments (
    id                 uuid primary key default gen_random_uuid(),
    user_id            uuid not null references auth.users(id) on delete cascade,
    service_id         text not null,
    promo_id           text,
    amount             numeric(10,2) not null check (amount >= 0),
    currency           text not null default 'USD',
    provider           text not null default 'paypal',
    paypal_order_id    text unique,
    paypal_capture_id  text,
    status             text not null default 'created'
                       check (status in ('created', 'completed', 'failed')),
    booking_id         text,
    created_at         timestamptz not null default now(),
    completed_at       timestamptz
);
create index if not exists payments_user_idx on public.payments (user_id, created_at desc);

alter table public.payments enable row level security;
drop policy if exists "users see own payments" on public.payments;
create policy "users see own payments" on public.payments
    for select to authenticated using (user_id = auth.uid());
-- No insert/update/delete policies: only the server (service role) writes.

-- ---------- Services: read-only for users ----------------------------
-- Prices are trusted by the server, so nobody but you (in the dashboard)
-- may change them.
do $$
declare r record;
begin
    for r in select policyname from pg_policies
             where schemaname = 'public' and tablename = 'Services'
    loop
        execute format('drop policy %I on public."Services"', r.policyname);
    end loop;
end $$;

alter table public."Services" enable row level security;
create policy "anyone reads services" on public."Services"
    for select to anon, authenticated using (true);

-- ---------- Profiles: protect role, teacher link and used promos -----
-- Requests from the website (logged-in users) cannot set or change
-- these columns. You can still change them in the Supabase dashboard.
create or replace function public._zt_protect_profile()
returns trigger language plpgsql set search_path = public, pg_catalog as $$
declare
    v_role text := coalesce(current_setting('request.jwt.claims', true)::jsonb ->> 'role', '');
begin
    if v_role not in ('authenticated', 'anon') then
        return new;   -- dashboard, SQL editor or server: allowed
    end if;

    if tg_op = 'INSERT' then
        new.role := 'user';
        new.bookitit_agenda_id := null;
    else
        new.role := old.role;
        new.bookitit_agenda_id := old.bookitit_agenda_id;
        new.used_promos := old.used_promos;
    end if;
    return new;
end;
$$;

drop trigger if exists zt_protect_profile on public.profiles;
create trigger zt_protect_profile
    before insert or update on public.profiles
    for each row execute function public._zt_protect_profile();

-- ---------- complete_payment (server only) ---------------------------
-- Called by the Edge Function after PayPal confirms the payment (or for
-- a free, fully discounted package). Creates the package once; calling
-- it again for the same payment just returns the same package.
create or replace function public.complete_payment(
    p_payment_id uuid, p_capture_id text, p_captured_amount numeric)
returns text
language plpgsql volatile security definer set search_path = public, pg_catalog as $$
declare
    v_pay       public.payments;
    v_service   public."Services";
    v_profile   public.profiles;
    v_email     text;
    v_booking   uuid := gen_random_uuid();
    v_expires   timestamptz;
    v_used_type text;
begin
    select * into v_pay from public.payments where id = p_payment_id for update;
    if v_pay.id is null then
        raise exception 'Payment not found.';
    end if;
    if v_pay.status = 'completed' then
        return v_pay.booking_id;
    end if;
    if p_captured_amount is null or round(p_captured_amount, 2) <> v_pay.amount then
        update public.payments set status = 'failed' where id = v_pay.id;
        raise exception 'Paid amount (%) does not match the price (%).', p_captured_amount, v_pay.amount;
    end if;

    select * into v_service from public."Services" where id::text = v_pay.service_id;
    if v_service.id is null then
        raise exception 'Course not found.';
    end if;

    select * into v_profile from public.profiles where id::text = v_pay.user_id::text;
    select email into v_email from auth.users where id = v_pay.user_id;

    if v_service.validity_days is not null then
        v_expires := now() + make_interval(days => v_service.validity_days);
    end if;

    -- Dynamic insert so values fit whatever column types "Bookings" uses.
    execute format(
        'insert into public."Bookings" (id, user_id, service_id, status, remaining_lessons, email,
            expires_at, bookitit_agenda_id, student_name, payment_id, payment_amount)
         values (%L, %L, %L, ''active'', %L, %L, %L, %L, %L, %L, %L)',
        v_booking, v_pay.user_id, v_pay.service_id, v_service.count,
        coalesce(v_email, v_profile.email), v_expires, v_service.bookitit_agenda_id,
        v_profile.full_name, coalesce(p_capture_id, 'free:' || v_pay.id::text), v_pay.amount);

    -- Mark the promo code as used by this student.
    if v_pay.promo_id is not null then
        select data_type into v_used_type from information_schema.columns
        where table_schema = 'public' and table_name = 'profiles' and column_name = 'used_promos';

        if v_used_type = 'jsonb' then
            execute format(
                'update public.profiles set used_promos = coalesce(used_promos, ''[]''::jsonb) || to_jsonb(%L::text)
                 where id::text = %L and not coalesce(used_promos, ''[]''::jsonb) ? %L',
                v_pay.promo_id, v_pay.user_id, v_pay.promo_id);
        elsif v_used_type = 'ARRAY' then
            execute format(
                'update public.profiles set used_promos = array_append(coalesce(used_promos, ''{}''), %L)
                 where id::text = %L and not (%L = any(coalesce(used_promos, ''{}'')))',
                v_pay.promo_id, v_pay.user_id, v_pay.promo_id);
        end if;
    end if;

    update public.payments
    set status = 'completed', paypal_capture_id = p_capture_id,
        booking_id = v_booking::text, completed_at = now()
    where id = v_pay.id;

    return v_booking::text;
end;
$$;

revoke all on function public.complete_payment(uuid, text, numeric) from public, anon, authenticated;
grant execute on function public.complete_payment(uuid, text, numeric) to service_role;
