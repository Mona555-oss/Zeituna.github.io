# Credits and cancellation rules: setup

1 credit = 1 US dollar. Credits only pay for lessons and never expire.

| Who cancels, and when | What the student gets |
|---|---|
| Student, more than 24 hours before | The whole lesson back |
| Student, 24 to 5 hours before | Half the lesson's price in credits |
| Student, less than 5 hours before, or no-show | Nothing |
| Teacher, at any time | The whole lesson back |

Packages bought before step 1 keep the old 20-hour limit for getting the whole lesson back.

## Setup
Do the steps in this order. The live website keeps working in between.

1. **SQL Editor:** paste `supabase/migrations/20261221_credits.sql` and click **Run**.
2. **Edge Functions -> paypal:** replace the code with `supabase/functions/paypal/index.ts` and deploy. **Verify JWT** stays OFF.
3. **Edge Functions -> lesson-emails:** replace the code with `supabase/functions/lesson-emails/index.ts` and deploy. **Verify JWT** stays ON.
4. **GitHub Desktop:** merge `feature/credits` into `source` and push. Do this soon after step 1.

## Giving credits by hand
In the SQL Editor, with the student's login email:

    select give_credits('student@example.com', 10, 'Was ill');

The note is shown to the student. A negative number takes credits away.

## Seeing credits
**Table Editor -> credit_entries** lists every change. A student's balance is the sum of their rows.

## Changing the limits
**Table Editor -> booking_settings:** `full_return_hours` (24) and `half_return_hours` (5).
If you change them, the texts on the website and in the terms of service must change too.
