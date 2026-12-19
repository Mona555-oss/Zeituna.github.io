-- =====================================================================
--  Zeituna: credits and the new cancellation rules
--  Run once in Supabase -> SQL Editor (after 20261220_lesson_emails.sql).
--  Safe to run again, and safe while the current website is live.
-- =====================================================================
--
--  1 credit = 1 US dollar. Credits only pay for lessons, never expire and
--  cannot be turned into money.
--
--  When a student cancels:
--    more than 24 hours before   the lesson goes back to the package
--    24 to 5 hours before        half the lesson's price in credits
--    less than 5 hours before    nothing
--  When the teacher cancels, the lesson always goes back to the package.
--  Packages bought before this script first ran keep the old 20-hour limit
--  for getting the whole lesson back.
--
--  To give a student credits yourself, run in the SQL Editor:
--    select give_credits('student@example.com', 10, 'Was ill');
-- =====================================================================

-- ---------- Settings --------------------------------------------------
alter table public.booking_settings add column if not exists full_return_hours     int not null default 24;
alter table public.booking_settings add column if not exists old_full_return_hours int not null default 20;
alter table public.booking_settings add column if not exists half_return_hours     int not null default 5;
-- Filled in once, the first time this script runs.
alter table public.booking_settings add column if not exists credits_from timestamptz not null default now();

-- ---------- Every change to a student's credits -----------------------
-- The balance is the sum of these rows.
create table if not exists public.credit_entries (
    id          uuid primary key default gen_random_uuid(),
    user_id     uuid not null references auth.users(id) on delete cascade,
    amount      numeric(10,2) not null check (amount <> 0),
    reason      text not null default 'manual' check (reason in ('cancellation', 'purchase', 'manual')),
    lesson_id   text,
    payment_id  uuid references public.payments(id) on delete cascade,
    note        text,
    created_at  timestamptz not null default now()
);
create index if not exists credit_entries_user_idx on public.credit_entries (user_id, created_at desc);
create unique index if not exists credit_entries_lesson_once
    on public.credit_entries (lesson_id) where reason = 'cancellation';
create unique index if not exists credit_entries_payment_once
    on public.credit_entries (payment_id) where reason = 'purchase';

alter table public.credit_entries enable row level security;
drop policy if exists "users see own credits" on public.credit_entries;
create policy "users see own credits" on public.credit_entries
    for select to authenticated using (user_id = auth.uid());
grant select on public.credit_entries to authenticated;
-- No insert/update/delete policies: only the server writes.

-- ---------- New columns ----------------------------------------------
alter table public.payments add column if not exists credits_used numeric(10,2) not null default 0
    check (credits_used >= 0);                                                  -- paid with credits; "amount" is the PayPal part
alter table public.payments add column if not exists lesson_count int;          -- lessons in the package when it was bought
alter table public."Bookings" add column if not exists cancel_result  text;     -- 'full', 'half' or 'none'
alter table public."Bookings" add column if not exists cancel_credits numeric(10,2);

-- ---------- Balance ---------------------------------------------------
create or replace function public.credit_balance(p_user_id uuid)
returns numeric language sql stable security definer set search_path = public, pg_catalog as $$
    select coalesce(sum(amount), 0)::numeric(10,2) from public.credit_entries where user_id = p_user_id;
$$;
revoke all on function public.credit_balance(uuid) from public, anon, authenticated;
grant execute on function public.credit_balance(uuid) to service_role;

-- ---------- Give credits by hand (you, in the SQL Editor) -------------
create or replace function public.give_credits(p_email text, p_amount numeric, p_note text default null)
returns text language plpgsql volatile security definer set search_path = public, pg_catalog as $$
declare v_user uuid;
begin
    select id into v_user from auth.users where lower(email) = lower(trim(p_email));
    if v_user is null then
        raise exception 'No student with the email %.', p_email;
    end if;
    insert into public.credit_entries (user_id, amount, note) values (v_user, round(p_amount, 2), p_note);
    return format('%s now has %s credits.', p_email, public.credit_balance(v_user));
end;
$$;
revoke all on function public.give_credits(text, numeric, text) from public, anon, authenticated;

-- ---------- What cancelling a lesson gives back (internal) ------------
create or replace function public._zt_cancel_terms(
    p_lesson public."Bookings", p_by_teacher boolean, out result text, out credits numeric)
language plpgsql stable security definer set search_path = public, pg_catalog as $$
declare
    v_set     public.booking_settings;
    v_pkg     public."Bookings";
    v_pay     public.payments;
    v_hours   int;
    v_paid    numeric;
    v_count   int;
