// Supabase Edge Function "lesson-emails"
//
// Sends the emails waiting in the lesson_emails table through Resend
// (resend.com). The database calls it when a lesson is booked or cancelled,
// when a lesson reminder is due (a day and an hour before), and every 5 minutes
// while something is waiting. It takes no input, so
// calling it can only send what is already waiting, and each email once.
//
// Secrets (Supabase -> Edge Functions -> Secrets):
//   RESEND_API_KEY   from resend.com -> API Keys
//   EMAIL_FROM       optional, default "Zeituna <lessons@zeitun-a.com>"
//   EMAIL_REPLY_TO   optional, an inbox for replies. Without it, the emails
//                    ask people not to reply.
// SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are provided automatically.

import { createClient } from "npm:@supabase/supabase-js@2";

const SITE = "https://zeitun-a.com";
const FALLBACK_TZ = "Europe/Madrid";

const admin = createClient(
  Deno.env.get("SUPABASE_URL")!,
  Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
  { auth: { persistSession: false } },
);

type Waiting = {
  id: string;
  lesson_id: string;
  event: "booked" | "cancelled" | "reminder" | "soon";
  recipient: "student" | "teacher";
  cancelled_by: "student" | "teacher" | null;
  attempts: number;
  lesson_starts_at: string | null;   // reminders only: the start time they were made for
};

const reply = (body: Record<string, unknown>) =>
  new Response(JSON.stringify(body), { headers: { "Content-Type": "application/json" } });

const escapeHtml = (s: string) =>
  s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");

// Names and course titles go into the subject, which must stay on one line.
const oneLine = (s: unknown) => String(s ?? "").replace(/\s+/g, " ").trim().slice(0, 120);

function validZone(tz: unknown): string | null {
  if (typeof tz !== "string" || !tz.trim()) return null;
  try {
    new Intl.DateTimeFormat("en-GB", { timeZone: tz.trim() });
    return tz.trim();
  } catch {
    return null;
  }
}

function when(start: Date, end: Date | null, tz: string) {
  const day = new Intl.DateTimeFormat("en-GB", {
    timeZone: tz, weekday: "long", day: "numeric", month: "long", year: "numeric",
  }).format(start);
  const clock = new Intl.DateTimeFormat("en-GB", { timeZone: tz, hour: "2-digit", minute: "2-digit", hourCycle: "h23" });
  const zone = tz.split("/").pop()!.replace(/_/g, " ");
  return { day, time: clock.format(start) + (end ? ` – ${clock.format(end)}` : ""), zone: `${zone} time` };
}

async function emailOf(profile: any): Promise<string | null> {
  if (!profile?.id) return null;
  const { data } = await admin.auth.admin.getUserById(String(profile.id));
  return data?.user?.email ?? profile.email ?? null;
}

// The teacher's Zoom or Google Meet link. Null when there is none, so an email is never held back.
async function lessonLink(teacherId: unknown): Promise<string | null> {
  if (!teacherId) return null;
  const { data, error } = await admin.from("lesson_links").select("url").eq("teacher_id", String(teacherId)).maybeSingle();
  if (error) console.error("lesson link:", error.message);
  return typeof data?.url === "string" && data.url.startsWith("https://") ? data.url : null;
}

