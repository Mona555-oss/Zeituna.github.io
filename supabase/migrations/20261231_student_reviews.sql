-- =====================================================================
--  Student reviews
--
--  A student who has taken a lesson on Zeituna can write one review.
--  Their teacher reads it first and chooses "Show on website" or
--  "Keep private". A changed review waits for the teacher again.
--  Nobody can read the table directly: only through the functions below.
--  Safe to run more than once, and safe while the website is live.
-- =====================================================================

create table if not exists public.student_reviews (
    id          uuid primary key default gen_random_uuid(),
    student_id  uuid not null unique references auth.users(id) on delete cascade,
    rating      smallint not null check (rating between 1 and 5),
    body        text not null check (length(body) between 10 and 600),
    shown_name  text not null check (length(shown_name) between 1 and 40),
    status      text not null default 'waiting' check (status in ('waiting', 'shown', 'private')),
    version     int not null default 1,      -- goes up with each change by the student
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now()
);

alter table public.student_reviews enable row level security;
revoke all on public.student_reviews from public, anon, authenticated;

-- A lesson that is over and was not cancelled.
create or replace function public._zt_has_taken_lesson(p_user text)
returns boolean language sql stable security definer set search_path = public, pg_catalog as $$
    select exists (
        select 1 from public."Bookings" b
        where b.user_id::text = p_user
          and b.ends_at <= now()
          and lower(coalesce(b.status, '')) in ('scheduled', 'completed')
    );
$$;

-- ---------- For the student ------------------------------------------
create or replace function public.my_review()
returns jsonb language sql stable security definer set search_path = public, pg_catalog as $$
    select jsonb_build_object(
        'can_write', public._zt_has_taken_lesson(auth.uid()::text),
        'review', (select jsonb_build_object('rating', r.rating, 'body', r.body,
                                             'shown_name', r.shown_name, 'status', r.status)
                   from public.student_reviews r where r.student_id = auth.uid()));
$$;

create or replace function public.save_my_review(p_rating int, p_body text, p_name text, p_agree boolean)
returns void language plpgsql security definer set search_path = public, pg_catalog as $$
declare
    v_body text := btrim(coalesce(p_body, ''), E' \n\r\t');
    v_name text := btrim(regexp_replace(coalesce(p_name, ''), '\s+', ' ', 'g'));
begin
    if auth.uid() is null then
        raise exception 'Please log in to write a review.';
    end if;
    if not public._zt_has_taken_lesson(auth.uid()::text) then
        raise exception 'You can write a review after your first lesson.';
    end if;
    if p_rating is null or p_rating not between 1 and 5 then
        raise exception 'Please choose 1 to 5 stars.';
    end if;
    if length(v_body) < 10 then
        raise exception 'Please write a few words about your lessons.';
    end if;
    if length(v_body) > 600 then
        raise exception 'The review is too long. It can be up to 600 characters.';
    end if;
    if length(v_name) not between 1 and 40 then
        raise exception 'Please write the name to show, up to 40 characters.';
    end if;
    if p_agree is not true then
        raise exception 'Please agree that your review can appear on the website.';
    end if;
    insert into public.student_reviews as r (student_id, rating, body, shown_name)
    values (auth.uid(), p_rating, v_body, v_name)
    on conflict (student_id) do update
        set rating = excluded.rating, body = excluded.body, shown_name = excluded.shown_name,
            status = 'waiting', version = r.version + 1, updated_at = now();
end;
$$;

create or replace function public.delete_my_review()
returns void language sql security definer set search_path = public, pg_catalog as $$
    delete from public.student_reviews where student_id = auth.uid();
$$;

-- ---------- For the teacher ------------------------------------------
-- The reviews of the teacher's own students: new ones first.
create or replace function public.teacher_reviews()
returns table (id text, student text, shown_name text, rating int, body text, status text, version int, updated_at timestamptz)
language sql stable security definer set search_path = public, pg_catalog as $$
    select r.id::text, coalesce(nullif(btrim(p.full_name), ''), r.shown_name), r.shown_name,
           r.rating::int, r.body, r.status, r.version, r.updated_at
    from public.student_reviews r
    join public.profiles p on p.id::text = r.student_id::text
    where public._zt_is_my_student(r.student_id::text)
    order by (r.status = 'waiting') desc, r.updated_at desc;
$$;

-- p_version is the text the teacher read: if the student has changed it
-- since, nothing is shown until the teacher has read the new one.
create or replace function public.set_review_shown(p_id text, p_version int, p_show boolean)
returns void language plpgsql security definer set search_path = public, pg_catalog as $$
declare v public.student_reviews;
begin
    select * into v from public.student_reviews where id::text = p_id for update;
    if v.id is null then
        raise exception 'The student has deleted this review.';
    end if;
    if not public._zt_is_my_student(v.student_id::text) then
        raise exception 'You can only choose for reviews of your own students.';
    end if;
    if v.version is distinct from p_version then
        raise exception 'The student has just changed this review. Please read it again.';
    end if;
    update public.student_reviews
    set status = case when p_show then 'shown' else 'private' end
    where id = v.id;
end;
$$;

-- ---------- For the home page (everyone) -----------------------------
-- Only approved reviews, and only what the student agreed to show.
-- A review also disappears at once when the student deletes the account.
create or replace function public.public_reviews()
returns table (shown_name text, rating int, body text)
language sql stable security definer set search_path = public, pg_catalog as $$
    select r.shown_name, r.rating::int, r.body
    from public.student_reviews r
    where r.status = 'shown'
      and exists (select 1 from public.profiles p where p.id::text = r.student_id::text)
    order by r.updated_at desc
    limit 60;
$$;

revoke all on function public._zt_has_taken_lesson(text) from public, anon, authenticated;
revoke all on function public.my_review() from public, anon;
revoke all on function public.save_my_review(int, text, text, boolean) from public, anon;
revoke all on function public.delete_my_review() from public, anon;
revoke all on function public.teacher_reviews() from public, anon;
revoke all on function public.set_review_shown(text, int, boolean) from public, anon;
revoke all on function public.public_reviews() from public;
grant execute on function public.my_review() to authenticated;
grant execute on function public.save_my_review(int, text, text, boolean) to authenticated;
grant execute on function public.delete_my_review() to authenticated;
grant execute on function public.teacher_reviews() to authenticated;
grant execute on function public.set_review_shown(text, int, boolean) to authenticated;
grant execute on function public.public_reviews() to anon, authenticated;

-- Shows the result: the number of reviews (0 the first time).
select count(*) as student_reviews from public.student_reviews;
