-- =====================================================================
--  Student levels and the learning path
--
--  One row per student and kind of Arabic: arz = Egyptian, arb = Fusha.
--  Students can only read their own level. Only their teacher can set it.
--  Safe to run more than once, and safe while the website is live.
-- =====================================================================

create table if not exists public.student_progress (
    user_id     uuid not null references auth.users(id) on delete cascade,
    kind        text not null check (kind in ('arz', 'arb')),
    level       text not null default 'A1' check (level in ('A1', 'A2', 'B1', 'B2', 'C1')),
    book_done   boolean not null default false,
    updated_at  timestamptz not null default now(),
    primary key (user_id, kind)
);

alter table public.student_progress enable row level security;
revoke all on public.student_progress from anon, authenticated;
grant select on public.student_progress to authenticated;

drop policy if exists "students read own level" on public.student_progress;
create policy "students read own level" on public.student_progress
    for select to authenticated using (user_id = auth.uid());

-- True when the logged-in person is a teacher and this student booked with them.
create or replace function public._zt_is_my_student(p_student text)
returns boolean language sql stable security definer set search_path = public, pg_catalog as $$
    select exists (
        select 1 from public.profiles t
        join public."Bookings" b on b.bookitit_agenda_id::text = t.bookitit_agenda_id::text
        where t.id::text = auth.uid()::text
          and t.role = 'teacher'
          and b.user_id::text = p_student
    );
$$;

-- The teacher's students, with their courses and levels.
create or replace function public.teacher_students()
returns table (user_id text, name text, courses text[], progress jsonb)
language sql stable security definer set search_path = public, pg_catalog as $$
    select b.user_id::text,
           coalesce(max(nullif(btrim(p.full_name), '')), max(nullif(btrim(b.student_name), '')), max(b.email), 'Student'),
           coalesce(array_agg(distinct btrim(s.course_name, E' \n\r\t')) filter (where s.course_name is not null), '{}')::text[],
           coalesce((select jsonb_agg(jsonb_build_object('kind', g.kind, 'level', g.level, 'book_done', g.book_done))
                       from public.student_progress g where g.user_id::text = b.user_id::text), '[]'::jsonb)
    from public."Bookings" b
    join public.profiles t on t.id::text = auth.uid()::text and t.role = 'teacher'
         and t.bookitit_agenda_id::text = b.bookitit_agenda_id::text
    left join public.profiles p on p.id::text = b.user_id::text
    left join public."Services" s on s.id::text = b.service_id::text
    where b.user_id is not null
    group by b.user_id
    order by 2;
$$;

create or replace function public.set_student_level(p_student text, p_kind text, p_level text, p_book_done boolean)
returns void language plpgsql security definer set search_path = public, pg_catalog as $$
begin
    if not public._zt_is_my_student(p_student) then
        raise exception 'You can only set the level of your own students.';
    end if;
    insert into public.student_progress (user_id, kind, level, book_done)
    values (p_student::uuid, p_kind, p_level, coalesce(p_book_done, false))
    on conflict (user_id, kind) do update
        set level = excluded.level, book_done = excluded.book_done, updated_at = now();
end;
$$;

revoke all on function public._zt_is_my_student(text) from public, anon, authenticated;
revoke all on function public.teacher_students() from public, anon;
revoke all on function public.set_student_level(text, text, text, boolean) from public, anon;
grant execute on function public.teacher_students() to authenticated;
grant execute on function public.set_student_level(text, text, text, boolean) to authenticated;