async function build(mail: Waiting) {
  const { data: lesson, error } = await admin.from("Bookings").select("*").eq("id", mail.lesson_id).maybeSingle();
  if (error) throw new Error(error.message);
  if (!lesson) return null;
  if ((mail.event === "reminder" || mail.event === "soon") && (lesson.status !== "scheduled" || new Date(lesson.starts_at) <= new Date() ||
      (mail.lesson_starts_at && new Date(lesson.starts_at).getTime() !== new Date(mail.lesson_starts_at).getTime()))) {
    return "skip";   // cancelled, moved or already started: no reminder
  }

  const { data: student } = await admin.from("profiles").select("id, email, full_name, time_zone")
    .eq("id", lesson.user_id).maybeSingle();
  const { data: teacher } = await admin.from("profiles").select("id, email, full_name, time_zone")
    .eq("role", "teacher").eq("bookitit_agenda_id", lesson.bookitit_agenda_id).limit(1).maybeSingle();
  const { data: service } = await admin.from("Services").select("course_name").eq("id", lesson.service_id).maybeSingle();

  const toTeacher = mail.recipient === "teacher";
  const to = toTeacher ? await emailOf(teacher) : (await emailOf(student)) ?? lesson.email;
  if (!to) return null;

  const teacherZone = validZone(lesson.teacher_time_zone) ?? validZone(teacher?.time_zone) ?? FALLBACK_TZ;
  const zone = toTeacher ? teacherZone : validZone(student?.time_zone) ?? teacherZone;
  const t = when(new Date(lesson.starts_at), lesson.ends_at ? new Date(lesson.ends_at) : null, zone);

  const course = oneLine(service?.course_name) || "Lesson";
  const studentName = oneLine(student?.full_name ?? lesson.student_name) || "A student";
  const teacherName = oneLine(teacher?.full_name) || "your teacher";
  const me = toTeacher ? oneLine(teacher?.full_name) : oneLine(student?.full_name ?? lesson.student_name);
  const reason = mail.event === "cancelled" ? String(lesson.unschedule_reason ?? "").trim().slice(0, 500) : "";

  const booked = mail.event === "booked";
  const soon = mail.event === "soon";
  const reminder = mail.event === "reminder" || soon;
  const link = mail.event === "cancelled" ? null : await lessonLink(teacher?.id);
  const place = link?.startsWith("https://meet.google.com/") ? "Google Meet" : "Zoom";
  const title = soon ? "Your lesson starts soon" : reminder ? "Lesson reminder" : booked ? (toTeacher ? "New lesson booked" : "Your lesson is booked") : "Lesson cancelled";
  let intro: string;
  if (soon) {
    intro = toTeacher ? `Your lesson with ${studentName} starts in less than an hour.` : `Your lesson with ${teacherName} starts in less than an hour.`;
  } else if (reminder) {
    intro = toTeacher ? `You have a lesson with ${studentName} soon.` : `This is a reminder of your lesson with ${teacherName}.`;
  } else if (booked) {
    intro = toTeacher ? `${studentName} booked a lesson with you.` : `Your lesson with ${teacherName} is confirmed.`;
  } else if (mail.cancelled_by === mail.recipient) {
    intro = toTeacher ? `You cancelled your lesson with ${studentName}.` : `You cancelled your lesson with ${teacherName}.`;
  } else {
    intro = toTeacher ? `${studentName} cancelled this lesson.` : `${teacherName} cancelled this lesson.`.replace(/^your/, "Your");
  }
  const credits = Number(lesson.cancel_credits) || 0;
  const returned = lesson.cancel_result === "half"
    ? (credits > 0
      ? `You received ${credits.toFixed(2)} credits, worth $${credits.toFixed(2)} towards your next purchase.`
      : "This lesson cost nothing, so there are no credits to return.")
    : lesson.cancel_result === "none"
    ? "It was cancelled shortly before the start, so the lesson is not returned."
    : "The lesson is back in your course. You can choose a new time on your dashboard.";
  const closing = link && !toTeacher
    ? `The lesson is on ${place}. When it is time, click "Join the lesson" and wait a moment until your teacher lets you in. Have your camera and microphone ready.` +
      (soon ? "" : " If you cannot come, please unschedule the lesson on your dashboard as soon as possible.")
    : reminder
    ? (toTeacher
      ? "You can see all your lessons on your dashboard."
      : "The lesson is on Google Meet, unless you agreed on Zoom with your teacher. Have your camera and microphone ready. If you cannot come, please unschedule the lesson on your dashboard as soon as possible.")
    : booked
    ? (toTeacher ? "You can see all your lessons on your dashboard." : "You can see or unschedule your lesson on your dashboard.")
    : (toTeacher ? "This time is free again in your calendar." : returned);

  const rows: [string, string][] = [["Course", course], ["Date", t.day], ["Time", `${t.time} (${t.zone})`]];
  rows.push(toTeacher ? ["Student", studentName] : ["Teacher", oneLine(teacher?.full_name) || "Zeituna"]);
  if (reason) rows.push(["Reason", reason]);

  const footer = Deno.env.get("EMAIL_REPLY_TO") ? "" : "This is an automatic email. Please do not reply.";
  const hello = me ? `Hello ${me},` : "Hello,";
  const text = [hello, "", intro, "", ...rows.map(([k, v]) => `${k}: ${v}`), "", ...(link ? [`Join the lesson: ${link}`, ""] : []), closing, SITE, "", "Zeituna", ...(footer ? ["", footer] : [])].join("\n");
  const html = `<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"></head><body style="margin:0;background:#FFFBF0;font-family:Arial,Helvetica,sans-serif;color:#333">
<div style="max-width:520px;margin:0 auto;padding:24px">
<div style="background:#fff;border:1px solid #e6e2d3;border-radius:12px;padding:24px">
<h1 style="margin:0 0 16px;font-size:22px;color:#556B2F">${escapeHtml(title)}</h1>
<p style="margin:0 0 8px">${escapeHtml(hello)}</p>
<p style="margin:0 0 16px">${escapeHtml(intro)}</p>
<table role="presentation" style="width:100%;border-collapse:collapse;margin:0 0 16px">
${rows.map(([k, v]) => `<tr><td style="padding:6px 12px 6px 0;color:#777;vertical-align:top">${k}</td><td style="padding:6px 0;font-weight:bold">${escapeHtml(v)}</td></tr>`).join("\n")}
</table>${link ? `
<p style="margin:0 0 12px"><a href="${escapeHtml(link)}" style="display:inline-block;background:#556B2F;color:#fff;text-decoration:none;padding:16px 28px;border-radius:8px;font-size:18px;font-weight:bold">Join the lesson</a></p>
<p style="margin:0 0 16px;font-size:14px;color:#777;word-break:break-all">Or open this link: <a href="${escapeHtml(link)}" style="color:#556B2F">${escapeHtml(link)}</a></p>` : ""}
<p style="margin:0 0 20px">${escapeHtml(closing)}</p>
<a href="${SITE}" style="${link ? "color:#556B2F" : "display:inline-block;background:#556B2F;color:#fff;text-decoration:none;padding:12px 20px;border-radius:8px;font-weight:bold"}">Open Zeituna</a>
</div>${footer ? `\n<p style="margin:16px 0 0;text-align:center;font-size:12px;color:#777">${footer}</p>` : ""}
</div></body></html>`;

  const shortDay = new Intl.DateTimeFormat("en-GB", { timeZone: zone, day: "numeric", month: "short" }).format(new Date(lesson.starts_at));
  return { to, subject: `${title}: ${course}, ${shortDay} ${t.time.slice(0, 5)}`, html, text };
}

