// Supabase Edge Function "paypal"
//
// The only place that talks to PayPal and the only way a paid package is
// created. The website calls it with the logged-in user's token.
//
//   { action: "create",  service_id, promo_code?, use_credits?, return_base, lesson_date?, lesson_time? }
//       -> { ok: true, approve_url }           (send the student to PayPal)
//       -> { ok: true, booking_id, ... }       (nothing left to pay: package created)
//   { action: "capture", order_id }            (student came back from PayPal)
//       -> { ok: true, booking_id, lesson_id, lesson_error }
//   { action: "recover" }                      (student opened the site)
//       -> { ok: true, recovered: [{ booking_id, lesson_id, lesson_error }] }
//   Any problem -> { ok: false, error: "plain message" }
//
// PayPal also calls it directly (a "webhook") when a student approves a
// payment, so the purchase is finished even if they never come back.
// "Verify JWT" must be OFF for this function, or PayPal cannot reach it.
// That is safe: website calls are checked in getUser(), and nothing in a
// PayPal message is trusted. We only take the order number from it and ask
// PayPal itself what the state of that order is.
//
// Secrets (Supabase -> Edge Functions -> Secrets):
//   PAYPAL_CLIENT_ID, PAYPAL_SECRET   from developer.paypal.com -> Apps & Credentials
//   PAYPAL_ENV                        "sandbox" (testing) or "live"
//   ALLOWED_ORIGINS                   optional, comma separated; default below
// SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are provided automatically.

import { createClient } from "npm:@supabase/supabase-js@2";

const CURRENCY = "USD";
const DEFAULT_ORIGINS = "https://zeitun-a.com,https://www.zeitun-a.com,http://localhost:8080";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

const reply = (body: Record<string, unknown>, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });

class UserError extends Error {}

const admin = createClient(
  Deno.env.get("SUPABASE_URL")!,
  Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
  { auth: { persistSession: false } },
);

function paypalBase(): string {
  return (Deno.env.get("PAYPAL_ENV") ?? "sandbox").toLowerCase() === "live"
    ? "https://api-m.paypal.com"
    : "https://api-m.sandbox.paypal.com";
}

async function paypalToken(): Promise<string> {
  const id = Deno.env.get("PAYPAL_CLIENT_ID");
  const secret = Deno.env.get("PAYPAL_SECRET");
  if (!id || !secret) throw new Error("PayPal keys are not set up on the server.");
  const res = await fetch(`${paypalBase()}/v1/oauth2/token`, {
    method: "POST",
    headers: {
      Authorization: "Basic " + btoa(`${id}:${secret}`),
      "Content-Type": "application/x-www-form-urlencoded",
    },
    body: "grant_type=client_credentials",
  });
  if (!res.ok) throw new Error(`PayPal login failed (${res.status}).`);
  return (await res.json()).access_token;
}

async function paypal(path: string, init: RequestInit = {}) {
  const token = await paypalToken();
  const res = await fetch(`${paypalBase()}${path}`, {
    ...init,
    headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json", ...(init.headers ?? {}) },
  });
  const text = await res.text();
  let body: any = {};
  try { body = text ? JSON.parse(text) : {}; } catch { body = { raw: text }; }
  return { status: res.status, body };
}

const money = (n: number) => (Math.round(n * 100) / 100).toFixed(2);

function usedPromoIds(raw: unknown): string[] {
  if (Array.isArray(raw)) return raw.map(String);
  if (typeof raw === "string") {
    try { const v = JSON.parse(raw); if (Array.isArray(v)) return v.map(String); } catch { /* ignore */ }
  }
  return [];
}

async function getUser(req: Request) {
  const token = (req.headers.get("Authorization") ?? "").replace(/^Bearer\s+/i, "");
  if (!token) throw new UserError("Please log in again.");
  const { data, error } = await admin.auth.getUser(token);
  if (error || !data.user) throw new UserError("Your session has expired. Please log in again.");
  return data.user;
}