begin
    credits := 0;
    result  := 'full';
    if p_by_teacher or p_lesson.starts_at is null then
        return;
    end if;

    select * into v_set from public.booking_settings where id = 1;
    select * into v_pkg from public."Bookings"
    where id::text = coalesce(p_lesson.parent_package_id::text, p_lesson.id::text);

    v_hours := case when v_pkg.created_at::text::timestamptz < v_set.credits_from
                    then v_set.old_full_return_hours else v_set.full_return_hours end;
    if p_lesson.starts_at >= now() + make_interval(hours => v_hours) then
        return;
    end if;
    if p_lesson.starts_at < now() + make_interval(hours => v_set.half_return_hours) then
        result := 'none';
        return;
    end if;

    -- Half of what this lesson really cost: discounts count, and so do credits spent on it.
    result := 'half';
    select * into v_pay from public.payments
    where booking_id = v_pkg.id::text and status = 'completed' limit 1;
    if v_pay.id is not null then
        v_paid := v_pay.amount + v_pay.credits_used;
    elsif v_pkg.payment_amount::text ~ '^\d+(\.\d+)?$' then
        v_paid := v_pkg.payment_amount::text::numeric;   -- bought before payments were recorded
    end if;
    v_count := v_pay.lesson_count;
    if v_count is null then
        select s.count into v_count from public."Services" s where s.id::text = v_pkg.service_id::text;
    end if;
    credits := round(coalesce(v_paid, 0) / greatest(coalesce(v_count, 1), 1) / 2, 2);
end;
$$;
revoke all on function public._zt_cancel_terms(public."Bookings", boolean) from public, anon, authenticated;

-- Finds a lesson the logged-in person may cancel (internal).
create or replace function public._zt_lesson_to_cancel(
    p_lesson_id text, out lesson public."Bookings", out by_teacher boolean)
language plpgsql volatile security definer set search_path = public, pg_catalog as $$
begin
    if auth.uid() is null then
        raise exception 'Your session has expired. Please log in again.';
    end if;
    select * into lesson from public."Bookings" where id::text = p_lesson_id for update;
    if lesson.id is null then
        raise exception 'Lesson not found.';
    end if;
    by_teacher := exists (
        select 1 from public.profiles p
        where p.id::text = auth.uid()::text and p.role = 'teacher'
          and p.bookitit_agenda_id = lesson.bookitit_agenda_id);
    if not by_teacher and lesson.user_id::text <> auth.uid()::text then
        raise exception 'You cannot change this lesson.';
    end if;
    if lesson.status is distinct from 'scheduled' then
        raise exception 'This lesson is not scheduled.';
    end if;
    if not by_teacher and lesson.starts_at <= now() then
        raise exception 'This lesson has already started.';
    end if;
end;
$$;
revoke all on function public._zt_lesson_to_cancel(text) from public, anon, authenticated;

-- ---------- cancellation_terms (website) ------------------------------
-- Shown to the student before they confirm.
create or replace function public.cancellation_terms(p_lesson_id text)
returns jsonb language plpgsql volatile security definer set search_path = public, pg_catalog as $$
declare l record; t record;
begin
    select * into l from public._zt_lesson_to_cancel(p_lesson_id);
    select * into t from public._zt_cancel_terms(l.lesson, l.by_teacher);
    return jsonb_build_object('result', t.result, 'credits', t.credits);
end;
$$;
revoke all on function public.cancellation_terms(text) from public, anon;
grant execute on function public.cancellation_terms(text) to authenticated;

-- ---------- cancel_lesson (website) -----------------------------------
-- p_expected is the result the student was shown. Without it (an old
-- version of the website), only a cancellation that returns the whole
-- lesson goes through, so nobody loses anything without being told.
drop function if exists public.cancel_lesson(text, text);
create or replace function public.cancel_lesson(
    p_lesson_id text, p_reason text default null, p_expected text default null)
returns jsonb language plpgsql volatile security definer set search_path = public, pg_catalog as $$
declare
    l record;
    t record;
    v_lesson public."Bookings";
