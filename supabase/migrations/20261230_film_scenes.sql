-- =====================================================================
--  Film scenes in Learn with media
--
--  A video can now be a scene from a film on YouTube instead of an
--  uploaded file. The film stays on its owner's YouTube channel; the
--  website only shows YouTube's own player, from start_seconds to
--  end_seconds.
--
--  New columns on promo_codes (all optional, old videos keep working):
--    youtube_id      the 11-letter id of the YouTube video
--    start_seconds   where the scene starts
--    end_seconds     where the scene ends
--    film_title, film_year, film_director, film_stars, film_about
--                    the "About the film" box
--    scene_lines     the lines of the scene: [{"arabic": "...", "english": "..."}]
--
--  Safe to run more than once, and safe while the website is live.
--  Run it BEFORE publishing the new website version.
-- =====================================================================

alter table public.promo_codes add column if not exists youtube_id text;
alter table public.promo_codes add column if not exists start_seconds integer;
alter table public.promo_codes add column if not exists end_seconds integer;
alter table public.promo_codes add column if not exists film_title text;
alter table public.promo_codes add column if not exists film_year integer;
alter table public.promo_codes add column if not exists film_director text;
alter table public.promo_codes add column if not exists film_stars text;
alter table public.promo_codes add column if not exists film_about text;
alter table public.promo_codes add column if not exists scene_lines jsonb not null default '[]'::jsonb;

-- A YouTube id is 11 letters, digits, - or _. Nothing else can get into the player address.
alter table public.promo_codes drop constraint if exists promo_codes_youtube_id_check;
alter table public.promo_codes add constraint promo_codes_youtube_id_check
    check (youtube_id is null or youtube_id ~ '^[A-Za-z0-9_-]{11}$');

alter table public.promo_codes drop constraint if exists promo_codes_scene_times_check;
alter table public.promo_codes add constraint promo_codes_scene_times_check
    check ((start_seconds is null or start_seconds >= 0)
       and (end_seconds is null or start_seconds is null or end_seconds > start_seconds));

alter table public.promo_codes drop constraint if exists promo_codes_scene_lines_check;
alter table public.promo_codes add constraint promo_codes_scene_lines_check
    check (jsonb_typeof(scene_lines) = 'array');
