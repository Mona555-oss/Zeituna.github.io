# Lesson emails: setup

When a lesson is booked or cancelled, the student and the teacher each get an
email, with the time shown in their own time zone. Emails are sent by the
service **Resend** from `lessons@zeitun-a.com`.

Do the steps in this order. All of them are safe while the website is live.

## 1. Create a Resend account and add your domain
1. Sign up at https://resend.com.
2. **Domains → Add Domain** → enter `zeitun-a.com`.
3. Resend shows a few DNS records. Keep that page open.

## 2. Add the DNS records in Squarespace
1. Squarespace → **Domains** → `zeitun-a.com` → **DNS** → **Custom records** → **Add record**.
2. Add every record Resend shows, copying type, name, value and priority exactly.
   The names look like `resend._domainkey` and `send`. Enter only that part;
   Squarespace adds `.zeitun-a.com` itself.
3. **Do not change or delete the existing records**, including the ones with
   `v=spf1 -all` and `v=DMARC1; p=reject`. They stop other people from sending
   fake emails in your name, and Resend works alongside them.
4. Back in Resend, click **Verify**. It can take from a few minutes to some
   hours. Continue when the domain shows **Verified**.

## 3. Create a key and save it in Supabase
1. Resend → **API Keys → Create API Key** → permission **Sending access** → copy the key.
2. Supabase → **Edge Functions → Secrets** → add:

| Name | Value |
|---|---|
| `RESEND_API_KEY` | the key you just copied |

The emails are notifications only and ask people not to reply. If you ever want
replies, add a secret `EMAIL_REPLY_TO` with the inbox that should receive them.

## 4. Create the function
**Edge Functions → Deploy a new function → Via Editor**, name it exactly
`lesson-emails`, paste everything from `supabase/functions/lesson-emails/index.ts`
and click **Deploy**. Leave **Verify JWT** ON for this one.

## 5. Run the SQL
SQL Editor → paste `supabase/migrations/20261220_lesson_emails.sql` → **Run**.
From now on, new bookings and cancellations send emails. Older lessons do not.

## 6. Test
Book a lesson as a test student, then unschedule it. Both the student and the
teacher should get two emails within a minute or so. Check the spam folder too.

**Table Editor → lesson_emails** shows every email. `sent` means Resend accepted it.
For `waiting` or `failed`, the reason is in `last_error`.

## 7. Publish the website part
Merge `feature/lesson-emails` into `source` and push. This saves each student's
time zone when they open the site, and adds Resend to the privacy policy. Until a
student has opened the new version, their emails show the teacher's time zone,
clearly labelled.

## Turning emails off
Run this in the SQL Editor: `drop trigger zt_lesson_emails on public."Bookings";`
To turn them on again, run the script from step 5 again.

## Lesson reminders
About a day before each lesson, the student and the teacher each get a
reminder email, in their own time zone. The student's reminder says the lesson
is on Google Meet (or Zoom, if agreed) and asks them to unschedule it on the
dashboard if they cannot come.

There is no reminder when the lesson was booked less than 24 hours before it
starts (the booking email is enough), when it starts in less than an hour, or
when it was cancelled or moved after the reminder was prepared.

To set it up, **in this order**:
1. **Edge Functions → lesson-emails → Code**: replace everything with the new
   `supabase/functions/lesson-emails/index.ts` and click **Deploy**.
2. **SQL Editor**: paste `supabase/migrations/20261229_lesson_reminders.sql` → **Run**.

The order matters: the old function does not know reminders.

**Table Editor → lesson_emails** shows reminders with event `reminder`.

To turn reminders off: `select cron.unschedule('zeituna-lesson-reminders');`
To turn them on again, run the script from step 2 again.

## Lesson links
Each teacher saves one Google Meet or Zoom link on their dashboard. Students with
a booked lesson get it in the booking email, in the reminders and on their
dashboard, with a "Join the lesson" button. Visitors never see it. A last
reminder goes out about 1 hour before the lesson, unless it was booked less than
an hour earlier.

To set it up, **in this order**:
1. **Edge Functions → lesson-emails → Code**: replace everything with the new
   `supabase/functions/lesson-emails/index.ts` and click **Deploy**.
2. **SQL Editor**: paste `supabase/migrations/20270105_lesson_links.sql` → **Run**.
3. Publish the website, then save your link on the dashboard.

The order matters: the old function does not know the last reminder.

To turn the last reminder off: `select cron.unschedule('zeituna-soon-reminders');`