// ---------------------------------------------------------------- create
async function createOrder(userId: string, input: any) {
  const serviceId = String(input.service_id ?? "");
  if (!serviceId) throw new UserError("No course selected.");

  const { data: service } = await admin.from("Services").select("*").eq("id", serviceId).maybeSingle();
  if (!service) throw new UserError("This course is no longer available.");

  // Price and discount are decided here, never by the browser.
  let price = Number(service.price) || 0;
  let promoId: string | null = null;
  const code = String(input.promo_code ?? "").trim().toUpperCase();
  if (code) {
    const { data: promo } = await admin.from("promo_codes")
      .select("*").eq("code", code).eq("is_active", true).limit(1).maybeSingle();
    if (!promo) throw new UserError("Invalid or expired promo code.");
    const { data: profile } = await admin.from("profiles").select("used_promos").eq("id", userId).maybeSingle();
    if (usedPromoIds(profile?.used_promos).includes(String(promo.id))) {
      throw new UserError("You have already used this promo code.");
    }
    // A code takes off a percentage (discount_percent) or, without one, dollars (discount).
    const percent = Number(promo.discount_percent) || 0;
    price = percent > 0
      ? Math.round(price * (100 - Math.min(percent, 100))) / 100
      : Math.max(0, price - (Number(promo.discount) || 0));
    promoId = String(promo.id);
  }

  // Credits (1 credit = 1 dollar) pay first, PayPal the rest.
  let credits = 0;
  if (input.use_credits === true && price > 0) {
    const { data: balance, error } = await admin.rpc("credit_balance", { p_user_id: userId });
    if (error) throw new Error(`Could not read your credits: ${error.message}`);
    credits = Number(money(Math.max(0, Math.min(Number(balance) || 0, price))));
  }
  const amount = money(price - credits);

  // Remember the chosen time, so it can be booked without the browser.
  const lesson: Record<string, string> = {};
  if (input.lesson_date && input.lesson_time) {
    const date = String(input.lesson_date);
    const time = String(input.lesson_time).slice(0, 5);
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date) || !/^\d{1,2}:\d{2}$/.test(time)) throw new UserError("Invalid lesson time.");
    lesson.lesson_date = date;
    lesson.lesson_time = time;
  }

  const { data: payment, error } = await admin.from("payments")
    .insert({ user_id: userId, service_id: serviceId, promo_id: promoId, amount, currency: CURRENCY, ...lesson,
      ...(credits > 0 ? { credits_used: credits } : {}) })
    .select().single();
  if (error) throw new Error(`Could not start payment: ${error.message}`);

  // Nothing left to pay after the discount and credits.
  if (Number(amount) === 0) {
    await takeCredits(payment);
    return { ok: true, ...(await finish(payment, null, 0)) };
  }

  // Only send students back to our own site.
  const allowed = (Deno.env.get("ALLOWED_ORIGINS") ?? DEFAULT_ORIGINS).split(",").map((s) => s.trim());
  let base: URL;
  try { base = new URL(String(input.return_base ?? "")); } catch { throw new UserError("Invalid return address."); }
  if (!allowed.includes(base.origin)) throw new UserError("Payments are not allowed from this address.");
  const returnBase = `${base.origin}${base.pathname}`;

  const { status, body } = await paypal("/v2/checkout/orders", {
    method: "POST",
    headers: { "PayPal-Request-Id": payment.id },
    body: JSON.stringify({
      intent: "CAPTURE",
      purchase_units: [{
        reference_id: payment.id,
        custom_id: payment.id,
        description: String(service.course_name ?? "Lessons").slice(0, 120),
        amount: { currency_code: CURRENCY, value: amount },
      }],
      payment_source: {
        paypal: {
          experience_context: {
            brand_name: "Zeituna",
            user_action: "PAY_NOW",
            shipping_preference: "NO_SHIPPING",
            return_url: `${returnBase}?payment=success`,
            cancel_url: `${returnBase}?payment=cancelled`,
          },
        },
      },
    }),
  });
  if (status >= 300) {
    await admin.from("payments").update({ status: "failed" }).eq("id", payment.id);
    throw new Error(`PayPal could not create the order (${status}): ${JSON.stringify(body).slice(0, 300)}`);
  }

  // Without the saved order number we could never finish this payment, so
  // stop here rather than send the student to pay.
  const { error: saveError } = await admin.from("payments").update({ paypal_order_id: body.id }).eq("id", payment.id);
  if (saveError) throw new Error(`Could not start payment: ${saveError.message}`);
  const approve = (body.links ?? []).find((l: any) => l.rel === "payer-action" || l.rel === "approve");
  if (!approve) throw new Error("PayPal did not return a payment page.");
  return { ok: true, approve_url: approve.href };
}

// --------------------------------------------------------------- capture
type Finished = { booking_id: string; lesson_id?: string | null; lesson_error?: string | null };

const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));
const orderPath = (orderId: string) => `/v2/checkout/orders/${encodeURIComponent(orderId)}`;

