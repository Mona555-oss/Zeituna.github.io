# Verified PayPal payments: setup

The website no longer decides prices or creates packages itself. A small
server program in Supabase (the **paypal** Edge Function) works out the
price, asks PayPal to take the money, checks PayPal really received it, and
only then creates the package.

Test everything with PayPal **Sandbox** (fake money) first.

## 1. Get PayPal Sandbox keys
1. Go to https://developer.paypal.com and log in with your PayPal **business** account.
2. **Apps & Credentials** → make sure **Sandbox** is selected at the top.
3. Open the **Default Application** (or click **Create App**).
4. Copy the **Client ID** and the **Secret**. Keep the Secret private.
5. **Testing Tools → Sandbox Accounts**: there is a ready-made **Personal** test
   account. Click it → **View/Edit account** to see its email and password.
   You pay with this account when testing; no real money moves.

## 2. Save the keys in Supabase
Supabase dashboard → your project → **Edge Functions** → **Secrets** → add:

| Name | Value |
|---|---|
| `PAYPAL_CLIENT_ID` | the Sandbox Client ID |
| `PAYPAL_SECRET` | the Sandbox Secret |
| `PAYPAL_ENV` | `sandbox` |

The keys stay on the server; they are never in the website code.

## 3. Create the server function
1. **Edge Functions** → **Deploy a new function** → **Via Editor**.
2. Name it exactly `paypal`.
3. Delete the example code, paste everything from `supabase/functions/paypal/index.ts`.
4. Click **Deploy**. (Leave "Verify JWT" switched on.)

## 4. Run the first SQL script
SQL Editor → paste `supabase/migrations/20261218_verified_payments.sql` → **Run**.
Safe while the old site is live: it adds the `payments` table and protects
prices and user roles.

## 5. Test on your computer
Start the new site locally (Claude can open it in the browser panel) and, as a
student, buy a package with a promo code and without one. Pay with the
Sandbox **Personal** account. Check:
- the price on PayPal matches the course price minus the promo discount;
- after paying you return to the site and the lesson is booked;
- **Table Editor → payments** shows the payment as `completed`;
- using the same promo code again is refused.

## 6. Go live (in this order, at a quiet time)
1. developer.paypal.com → **Live** tab → copy the **live** Client ID and Secret.
2. Supabase → Edge Functions → Secrets: replace `PAYPAL_CLIENT_ID` and
   `PAYPAL_SECRET` with the live ones and set `PAYPAL_ENV` to `live`.
3. Merge the branch into `source` and push (GitHub publishes in ~5–10 min).
4. When the new site is live, run `supabase/migrations/20261218b_lock_bookings.sql`
   in the SQL Editor. From then on, only the server can create or change bookings.

## Good to know
- If a student closes PayPal without paying, **no money is taken** and no package is created.
- If a student pays but never returns to the site, PayPal notifies the server, which
  takes the money, saves the package and books the chosen time (see below).
- The old `smart-worker` Edge Function (Bookiit proxy) is no longer used and can be deleted.

# Finishing payments when the student does not return

Do these in order. All of them are safe while the current website is live.

1. **SQL Editor**: run `supabase/migrations/20261219_finish_payments.sql`.
2. **Edge Functions → paypal → Code**: replace everything with the new
   `supabase/functions/paypal/index.ts` and click **Deploy**.
3. **Edge Functions → paypal → Details/Settings**: switch **Verify JWT** OFF and save.
   PayPal has no Supabase login, so its messages are blocked while this is on.
   The function checks the student's login itself, and never trusts what a
   message says: it always asks PayPal for the real state of the order.
   Check this switch again after every new deploy.
4. **developer.paypal.com → Apps & Credentials → Live → your app → Webhooks → Add Webhook**:
   - URL: `https://rdtxtuuqlqvluwuneyta.supabase.co/functions/v1/paypal`
   - Events: **Checkout order approved** and **Payment capture completed**
5. Test: buy the cheap package, and close the tab as soon as PayPal says the payment
   is done, before it returns to the site. Within a minute, the dashboard should
   show the package and the lesson.
6. Merge `feature/payment-auto-complete` into `source` and push.

If the chosen time was taken in the meantime, the package is still saved. The reason is
in **Table Editor → payments → lesson_error**, and the student can pick another time.