async function send(mail: Waiting, apiKey: string) {
  const message = await build(mail);
  if (message === "skip") return "skipped: the lesson was cancelled, moved or has started";
  if (!message) return "failed: no lesson or no email address";
  const replyTo = Deno.env.get("EMAIL_REPLY_TO");
  const res = await fetch("https://api.resend.com/emails", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type": "application/json",
      "Idempotency-Key": `lesson-email-${mail.id}`,   // a repeated try never sends twice
    },
    body: JSON.stringify({
      from: Deno.env.get("EMAIL_FROM") || "Zeituna <lessons@zeitun-a.com>",
      to: [message.to],
      subject: message.subject,
      html: message.html,
      text: message.text,
      ...(replyTo ? { reply_to: replyTo } : {}),
    }),
  });
  if (!res.ok) throw new Error(`Resend ${res.status}: ${(await res.text()).slice(0, 300)}`);
  return null;
}

Deno.serve(async () => {
  const apiKey = Deno.env.get("RESEND_API_KEY");
  if (!apiKey) return reply({ ok: false, error: "RESEND_API_KEY is not set up." });

  const { data, error } = await admin.rpc("claim_lesson_emails");
  if (error) {
    console.error("claim_lesson_emails:", error.message);
    return reply({ ok: false, error: "Could not read waiting emails." });
  }

  let sent = 0, problems = 0;
  for (const mail of (data ?? []) as Waiting[]) {
    let update: Record<string, unknown>;
    try {
      const givenUp = await send(mail, apiKey);
      update = givenUp
        ? { status: "failed", last_error: givenUp }
        : { status: "sent", sent_at: new Date().toISOString(), last_error: null };
      givenUp ? problems++ : sent++;
    } catch (e) {
      problems++;
      const message = e instanceof Error ? e.message : String(e);
      console.error("lesson email:", mail.id, message);
      update = { status: mail.attempts >= 5 ? "failed" : "waiting", last_error: message };
    }
    const { error: saveError } = await admin.from("lesson_emails").update(update).eq("id", mail.id);
    if (saveError) console.error("lesson email status:", mail.id, saveError.message);
    await new Promise((r) => setTimeout(r, 600));   // stay under Resend's requests-per-second limit
  }
  return reply({ ok: true, sent, problems });
});
