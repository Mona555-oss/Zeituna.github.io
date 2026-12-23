-- =====================================================================
--  Teacher profiles
--
--  Each teacher can introduce themselves on the home page: a name, a
--  text, a photo and a YouTube video. They edit it on their dashboard
--  and choose whether the website shows it.
--  The photo is a small JPEG, made smaller in the browser, and is kept
--  here with the text: hiding the profile hides the photo as well.
--  Nobody can read the table directly: only through the functions below.
--  Safe to run more than once, and safe while the website is live.
-- =====================================================================

create table if not exists public.teacher_profiles (
    teacher_id  uuid primary key references auth.users(id) on delete cascade,
    shown_name  text not null check (length(shown_name) between 1 and 40),
    intro       text not null check (length(intro) between 1 and 1200),
    highlights  text not null default '' check (length(highlights) <= 330),   -- one per line, up to 4
    youtube_id  text check (youtube_id ~ '^[A-Za-z0-9_-]{11}$'),
    photo       text check (length(photo) <= 400000),                         -- base64
    is_shown    boolean not null default false,
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now()
);

alter table public.teacher_profiles enable row level security;
revoke all on public.teacher_profiles from public, anon, authenticated;

create or replace function public._zt_is_teacher()
returns boolean language sql stable security definer set search_path = public, pg_catalog as $$
    select exists (select 1 from public.profiles p where p.id::text = auth.uid()::text and p.role = 'teacher');
$$;

-- ---------- For the teacher ------------------------------------------
create or replace function public.my_teacher_profile()
returns jsonb language sql stable security definer set search_path = public, pg_catalog as $$
    select jsonb_build_object('shown_name', t.shown_name, 'intro', t.intro, 'highlights', t.highlights,
                              'youtube_id', t.youtube_id, 'photo', t.photo, 'is_shown', t.is_shown)
    from public.teacher_profiles t
    where t.teacher_id = auth.uid() and public._zt_is_teacher();
$$;

create or replace function public.save_my_teacher_profile(
    p_name text, p_intro text, p_highlights text, p_youtube_id text, p_photo text, p_show boolean)
returns void language plpgsql security definer set search_path = public, pg_catalog as $$
declare
    v_name  text := btrim(regexp_replace(coalesce(p_name, ''), '\s+', ' ', 'g'));
    v_intro text := btrim(replace(coalesce(p_intro, ''), E'\r', ''), E' \n\t');
    v_lines text[];
    v_video text := nullif(btrim(coalesce(p_youtube_id, '')), '');
    v_photo text := nullif(p_photo, '');
begin
    if not public._zt_is_teacher() then
        raise exception 'Only teachers have a public profile.';
    end if;
    if length(v_name) not between 1 and 40 then
        raise exception 'Please write the name to show, up to 40 characters.';
    end if;
    if length(v_intro) not between 1 and 1200 then
        raise exception 'Please write an introduction, up to 1200 characters.';
    end if;
    select coalesce(array_agg(btrim(line) order by n), '{}') into v_lines
    from regexp_split_to_table(coalesce(p_highlights, ''), E'[\r\n]+') with ordinality as l(line, n)
    where btrim(line) <> '';
    if cardinality(v_lines) > 4 or exists (select 1 from unnest(v_lines) line where length(line) > 80) then
        raise exception 'Please write up to 4 highlights, each up to 80 characters.';
    end if;
    if v_video is not null and v_video !~ '^[A-Za-z0-9_-]{11}$' then
        raise exception 'This is not a YouTube video link.';
    end if;
    -- /9j/ is how every JPEG begins.
    if v_photo is not null and (length(v_photo) > 400000 or left(v_photo, 4) <> '/9j/' or v_photo ~ '[^A-Za-z0-9+/=]') then
        raise exception 'This photo cannot be used. Please choose another one.';
    end if;
    insert into public.teacher_profiles as t (teacher_id, shown_name, intro, highlights, youtube_id, photo, is_shown)
    values (auth.uid(), v_name, v_intro, array_to_string(v_lines, E'\n'), v_video, v_photo, coalesce(p_show, false))
    on conflict (teacher_id) do update
        set shown_name = excluded.shown_name, intro = excluded.intro, highlights = excluded.highlights,
            youtube_id = excluded.youtube_id, photo = excluded.photo, is_shown = excluded.is_shown,
            updated_at = now();
end;
$$;

-- ---------- For the home page ----------------------------------------
create or replace function public.public_teachers()
returns table (shown_name text, intro text, highlights text, youtube_id text, photo text)
language sql stable security definer set search_path = public, pg_catalog as $$
    select t.shown_name, t.intro, t.highlights, t.youtube_id, t.photo
    from public.teacher_profiles t
    join public.profiles p on p.id::text = t.teacher_id::text and p.role = 'teacher'
    where t.is_shown
    order by t.created_at
    limit 12;
$$;

revoke all on function public._zt_is_teacher() from public, anon, authenticated;
revoke all on function public.my_teacher_profile() from public, anon;
revoke all on function public.save_my_teacher_profile(text, text, text, text, text, boolean) from public, anon;
revoke all on function public.public_teachers() from public;
grant execute on function public.my_teacher_profile() to authenticated;
grant execute on function public.save_my_teacher_profile(text, text, text, text, text, boolean) to authenticated;
grant execute on function public.public_teachers() to anon, authenticated;

-- ---------- The introduction that is on the home page today ----------
-- Only added when there is none yet, so running this again never changes your text.
insert into public.teacher_profiles (teacher_id, shown_name, intro, highlights, is_shown)
select u.id, 'Mona',
       E'I''m from Egypt, and I''m a certified teacher of Arabic as a foreign language. I teach Egyptian Arabic and Standard Arabic (Fusha) at all levels, and absolute beginners are welcome.\n\nI like lessons to be fun: we talk, act out everyday situations and play word games. Later on, we also use Egyptian songs and films.',
       E'10+ years teaching Arabic\n3,900+ lessons taught on italki\n5.0 out of 5 on italki, from more than 670 reviews',
       true
from public.profiles p
join auth.users u on u.id::text = p.id::text
where p.role = 'teacher' and p.bookitit_agenda_id = 'bkt430661'
order by u.id
limit 1
on conflict (teacher_id) do nothing;

-- Shows the result. You should see 1 row: Mona, shown on the website.
select shown_name, is_shown, left(intro, 40) as intro_begins, photo is not null as has_photo from public.teacher_profiles;