// Takes the money for an approved order and saves what was bought. Safe to
// call several times, also at the same moment (student returning while PayPal
// notifies us): the money is taken once and the package is created once.
async function settle(payment: any): Promise<Finished> {
  if (payment.status === "completed") return await bookSavedTime(payment, payment.booking_id);

  let { status, body } = await paypal(orderPath(payment.paypal_order_id));
  if (status >= 300) throw new Error(`PayPal could not find the order (${status}).`);

  if (body.status !== "COMPLETED") {
    // Check before taking money: the same promo code may have been used in another purchase.
    if (payment.promo_id) {
      const { data: profile } = await admin.from("profiles").select("used_promos").eq("id", payment.user_id).maybeSingle();
      if (usedPromoIds(profile?.used_promos).includes(String(payment.promo_id))) {
        await markFailed(payment.id);
        throw new UserError("This promo code was already used for another purchase. You have not been charged.");
      }
    }

    await takeCredits(payment);

    ({ status, body } = await paypal(`${orderPath(payment.paypal_order_id)}/capture`, {
      method: "POST",
      headers: { "PayPal-Request-Id": `capture-${payment.id}`, Prefer: "return=representation" },
    }));
    if (status >= 300) {
      const problem = JSON.stringify(body);
      if (problem.includes("INSTRUMENT_DECLINED")) {
        await giveCreditsBack(payment);
        throw new UserError("PayPal declined the payment. Please try again with another payment method.");
      }
      if (problem.includes("ORDER_NOT_APPROVED")) {
        await giveCreditsBack(payment);
        throw new UserError("The payment was not finished on PayPal. You have not been charged.");
      }
      // Another request may be taking the money right now: look at the result.
      for (let i = 0; i < 3 && body.status !== "COMPLETED"; i++) {
        if (i > 0) await sleep(1500);
        ({ body } = await paypal(orderPath(payment.paypal_order_id)));
      }
      if (body.status !== "COMPLETED") {
        // A clear refusal: no money moved. After a server error we cannot know, so the credits wait.
        if (status < 500) await giveCreditsBack(payment);
        throw new Error(`PayPal could not complete the payment (${status}): ${problem.slice(0, 300)}`);
      }
    }
  }

  const unit = body.purchase_units?.[0];
  const captures: any[] = unit?.payments?.captures ?? [];
  const capture = captures.find((c) => c.status === "COMPLETED");
  if (!capture) {
    if (captures.some((c) => c.status === "PENDING")) {
      throw new UserError("PayPal is still processing this payment. Your package will appear on your dashboard when it is done.");
    }
    await giveCreditsBack(payment);
    throw new UserError("PayPal has not confirmed this payment. If money was taken, please contact us.");
  }
  if (capture.amount?.currency_code !== CURRENCY || (unit.custom_id && unit.custom_id !== payment.id)) {
    await markFailed(payment.id);
    await giveCreditsBack(payment);
    throw new Error("The PayPal payment does not match this order.");
  }
  return await finish(payment, capture.id, Number(capture.amount.value));
}

async function markFailed(paymentId: string) {
  await admin.from("payments").update({ status: "failed" }).eq("id", paymentId).eq("status", "created");
}

// Takes the credits just before the money, so they cannot be spent twice.
async function takeCredits(payment: any) {
  if (!(Number(payment.credits_used) > 0)) return;
  const { data: taken, error } = await admin.rpc("reserve_credits", { p_payment_id: payment.id });
  if (error) throw new Error(`Could not use your credits: ${error.message}`);
  if (!taken) {
    await markFailed(payment.id);
    throw new UserError("Your credits were already used for another purchase. You have not been charged.");
  }
}

async function giveCreditsBack(payment: any) {
  if (!(Number(payment.credits_used) > 0)) return;
  const { error } = await admin.rpc("release_credits", { p_payment_id: payment.id });
  if (error) console.error("release_credits:", payment.id, error.message);
}

async function finish(payment: any, captureId: string | null, amount: number): Promise<Finished> {
  return await bookSavedTime(payment, await completePayment(payment.id, captureId, amount));
}

// The package is already safe here, so a problem with the time never fails the purchase.
async function bookSavedTime(payment: any, bookingId: string): Promise<Finished> {
  if (!payment.lesson_date) return { booking_id: bookingId };
  const { data, error } = await admin.rpc("book_paid_lesson", { p_payment_id: payment.id });
  if (error) {
    console.error("book_paid_lesson:", error.message);
    return { booking_id: bookingId };
  }
  return { booking_id: bookingId, lesson_id: data?.lesson_id ?? null, lesson_error: data?.lesson_error ?? null };
}