begin
    select * into l from public._zt_lesson_to_cancel(p_lesson_id);
    v_lesson := l.lesson;
    select * into t from public._zt_cancel_terms(v_lesson, l.by_teacher);

    if t.result <> coalesce(p_expected, 'full') then
        if p_expected is null then
            raise exception 'This lesson starts soon. Please refresh the page to see what you get back before you cancel.';
        end if;
        raise exception 'The time limit has just passed, so what you get back has changed. Please try again to see it.';
    end if;

    if t.result = 'full' then
        update public."Bookings" set remaining_lessons = remaining_lessons + 1
        where id::text = coalesce(v_lesson.parent_package_id::text, v_lesson.id::text);
    elsif t.credits > 0 then
        insert into public.credit_entries (user_id, amount, reason, lesson_id)
        values (v_lesson.user_id::text::uuid, t.credits, 'cancellation', v_lesson.id::text);
    end if;

    update public."Bookings"
    set status = 'unscheduled', unschedule_reason = p_reason, bookitit_event_id = null,
        cancel_result = t.result, cancel_credits = t.credits
    where id = v_lesson.id;

    return jsonb_build_object('result', t.result, 'credits', t.credits);
end;
$$;
revoke all on function public.cancel_lesson(text, text, text) from public, anon;
grant execute on function public.cancel_lesson(text, text, text) to authenticated;

-- ---------- Paying with credits (payment server only) -----------------
-- Takes the credits of a purchase, once. Returns false if the student no
-- longer has enough. Called just before PayPal takes the money.
create or replace function public.reserve_credits(p_payment_id uuid)
returns boolean language plpgsql volatile security definer set search_path = public, pg_catalog as $$
declare v_pay public.payments;
begin
    select * into v_pay from public.payments where id = p_payment_id for update;
    if v_pay.id is null then
        raise exception 'Payment not found.';
    end if;
    if v_pay.credits_used = 0 then
        return true;
    end if;
    perform pg_advisory_xact_lock(hashtext('zeituna-credits:' || v_pay.user_id::text));
    if exists (select 1 from public.credit_entries where payment_id = v_pay.id and reason = 'purchase') then
        return true;
    end if;
    if v_pay.status <> 'created' or public.credit_balance(v_pay.user_id) < v_pay.credits_used then
        return false;
    end if;
    insert into public.credit_entries (user_id, amount, reason, payment_id)
    values (v_pay.user_id, -v_pay.credits_used, 'purchase', v_pay.id);
    return true;
end;
$$;
revoke all on function public.reserve_credits(uuid) from public, anon, authenticated;
grant execute on function public.reserve_credits(uuid) to service_role;

-- Gives the credits back when the payment did not go through.
create or replace function public.release_credits(p_payment_id uuid)
returns void language plpgsql volatile security definer set search_path = public, pg_catalog as $$
begin
    perform 1 from public.payments where id = p_payment_id and status <> 'completed' for update;
    if found then
        delete from public.credit_entries where payment_id = p_payment_id and reason = 'purchase';
    end if;
end;
$$;
revoke all on function public.release_credits(uuid) from public, anon, authenticated;
grant execute on function public.release_credits(uuid) to service_role;

-- ---------- complete_payment: also settle the credits -----------------
-- The version from 20261218 keeps doing the work; this adds the credits.
do $$
begin
    if to_regprocedure('public._zt_complete_payment(uuid, text, numeric)') is null then
        alter function public.complete_payment(uuid, text, numeric) rename to _zt_complete_payment;
    end if;
end $$;
revoke all on function public._zt_complete_payment(uuid, text, numeric) from public, anon, authenticated, service_role;

create or replace function public.complete_payment(
    p_payment_id uuid, p_capture_id text, p_captured_amount numeric)
returns text language plpgsql volatile security definer set search_path = public, pg_catalog as $$
declare
    v_pay     public.payments;
    v_booking text;
begin
    select * into v_pay from public.payments where id = p_payment_id for update;
    if v_pay.status = 'completed' then
        return v_pay.booking_id;
    end if;
    if v_pay.credits_used > 0
       and not exists (select 1 from public.credit_entries where payment_id = v_pay.id and reason = 'purchase') then
        if v_pay.amount = 0 then
            raise exception 'The credits for this purchase were not taken.';
        end if;
        -- PayPal already took the money, so the purchase must go through.
        insert into public.credit_entries (user_id, amount, reason, payment_id)
        values (v_pay.user_id, -v_pay.credits_used, 'purchase', v_pay.id);
    end if;

    v_booking := public._zt_complete_payment(p_payment_id, p_capture_id, p_captured_amount);
    update public.payments p
    set lesson_count = (select s.count from public."Services" s where s.id::text = p.service_id)
    where p.id = p_payment_id;
    return v_booking;
end;
$$;
revoke all on function public.complete_payment(uuid, text, numeric) from public, anon, authenticated;
grant execute on function public.complete_payment(uuid, text, numeric) to service_role;
