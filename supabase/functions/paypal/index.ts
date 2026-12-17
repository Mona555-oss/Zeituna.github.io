// Supabase Edge Function "paypal"
//
// The only place that talks to PayPal and the only way a paid package is
// created. The website calls it with the logged-in user's token.
//
//   { action: "create",  service_id, promo_code?, return_base }
//       -> { ok: true, approve_url }           (send the student to PayPal)
//       -> { ok: true, booking_id }            (price was 0: package created)
//   { action: "capture", order_id }
//       -> { ok: true, booking_id }            (PayPal confirmed: package created)
//   Any problem -> { ok: false, error: "plain message" }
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

const reply = (body: Record<string, unknown>) =>
  new Response(JSON.stringify(body), {
    status: 200,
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
      .select("id, discount, is_active").eq("code", code).eq("is_active", true).limit(1).maybeSingle();
    if (!promo) throw new UserError("Invalid or expired promo code.");
    const { data: profile } = await admin.from("profiles").select("used_promos").eq("id", userId).maybeSingle();
    if (usedPromoIds(profile?.used_promos).includes(String(promo.id))) {
      throw new UserError("You have already used this promo code.");
    }
    price = Math.max(0, price - (Number(promo.discount) || 0));
    promoId = String(promo.id);
  }
  const amount = money(price);

  const { data: payment, error } = await admin.from("payments")
    .insert({ user_id: userId, service_id: serviceId, promo_id: promoId, amount, currency: CURRENCY })
    .select().single();
  if (error) throw new Error(`Could not start payment: ${error.message}`);

  // Fully discounted: nothing to pay.
  if (Number(amount) === 0) {
    const bookingId = await completePayment(payment.id, null, 0);
    return { ok: true, booking_id: bookingId };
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

  await admin.from("payments").update({ paypal_order_id: body.id }).eq("id", payment.id);
  const approve = (body.links ?? []).find((l: any) => l.rel === "payer-action" || l.rel === "approve");
  if (!approve) throw new Error("PayPal did not return a payment page.");
  return { ok: true, approve_url: approve.href };
}

// --------------------------------------------------------------- capture
async function captureOrder(userId: string, input: any) {
  const orderId = String(input.order_id ?? "");
  if (!orderId) throw new UserError("Missing PayPal order.");

  const { data: payment } = await admin.from("payments").select("*").eq("paypal_order_id", orderId).maybeSingle();
  if (!payment || payment.user_id !== userId) throw new UserError("This payment could not be found.");
  if (payment.status === "completed") return { ok: true, booking_id: payment.booking_id };

  // Take the money. If it was already taken (page reloaded), read the order instead.
  let { status, body } = await paypal(`/v2/checkout/orders/${encodeURIComponent(orderId)}/capture`, {
    method: "POST",
    headers: { "PayPal-Request-Id": `capture-${payment.id}` },
  });
  if (status === 422 && JSON.stringify(body).includes("ORDER_ALREADY_CAPTURED")) {
    ({ status, body } = await paypal(`/v2/checkout/orders/${encodeURIComponent(orderId)}`));
  }
  if (status >= 300) {
    if (JSON.stringify(body).includes("INSTRUMENT_DECLINED")) {
      throw new UserError("PayPal declined the payment. Please try again with another payment method.");
    }
    throw new Error(`PayPal could not complete the payment (${status}): ${JSON.stringify(body).slice(0, 300)}`);
  }

  const unit = body.purchase_units?.[0];
  const capture = unit?.payments?.captures?.[0];
  const paidOk = body.status === "COMPLETED" && capture?.status === "COMPLETED";
  if (!paidOk) {
    throw new UserError("PayPal has not confirmed this payment yet. If money was taken, please contact us.");
  }
  if (capture.amount?.currency_code !== CURRENCY || (unit.custom_id && unit.custom_id !== payment.id)) {
    await admin.from("payments").update({ status: "failed" }).eq("id", payment.id);
    throw new Error("The PayPal payment does not match this order.");
  }

  const bookingId = await completePayment(payment.id, capture.id, Number(capture.amount.value));
  return { ok: true, booking_id: bookingId };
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
    const user = await getUser(req);
    const input = await req.json().catch(() => ({}));
    if (input.action === "create") return reply(await createOrder(user.id, input));
    if (input.action === "capture") return reply(await captureOrder(user.id, input));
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