async function captureOrder(userId: string, input: any) {
  const orderId = String(input.order_id ?? "");
  if (!orderId) throw new UserError("Missing PayPal order.");
  const { data: payment } = await admin.from("payments").select("*").eq("paypal_order_id", orderId).maybeSingle();
  if (!payment || payment.user_id !== userId) throw new UserError("This payment could not be found.");
  return { ok: true, ...(await settle(payment)) };
}

// Finishes a payment without the student present. Returns null when there is
// nothing to finish (for example, the student never approved it).
async function settleInBackground(payment: any): Promise<Finished | null> {
  if (payment.status === "created") {
    const { status, body } = await paypal(orderPath(payment.paypal_order_id));
    if (status === 404) {   // PayPal forgets orders that were never paid
      await markFailed(payment.id);
      await giveCreditsBack(payment);
      return null;
    }
    if (status >= 300) throw new Error(`PayPal could not read the order (${status}).`);
    if (body.status !== "APPROVED" && body.status !== "COMPLETED") return null;

    // If the student gave up and bought the same course again, do not charge twice.
    if (body.status === "APPROVED") {
      const { data: newer } = await admin.from("payments").select("id")
        .eq("user_id", payment.user_id).eq("service_id", payment.service_id)
        .eq("status", "completed").gt("created_at", payment.created_at).limit(1);
      if (newer?.length) {
        await markFailed(payment.id);
        await giveCreditsBack(payment);
        return null;
      }
    }
  } else if (payment.status !== "completed") {
    return null;
  }
  return await settle(payment);
}

// --------------------------------------------------------------- recover
async function recoverPayments(userId: string) {
  const since = new Date(Date.now() - 7 * 24 * 3600 * 1000).toISOString();
  const { data: open } = await admin.from("payments").select("*")
    .eq("user_id", userId).eq("status", "created").gt("created_at", since)
    .not("paypal_order_id", "is", null)
    .order("created_at", { ascending: false }).limit(5);
  const recovered: Finished[] = [];
  for (const payment of open ?? []) {
    try {
      const done = await settleInBackground(payment);
      if (done) recovered.push(done);
    } catch (e) {
      console.error("recover:", payment.id, e instanceof Error ? e.message : String(e));
    }
  }
  return { ok: true, recovered };
}

// ------------------------------------------------- notification from PayPal
async function paypalNotification(event: any) {
  const type = String(event?.event_type ?? "");
  const orderId = type === "CHECKOUT.ORDER.APPROVED"
    ? event.resource?.id
    : type === "PAYMENT.CAPTURE.COMPLETED"
    ? event.resource?.supplementary_data?.related_ids?.order_id
    : null;
  if (!orderId) return reply({ ok: true, ignored: true });

  const { data: payment, error } = await admin.from("payments").select("*")
    .eq("paypal_order_id", String(orderId)).maybeSingle();
  if (error) return reply({ ok: false }, 500);
  if (!payment) return reply({ ok: true, ignored: true });

  try {
    const done = await settleInBackground(payment);
    if (done && payment.lesson_date && !done.lesson_id && !done.lesson_error) {
      throw new Error("The package is saved but the lesson time is not booked yet.");
    }
    return reply({ ok: true });
  } catch (e) {
    console.error("paypal notification:", payment.id, e instanceof Error ? e.message : String(e));
    // An error status makes PayPal send the notification again later.
    return e instanceof UserError ? reply({ ok: true }) : reply({ ok: false }, 500);
  }
}

async function completePayment(paymentId: string, captureId: string | null, amount: number) {
  const { data, error } = await admin.rpc("complete_payment", {
    p_payment_id: paymentId,
    p_capture_id: captureId,
    p_captured_amount: amount,
  });
  if (error) throw new Error(`Payment received but the package could not be saved: ${error.message}`);
  return data as string;
}

// ------------------------------------------------------------------ main
Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  try {
    const input = await req.json().catch(() => ({}));
    if (input?.event_type) return await paypalNotification(input);

    const user = await getUser(req);
    if (input.action === "create") return reply(await createOrder(user.id, input));
    if (input.action === "capture") return reply(await captureOrder(user.id, input));
    if (input.action === "recover") return reply(await recoverPayments(user.id));
    return reply({ ok: false, error: "Unknown action." });
  } catch (e) {
    const message = e instanceof Error ? e.message : String(e);
    console.error("paypal function:", message);
    return reply({
      ok: false,
      error: e instanceof UserError ? message : `Something went wrong with the payment. ${message}`,
    });
  }
});
