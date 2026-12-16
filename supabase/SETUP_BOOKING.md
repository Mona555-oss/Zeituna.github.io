# Switching from Bookiit to the built-in booking calendar

Do these steps **in order**. Nothing changes on the live site until step 5.

## 1. Run the database script (once)
1. Open your project at https://supabase.com/dashboard → **SQL Editor** → **New query**.
2. Copy everything from `supabase/migrations/20261216_native_booking.sql`, paste it, click **Run**.
3. You should see "Success. No rows returned".

It only *adds* things (3 new tables, 3 new columns on `Bookings`, 3 functions). It does not delete any data.

## 2. Check each teacher's profile
In **Table Editor → profiles**, for every teacher row:
- `role` = `teacher`
- `bookitit_agenda_id` = the same value used in that teacher's rows in **Services** (keep the existing value; it is now just an ID that links teacher ↔ courses ↔ bookings).
- `time_zone` = the teacher's time zone, e.g. `Europe/Madrid` (left empty → Europe/Madrid).

## 3. Enter each teacher's hours
Log in as the teacher → menu → **My Availability** (or the **Set My Available Hours** button).
Add the weekly hours and any days off. Students only see times inside these hours.

## 4. Test
Log in as a student with a package → schedule a lesson → check it appears on both dashboards →
unschedule it → check the lesson goes back to the package.

## 5. Go live
Merge the `feature/native-booking` branch into `source`. GitHub builds and publishes the site automatically.

## Settings you can change
**Table Editor → booking_settings** (one row):
- `min_notice_hours` (default 20): how early students must book or unschedule
- `max_days_ahead` (default 180): how far ahead students can book
- `slot_step_minutes` (default 30): start times every N minutes

## After going live
- Lessons that exist **only** inside Bookiit (not on the website) do not block times. Block those times with a day off, or re-book them on the website.
- In your Bookiit account, **regenerate or disable the API keys**: the old ones were public in the website code.
- Update the Bookitit section of `privacy_policy.html`.
