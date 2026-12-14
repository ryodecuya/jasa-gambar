/**
 * Cloud Functions: rekber (escrow) dengan Midtrans + saldo pekerja + tarik saldo otomatis.
 *
 * Alur dana:
 * 1. Pemberi kerja memilih penawaran -> proyek "menunggu_pembayaran".
 * 2. createEscrowPayment membuat transaksi Midtrans Snap (QRIS, VA, e-wallet, kartu)
 *    sebesar harga + biaya layanan platform.
 * 3. Notifikasi Midtrans (diverifikasi ulang ke API status Midtrans) -> dana DITAHAN,
 *    proyek otomatis "dikerjakan".
 * 4. Pemberi kerja mengonfirmasi hasil -> releaseEscrow: proyek "selesai", dan nilai
 *    kesepakatan langsung masuk ke SALDO pekerja di aplikasi (wallets/{uid}).
 * 5. Pekerja menekan "Tarik saldo" -> requestWithdrawal mengirim dana ke rekening pekerja
 *    lewat Midtrans Payouts (dulu Iris) secara otomatis. Jika kunci Payouts belum diisi,
 *    penarikan masuk antrean untuk ditransfer manual oleh admin.
 *
 * Tidak ada langkah yang butuh campur tangan admin selama Midtrans Payouts aktif.
 */
const crypto = require("crypto");
const { onCall, onRequest, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { setGlobalOptions, logger } = require("firebase-functions/v2");
const { defineSecret, defineString } = require("firebase-functions/params");
const admin = require("firebase-admin");
const midtransClient = require("midtrans-client");

admin.initializeApp();
const db = admin.firestore();
const FieldValue = admin.firestore.FieldValue;

// Jakarta. Harus sama dengan Repo.REGION di aplikasi Android.
// cpu "gcf_gen1" (CPU pecahan) + maxInstances kecil: hemat kuota CPU Cloud Run per region,
// supaya deploy 20+ fungsi tidak gagal "Quota exceeded for total allowable CPU".
setGlobalOptions({ region: "asia-southeast2", maxInstances: 3, cpu: "gcf_gen1", memory: "256MiB" });

// Kunci Midtrans (Dashboard > Settings > Access Keys).
const MIDTRANS_SERVER_KEY = defineSecret("MIDTRANS_SERVER_KEY");
// Kunci Midtrans Payouts (Dashboard Payouts > Settings). Isi "-" jika Payouts belum aktif.
const PAYOUT_CREATOR_KEY = defineSecret("PAYOUT_CREATOR_KEY");
const PAYOUT_APPROVER_KEY = defineSecret("PAYOUT_APPROVER_KEY");
// Merchant key Payouts, untuk memeriksa tanda tangan notifikasi Payouts. Isi "-" jika belum ada.
const PAYOUT_MERCHANT_KEY = defineSecret("PAYOUT_MERCHANT_KEY");

const MIDTRANS_PRODUCTION = defineString("MIDTRANS_PRODUCTION", { default: "false" });
const PLATFORM_FEE_PERCENT = defineString("PLATFORM_FEE_PERCENT", { default: "5" });
const MIN_WITHDRAWAL = defineString("MIN_WITHDRAWAL", { default: "50000" });
const ADMIN_UIDS = defineString("ADMIN_UIDS", { default: "" });
const APP_RETURN_URL = defineString("APP_RETURN_URL", { default: "https://example.com/bayar-selesai.html" });

const isProd = () => MIDTRANS_PRODUCTION.value() === "true";

// Batas waktu perlindungan dana.
const DAY = 24 * 60 * 60 * 1000;
const AUTO_ACCEPT_DAYS = 7;     // hasil diterima otomatis bila pemberi kerja diam
const PAY_DEADLINE_DAYS = 3;    // proyek dibuka lagi bila dana rekber tidak disetor
const MAX_REVISIONS = 3;        // setelah itu pilihan berikutnya: sengketa

function isAdmin(uid) {
  return ADMIN_UIDS.value().split(",").map((x) => x.trim()).filter(Boolean).includes(uid);
}
const hasKey = (s) => { const v = (s.value() || "").trim(); return v && v !== "-"; };

function snap() {
  return new midtransClient.Snap({ isProduction: isProd(), serverKey: MIDTRANS_SERVER_KEY.value() });
}
function iris(key) {
  return new midtransClient.Iris({ isProduction: isProd(), serverKey: key.value() });
}
function payoutsEnabled() {
  return hasKey(PAYOUT_CREATOR_KEY) && hasKey(PAYOUT_APPROVER_KEY);
}

function requireAuth(req) {
  const uid = req.auth && req.auth.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Silakan masuk terlebih dahulu.");
  return uid;
}

async function loadProject(projectId) {
  const id = String(projectId || "");
  if (!/^[A-Za-z0-9_-]{1,64}$/.test(id)) throw new HttpsError("invalid-argument", "Proyek tidak valid.");
  const ref = db.doc(`projects/${id}`);
  const snapDoc = await ref.get();
  if (!snapDoc.exists) throw new HttpsError("not-found", "Proyek tidak ditemukan.");
  return { ref, p: snapDoc.data() };
}

/** Pesan otomatis di chat antara pemberi kerja dan pekerja. */
async function systemMessage(p, projectId, text, to = "") {
  if (!p.ownerId || !p.freelancerId) return;
  const members = [p.ownerId, p.freelancerId].sort();
  const chat = db.doc(`chats/${members.join("_")}`);
  const now = Date.now();
  await chat.set({ members, lastText: text.slice(0, 200), lastAt: now, lastFrom: "system", projectId }, { merge: true });
  await chat.collection("messages").add({ from: "system", text, projectId, at: now, file: null, event: true, to });
}

const rupiah = (n) => "Rp " + Math.round(n).toString().replace(/\B(?=(\d{3})+(?!\d))/g, ".");

// ---------------------------------------------------------------------------
// Pembayaran rekber (Midtrans Snap)
// ---------------------------------------------------------------------------

function isPaidStatus(s) {
  return s && (s.transaction_status === "settlement" ||
    (s.transaction_status === "capture" && (!s.fraud_status || s.fraud_status === "accept")));
}

/** Menandai dana rekber sudah masuk. Aman dipanggil berulang. */
async function markPaid(ref, orderId) {
  const changed = await db.runTransaction(async (tx) => {
    const d = await tx.get(ref);
    const p = d.data();
    if (!p || !p.escrow || p.escrow.status !== "menunggu_bayar" || p.escrow.orderId !== orderId) return null;
    const now = Date.now();
    tx.update(ref, { "escrow.status": "ditahan", "escrow.paidAt": now, status: "dikerjakan", startedAt: now, updatedAt: now });
    return p;
  });
  if (changed) {
    await systemMessage(changed, ref.id, `Dana rekber untuk "${changed.title}" sudah masuk. Pekerjaan bisa dimulai.`);
    logger.info("Rekber dibayar", { projectId: ref.id, orderId });
  }
  return !!changed;
}

exports.createEscrowPayment = onCall({ secrets: [MIDTRANS_SERVER_KEY] }, async (req) => {
  const uid = requireAuth(req);
  const { ref, p } = await loadProject(req.data && req.data.projectId);
  if (p.ownerId !== uid) throw new HttpsError("permission-denied", "Hanya pemberi kerja proyek ini yang bisa membayar.");
  if (p.status !== "menunggu_pembayaran") throw new HttpsError("failed-precondition", "Proyek ini tidak sedang menunggu pembayaran.");
  const chosenAt = p.chosenAt || p.updatedAt || 0;
  if (chosenAt && Date.now() - chosenAt > PAY_DEADLINE_DAYS * DAY) {
    throw new HttpsError("deadline-exceeded", `Batas waktu pembayaran ${PAY_DEADLINE_DAYS} hari sudah lewat. Proyek akan dibuka lagi untuk penawaran.`);
  }

  const e = p.escrow || {};
  if (e.status === "menunggu_bayar" && e.link && e.expiredAt > Date.now() + 10 * 60 * 1000) return { link: e.link };

  const [userSnap, privSnap] = await Promise.all([db.doc(`users/${uid}`).get(), db.doc(`private/${uid}`).get()]);
  const user = userSnap.data() || {};
  const priv = privSnap.data() || {};
  const email = priv.email || (req.auth.token && req.auth.token.email) || "";

  const price = Math.round(Number(p.agreedPrice) || 0);
  if (price < 10000) throw new HttpsError("failed-precondition", "Nilai kesepakatan tidak valid.");
  const pct = Math.max(0, Number(PLATFORM_FEE_PERCENT.value()) || 0);
  const fee = Math.round((price * pct) / 100);
  const orderId = `JG-${ref.id}-${Date.now()}`.slice(0, 50);
  const items = [{ id: "rekber", price, quantity: 1, name: `Rekber: ${p.title}`.slice(0, 50) }];
  if (fee > 0) items.push({ id: "fee", price: fee, quantity: 1, name: "Biaya layanan" });

  let res;
  try {
    res = await snap().createTransaction({
      transaction_details: { order_id: orderId, gross_amount: price + fee },
      item_details: items,
      customer_details: { first_name: (user.company || user.name || "Pemberi kerja").slice(0, 50), email, phone: priv.phone || "" },
      callbacks: { finish: `${APP_RETURN_URL.value()}?p=${encodeURIComponent(ref.id)}` },
      expiry: { unit: "hours", duration: 24 },
    });
  } catch (err) {
    logger.error("Midtrans createTransaction gagal", { err: String(err && err.message), body: err && err.ApiResponse });
    throw new HttpsError("unavailable", "Layanan pembayaran sedang bermasalah. Coba lagi beberapa saat.");
  }
  await ref.update({
    escrow: {
      status: "menunggu_bayar", orderId, invoiceId: orderId, link: res.redirect_url,
      amount: price + fee, price, fee, expiredAt: Date.now() + 24 * 60 * 60 * 1000,
      paidAt: 0, releasedAt: 0, paidOutAt: 0,
    },
    updatedAt: Date.now(),
  });
  return { link: res.redirect_url };
});

/** Dipanggil aplikasi saat pengguna kembali dari halaman bayar. */
exports.checkEscrowPayment = onCall({ secrets: [MIDTRANS_SERVER_KEY] }, async (req) => {
  const uid = requireAuth(req);
  const { ref, p } = await loadProject(req.data && req.data.projectId);
  if (p.ownerId !== uid && p.freelancerId !== uid) throw new HttpsError("permission-denied", "Bukan proyek Anda.");
  const e = p.escrow || {};
  if (e.status !== "menunggu_bayar") return { status: e.status === "belum" ? "unpaid" : "paid" };
  try {
    const s = await snap().transaction.status(e.orderId);
    if (isPaidStatus(s)) { await markPaid(ref, e.orderId); return { status: "paid" }; }
  } catch (err) {
    logger.info("Status belum ada", { orderId: e.orderId, err: String(err && err.message) });
  }
  return { status: "unpaid" };
});

/**
 * Notifikasi pembayaran Midtrans (Dashboard > Settings > Payment > Notification URL).
 * Tanda tangan diperiksa, lalu status diambil ulang dari API Midtrans sebelum dipercaya.
 */
exports.midtransNotification = onRequest({ secrets: [MIDTRANS_SERVER_KEY] }, async (req, res) => {
  if (req.method !== "POST") { res.status(405).send("Method not allowed"); return; }
  const b = req.body || {};
  const expected = crypto.createHash("sha512")
    .update(`${b.order_id}${b.status_code}${b.gross_amount}${MIDTRANS_SERVER_KEY.value()}`).digest("hex");
  // Tanda tangan salah (termasuk tombol "Test notification URL" di dashboard): abaikan tanpa memproses apa pun.
  if (!b.signature_key || b.signature_key !== expected) { logger.warn("Notifikasi diabaikan: tanda tangan tidak cocok", { orderId: b.order_id }); res.json({ ok: true, ignored: true }); return; }

  const m = /^JG-([A-Za-z0-9_-]+)-\d+$/.exec(String(b.order_id || ""));
  if (!m) { res.json({ ok: true, ignored: true }); return; }
  try {
    const s = await snap().transaction.status(b.order_id);
    if (isPaidStatus(s)) await markPaid(db.doc(`projects/${m[1]}`), b.order_id);
  } catch (err) {
    logger.error("Verifikasi notifikasi gagal", { orderId: b.order_id, err: String(err && err.message) });
    res.status(500).send("retry");
    return;
  }
  res.json({ ok: true });
});

// ---------------------------------------------------------------------------
// Konfirmasi hasil -> saldo pekerja
// ---------------------------------------------------------------------------

/**
 * Meneruskan dana rekber ke saldo pekerja. `percent` < 100 dipakai keputusan sengketa:
 * sisanya dicatat sebagai pengembalian untuk pemberi kerja (ditransfer manual oleh admin).
 * `check(pr)` melempar galat bila proyek tidak boleh diproses.
 */
async function payWorker(ref, { percent = 100, check, extra = {} }) {
  return db.runTransaction(async (tx) => {
    const d = await tx.get(ref);
    const pr = d.data();
    if (!pr) throw new HttpsError("not-found", "Proyek tidak ditemukan.");
    if (check) check(pr);
    if (!pr.escrow || pr.escrow.status !== "ditahan") throw new HttpsError("failed-precondition", "Dana rekber belum masuk atau sudah diproses.");
    const now = Date.now();
    const price = Math.round(pr.escrow.price);
    const amount = Math.round((price * percent) / 100);
    const refund = price - amount + (percent === 0 ? Math.round(pr.escrow.fee || 0) : 0);
    const escrowStatus = percent >= 100 ? "dicairkan" : percent <= 0 ? "dikembalikan" : "dibagi";
    tx.update(ref, {
      status: percent <= 0 ? "dibatalkan" : "selesai",
      "escrow.status": escrowStatus, "escrow.releasedAt": now, "escrow.paidOutAt": amount > 0 ? now : 0,
      "escrow.workerAmount": amount, "escrow.refundAmount": refund,
      finishedAt: now, updatedAt: now, ...extra,
    });
    if (amount > 0) {
      const wallet = db.doc(`wallets/${pr.freelancerId}`);
      tx.set(wallet, { balance: FieldValue.increment(amount), totalEarned: FieldValue.increment(amount), updatedAt: now }, { merge: true });
      tx.set(wallet.collection("ledger").doc(`proyek-${ref.id}`), {
        type: "masuk", amount, projectId: ref.id, note: `Pembayaran proyek "${pr.title}"`, at: now,
      });
    }
    return { pr, amount, refund };
  });
}

exports.releaseEscrow = onCall(async (req) => {
  const uid = requireAuth(req);
  const { ref } = await loadProject(req.data && req.data.projectId);
  const { pr, amount } = await payWorker(ref, {
    check: (p) => {
      if (p.ownerId !== uid) throw new HttpsError("permission-denied", "Hanya pemberi kerja yang bisa menerima hasil.");
      if (p.status !== "review") throw new HttpsError("failed-precondition", "Hasil belum dikirim atau sudah diproses.");
    },
  });
  await systemMessage(pr, ref.id, `Hasil "${pr.title}" diterima. ${rupiah(amount)} sudah masuk ke saldo pekerja dan bisa ditarik kapan saja.`, pr.freelancerId);
  return { ok: true };
});

// ---------------------------------------------------------------------------
// Sengketa
// ---------------------------------------------------------------------------

/** Pemberi kerja atau pekerja mengajukan sengketa. Terima otomatis berhenti sampai admin memutuskan. */
exports.openDispute = onCall(async (req) => {
  const uid = requireAuth(req);
  const reason = String((req.data && req.data.reason) || "").trim().slice(0, 1500);
  if (reason.length < 10) throw new HttpsError("invalid-argument", "Jelaskan masalahnya minimal 10 karakter.");
  const { ref } = await loadProject(req.data && req.data.projectId);
  const pr = await db.runTransaction(async (tx) => {
    const p = (await tx.get(ref)).data();
    const role = p.ownerId === uid ? "pemberi" : p.freelancerId === uid ? "pekerja" : "";
    if (!role) throw new HttpsError("permission-denied", "Bukan proyek Anda.");
    if (!["dikerjakan", "review", "revisi"].includes(p.status)) throw new HttpsError("failed-precondition", "Sengketa hanya bisa diajukan saat proyek berjalan.");
    if (!p.escrow || p.escrow.status !== "ditahan") throw new HttpsError("failed-precondition", "Dana rekber belum masuk.");
    const now = Date.now();
    tx.update(ref, { status: "sengketa", dispute: { by: uid, role, reason, at: now, prevStatus: p.status, decision: "", workerPercent: -1, note: "", resolvedAt: 0 }, updatedAt: now });
    return p;
  });
  await systemMessage(pr, ref.id, `Sengketa diajukan untuk "${pr.title}". Dana rekber ditahan sampai admin JasaGambar memutuskan. Alasan: ${reason}`);
  logger.warn("Sengketa baru", { projectId: ref.id, by: uid });
  return { ok: true };
});

/** Admin memutuskan sengketa: persentase dana untuk pekerja (0, 50, 100, atau angka lain). */
exports.resolveDispute = onCall(async (req) => {
  const uid = requireAuth(req);
  if (!isAdmin(uid)) throw new HttpsError("permission-denied", "Khusus admin.");
  const percent = Math.round(Number(req.data && req.data.workerPercent));
  if (!(percent >= 0 && percent <= 100)) throw new HttpsError("invalid-argument", "Persentase harus 0 sampai 100.");
  const note = String((req.data && req.data.note) || "").trim().slice(0, 1000);
  const { ref } = await loadProject(req.data && req.data.projectId);
  const now = Date.now();
  const { pr, amount, refund } = await payWorker(ref, {
    percent,
    check: (p) => { if (p.status !== "sengketa") throw new HttpsError("failed-precondition", "Proyek tidak sedang sengketa."); },
    extra: { "dispute.decision": percent >= 100 ? "pekerja" : percent <= 0 ? "pemberi" : "dibagi", "dispute.workerPercent": percent, "dispute.note": note, "dispute.resolvedAt": now, "dispute.resolvedBy": uid },
  });
  const parts = [];
  if (amount > 0) parts.push(`${rupiah(amount)} masuk ke saldo pekerja`);
  if (refund > 0) parts.push(`${rupiah(refund)} dikembalikan ke pemberi kerja dalam 7 hari kerja`);
  await systemMessage(pr, ref.id, `Keputusan sengketa "${pr.title}": ${parts.join(", ")}.${note ? " Catatan admin: " + note : ""}`);
  return { ok: true, amount, refund };
});

/** Aplikasi menanyakan apakah pengguna ini admin (untuk menampilkan panel sengketa). */
exports.whoami = onCall(async (req) => {
  const uid = requireAuth(req);
  return { admin: isAdmin(uid) };
});

// ---------------------------------------------------------------------------
// Penjaga waktu: catat kapan status berubah, lalu jalankan tenggat tiap jam
// ---------------------------------------------------------------------------

exports.trackProjectStatus = onDocumentUpdated("projects/{pid}", async (event) => {
  const before = event.data.before.data() || {};
  const after = event.data.after.data() || {};
  if (before.status === after.status) return;
  const now = Date.now();
  if (after.status === "review") await event.data.after.ref.update({ reviewAt: now, reviewReminders: 0 });
  if (after.status === "menunggu_pembayaran") await event.data.after.ref.update({ chosenAt: now, payReminders: 0 });
  if (after.status === "selesai") await unlockFinals(event.data.after.ref, after);
});

/**
 * Membuka kunci file final setelah proyek selesai (dana dilepas): untuk tiap file final milik pekerja,
 * buat link unduhan bertoken dan simpan di deliveries/{id}.finalUrls. Klien tidak pernah melihat token
 * sebelum tahap ini karena aturan Storage hanya mengizinkan pekerja membaca folder "final".
 */
async function unlockFinals(ref, p) {
  const bucket = admin.storage().bucket();
  const prefix = `users/${p.freelancerId}/final/`;
  const dels = await ref.collection("deliveries").where("kind", "==", "hasil").get();
  for (const d of dels.docs) {
    const finals = d.get("finals") || [];
    const urls = {};
    for (const f of finals) {
      const path = String(f.path || "").replace(/^\/+/, "");
      if (!path.startsWith(prefix)) continue; // hanya file di folder final milik pekerja proyek ini
      try {
        const file = bucket.file(path);
        const [meta] = await file.getMetadata();
        let token = String((meta.metadata && meta.metadata.firebaseStorageDownloadTokens) || "").split(",")[0];
        if (!token) {
          token = crypto.randomUUID();
          await file.setMetadata({ metadata: { firebaseStorageDownloadTokens: token } });
        }
        const host = process.env.FIREBASE_STORAGE_EMULATOR_HOST ? `http://${process.env.FIREBASE_STORAGE_EMULATOR_HOST}` : "https://firebasestorage.googleapis.com";
        urls[path.replace(/\//g, "|")] = `${host}/v0/b/${bucket.name}/o/${encodeURIComponent(path)}?alt=media&token=${token}`;
      } catch (e) {
        logger.warn("file final tidak ditemukan", { project: ref.id, path, err: e.message });
      }
    }
    if (Object.keys(urls).length) await d.ref.update({ finalUrls: urls });
  }
}

/** Membuka kembali proyek yang tidak dibayar: penawaran bisa dipilih ulang. */
async function reopenUnpaid(ref) {
  const pr = await db.runTransaction(async (tx) => {
    const p = (await tx.get(ref)).data();
    if (!p || p.status !== "menunggu_pembayaran" || (p.escrow && p.escrow.status === "ditahan")) return null;
    const offers = await tx.get(ref.collection("offers"));
    const now = Date.now();
    tx.update(ref, {
      status: "terbuka", freelancerId: "", offerId: "", agreedPrice: 0, agreedDays: 0, chosenAt: 0,
      escrow: { status: "belum", orderId: "", invoiceId: "", transactionId: "", link: "", amount: 0, price: 0, fee: 0, expiredAt: 0, paidAt: 0, releasedAt: 0, paidOutAt: 0 },
      updatedAt: now,
    });
    offers.docs.forEach((o) => {
      if (o.id === p.freelancerId) tx.update(o.ref, { status: "kedaluwarsa" });
      else if (o.get("status") === "ditolak") tx.update(o.ref, { status: "menunggu" });
    });
    return p;
  });
  if (pr) {
    await systemMessage(pr, ref.id, `Dana rekber "${pr.title}" tidak disetor dalam ${PAY_DEADLINE_DAYS} hari, jadi pilihan penawaran dibatalkan dan proyek dibuka lagi.`);
    logger.info("Proyek dibuka lagi karena tidak dibayar", { projectId: ref.id });
  }
}

exports.deadlines = onSchedule({ schedule: "every 60 minutes", timeZone: "Asia/Jakarta", secrets: [MIDTRANS_SERVER_KEY] }, async () => {
  const now = Date.now();

  // 1. Hasil dikirim, pemberi kerja diam: pengingat hari ke-3 dan ke-6, terima otomatis hari ke-7.
  const reviews = await db.collection("projects").where("status", "==", "review").get();
  for (const d of reviews.docs) {
    const p = d.data();
    const since = p.reviewAt || p.updatedAt || now;
    const age = now - since;
    const sent = p.reviewReminders || 0;
    try {
      if (age >= AUTO_ACCEPT_DAYS * DAY) {
        const { pr, amount } = await payWorker(d.ref, {
          check: (x) => { if (x.status !== "review") throw new HttpsError("failed-precondition", "sudah berubah"); },
          extra: { autoAccepted: true },
        });
        await systemMessage(pr, d.id, `Hasil "${pr.title}" diterima otomatis karena tidak ada tanggapan dalam ${AUTO_ACCEPT_DAYS} hari. ${rupiah(amount)} sudah masuk ke saldo pekerja.`);
      } else if (age >= 6 * DAY && sent < 2) {
        await d.ref.update({ reviewReminders: 2 });
        await systemMessage(p, d.id, `Pengingat: hasil "${p.title}" akan diterima otomatis besok bila tidak ada permintaan revisi atau sengketa.`, p.ownerId);
      } else if (age >= 3 * DAY && sent < 1) {
        await d.ref.update({ reviewReminders: 1 });
        await systemMessage(p, d.id, `Pengingat: hasil "${p.title}" menunggu review. Tanpa tanggapan, hasil diterima otomatis ${AUTO_ACCEPT_DAYS - 3} hari lagi.`, p.ownerId);
      }
    } catch (err) {
      logger.error("Terima otomatis gagal", { projectId: d.id, err: String(err && err.message) });
    }
  }

  // 2. Penawaran dipilih tapi dana tidak disetor: pengingat hari ke-2, buka lagi hari ke-3.
  const unpaid = await db.collection("projects").where("status", "==", "menunggu_pembayaran").get();
  for (const d of unpaid.docs) {
    const p = d.data();
    const age = now - (p.chosenAt || p.updatedAt || now);
    try {
      if (age < PAY_DEADLINE_DAYS * DAY) {
        if (age >= 2 * DAY && !(p.payReminders > 0)) {
          await d.ref.update({ payReminders: 1 });
          await systemMessage(p, d.id, `Pengingat: setor dana rekber "${p.title}" paling lambat besok. Bila tidak, pilihan penawaran dibatalkan otomatis.`, p.ownerId);
        }
        continue;
      }
      const e = p.escrow || {};
      if (e.status === "menunggu_bayar" && e.orderId) {
        // Pastikan pembayaran memang belum masuk sebelum membatalkan.
        try {
          const st = await snap().transaction.status(e.orderId);
          if (isPaidStatus(st)) { await markPaid(d.ref, e.orderId); continue; }
          if (st && st.transaction_status === "pending" && e.expiredAt > now) continue;
        } catch (err) {
          logger.info("Status bayar tidak ditemukan", { orderId: e.orderId, err: String(err && err.message) });
        }
      }
      await reopenUnpaid(d.ref);
    } catch (err) {
      logger.error("Batal otomatis gagal", { projectId: d.id, err: String(err && err.message) });
    }
  }
});

// ---------------------------------------------------------------------------
// Tarik saldo -> Midtrans Payouts
// ---------------------------------------------------------------------------

/** Daftar bank tujuan dari Midtrans Payouts (untuk dropdown di aplikasi). */
exports.listBanks = onCall({ secrets: [PAYOUT_CREATOR_KEY, PAYOUT_APPROVER_KEY] }, async (req) => {
  requireAuth(req);
  if (!payoutsEnabled()) return { banks: [], payouts: false };
  try {
    const r = await iris(PAYOUT_CREATOR_KEY).getBeneficiaryBanks();
    return { banks: (r.beneficiary_banks || []).map((b) => ({ code: b.code, name: b.name })), payouts: true };
  } catch (err) {
    logger.warn("Daftar bank gagal", { err: String(err && err.message) });
    return { banks: [], payouts: true };
  }
});

/** Memeriksa nama pemilik rekening sebelum disimpan. */
exports.validateBankAccount = onCall({ secrets: [PAYOUT_CREATOR_KEY, PAYOUT_APPROVER_KEY] }, async (req) => {
  requireAuth(req);
  if (!payoutsEnabled()) return { ok: true, checked: false };
  const bank = String((req.data && req.data.bankCode) || "");
  const account = String((req.data && req.data.account) || "").replace(/\D/g, "");
  if (!bank || !account) throw new HttpsError("invalid-argument", "Pilih bank dan isi nomor rekening.");
  try {
    const r = await iris(PAYOUT_CREATOR_KEY).validateBankAccount({ bank, account });
    return { ok: true, checked: true, accountName: r.account_name || "" };
  } catch (err) {
    throw new HttpsError("not-found", "Rekening tidak ditemukan. Periksa bank dan nomor rekening.");
  }
});

exports.requestWithdrawal = onCall({ secrets: [PAYOUT_CREATOR_KEY, PAYOUT_APPROVER_KEY] }, async (req) => {
  const uid = requireAuth(req);
  const amount = Math.floor(Number(req.data && req.data.amount) || 0);
  const min = Number(MIN_WITHDRAWAL.value()) || 50000;
  if (amount < min) throw new HttpsError("invalid-argument", `Minimal penarikan ${rupiah(min)}.`);

  const priv = (await db.doc(`private/${uid}`).get()).data() || {};
  if (!priv.bankCode || !priv.bankAccount || !priv.bankHolder) {
    throw new HttpsError("failed-precondition", "Atur rekening pencairan dulu di menu Akun.");
  }
  const wref = db.collection("withdrawals").doc();
  const wallet = db.doc(`wallets/${uid}`);
  const now = Date.now();
  await db.runTransaction(async (tx) => {
    const w = (await tx.get(wallet)).data() || {};
    if ((w.balance || 0) < amount) throw new HttpsError("failed-precondition", "Saldo tidak cukup.");
    tx.set(wallet, { balance: FieldValue.increment(-amount), updatedAt: now }, { merge: true });
    tx.set(wallet.collection("ledger").doc(`tarik-${wref.id}`), { type: "keluar", amount, withdrawalId: wref.id, note: "Tarik saldo ke rekening", at: now });
    tx.set(wref, {
      freelancerId: uid, amount, bankCode: priv.bankCode, bankName: priv.bankName || priv.bankCode,
      bankAccount: priv.bankAccount, bankHolder: priv.bankHolder, status: "menunggu", referenceNo: "", createdAt: now, updatedAt: now,
    });
  });

  if (!payoutsEnabled()) return { status: "menunggu", manual: true };

  try {
    const created = await iris(PAYOUT_CREATOR_KEY).createPayouts({
      payouts: [{
        beneficiary_name: priv.bankHolder.slice(0, 100),
        beneficiary_account: priv.bankAccount,
        beneficiary_bank: priv.bankCode,
        beneficiary_email: priv.email || undefined,
        amount: String(amount),
        notes: `JasaGambar ${wref.id}`.slice(0, 100),
      }],
    });
    const referenceNo = created.payouts && created.payouts[0] && created.payouts[0].reference_no;
    if (!referenceNo) throw new Error("tanpa reference_no");
    await wref.update({ referenceNo, status: "diproses", updatedAt: Date.now() });
    await iris(PAYOUT_APPROVER_KEY).approvePayouts({ reference_nos: [referenceNo] });
    return { status: "diproses" };
  } catch (err) {
    // Tidak mengembalikan saldo otomatis di sini: jika payout sempat dibuat, saldo bisa terpakai dua kali.
    // Penarikan tetap tercatat dan bisa diproses ulang atau ditransfer manual oleh admin.
    logger.error("Payout gagal dibuat/disetujui", { withdrawalId: wref.id, err: String(err && err.message), body: err && err.ApiResponse });
    await wref.update({ status: "perlu_dicek", error: String(err && err.message).slice(0, 300), updatedAt: Date.now() });
    return { status: "perlu_dicek" };
  }
});

/** Memperbarui status penarikan dari data resmi Midtrans Payouts. */
async function syncWithdrawal(doc) {
  const w = doc.data();
  if (!w.referenceNo || !["diproses", "perlu_dicek"].includes(w.status)) return w.status;
  const d = await iris(PAYOUT_CREATOR_KEY).getPayoutDetails(w.referenceNo);
  const s = String(d.status || "").toLowerCase();
  const now = Date.now();
  if (s === "completed") {
    await doc.ref.update({ status: "berhasil", updatedAt: now, completedAt: now });
    return "berhasil";
  }
  if (s === "failed" || s === "rejected") {
    await db.runTransaction(async (tx) => {
      const cur = (await tx.get(doc.ref)).data();
      if (cur.status === "gagal") return;
      const wallet = db.doc(`wallets/${w.freelancerId}`);
      tx.update(doc.ref, { status: "gagal", updatedAt: now, error: String(d.error_message || s).slice(0, 300) });
      tx.set(wallet, { balance: FieldValue.increment(w.amount), updatedAt: now }, { merge: true });
      tx.set(wallet.collection("ledger").doc(`refund-${doc.id}`), { type: "masuk", amount: w.amount, withdrawalId: doc.id, note: "Penarikan gagal, saldo dikembalikan", at: now });
    });
    return "gagal";
  }
  return w.status;
}

/**
 * Notifikasi Midtrans Payouts (Dashboard Payouts > Settings > Notification URL).
 * Tanda tangan Iris-Signature diperiksa bila merchant key diisi, lalu status diambil ulang.
 */
exports.payoutNotification = onRequest({ secrets: [PAYOUT_CREATOR_KEY, PAYOUT_APPROVER_KEY, PAYOUT_MERCHANT_KEY] }, async (req, res) => {
  if (req.method !== "POST") { res.status(405).send("Method not allowed"); return; }
  if (hasKey(PAYOUT_MERCHANT_KEY)) {
    const raw = req.rawBody ? req.rawBody.toString("utf8") : JSON.stringify(req.body || {});
    const sig = crypto.createHash("sha512").update(raw + PAYOUT_MERCHANT_KEY.value()).digest("hex");
    if (req.get("Iris-Signature") !== sig) { res.status(401).send("Invalid signature"); return; }
  }
  const ref = String((req.body && req.body.reference_no) || "");
  if (!ref) { res.json({ ok: true }); return; }
  const q = await db.collection("withdrawals").where("referenceNo", "==", ref).limit(1).get();
  if (!q.empty) {
    try { await syncWithdrawal(q.docs[0]); } catch (err) {
      logger.error("Sinkron payout gagal", { ref, err: String(err && err.message) });
      res.status(500).send("retry");
      return;
    }
  }
  res.json({ ok: true });
});

/** Pekerja bisa menekan "perbarui status" pada penarikan. */
exports.refreshWithdrawal = onCall({ secrets: [PAYOUT_CREATOR_KEY, PAYOUT_APPROVER_KEY] }, async (req) => {
  const uid = requireAuth(req);
  const id = String((req.data && req.data.withdrawalId) || "");
  if (!/^[A-Za-z0-9]{1,40}$/.test(id)) throw new HttpsError("invalid-argument", "Penarikan tidak valid.");
  const doc = await db.doc(`withdrawals/${id}`).get();
  if (!doc.exists || doc.get("freelancerId") !== uid) throw new HttpsError("not-found", "Penarikan tidak ditemukan.");
  if (!payoutsEnabled()) return { status: doc.get("status") };
  return { status: await syncWithdrawal(doc) };
});

/** Admin: tandai penarikan manual sudah ditransfer (dipakai selama Payouts belum aktif). */
exports.markWithdrawalPaid = onCall(async (req) => {
  const uid = requireAuth(req);
  if (!isAdmin(uid)) throw new HttpsError("permission-denied", "Khusus admin.");
  const id = String((req.data && req.data.withdrawalId) || "");
  const ref = db.doc(`withdrawals/${id}`);
  const doc = await ref.get();
  if (!doc.exists) throw new HttpsError("not-found", "Penarikan tidak ditemukan.");
  if (!["menunggu", "perlu_dicek"].includes(doc.get("status"))) throw new HttpsError("failed-precondition", "Status penarikan tidak bisa diubah.");
  const now = Date.now();
  await ref.update({ status: "berhasil", manual: true, paidBy: uid, note: String((req.data && req.data.note) || "").slice(0, 200), completedAt: now, updatedAt: now });
  return { ok: true };
});

/** Menghitung jumlah penawaran yang tampil di kartu proyek. */
// ---------------------------------------------------------------------------
// Push notification (Firebase Cloud Messaging)
// Token tiap HP disimpan aplikasi di private/{uid}.fcmTokens. Semua kegiatan proyek
// sudah tercatat sebagai pesan di chat, jadi cukup satu pemicu di pesan baru.
// ---------------------------------------------------------------------------
async function notify(uid, title, body, data = {}) {
  if (!uid || uid === "system") return;
  const ref = db.doc(`private/${uid}`);
  const tokens = ((await ref.get()).get("fcmTokens") || []).filter((t) => typeof t === "string" && t);
  if (!tokens.length) return;
  const payload = { title: String(title).slice(0, 100), body: String(body).slice(0, 300) };
  for (const [k, v] of Object.entries(data)) if (v) payload[k] = String(v);
  const res = await admin.messaging().sendEachForMulticast({ tokens, data: payload, android: { priority: "high" } });
  const dead = [];
  res.responses.forEach((r, i) => {
    const code = r.error && r.error.code;
    if (code === "messaging/registration-token-not-registered" || code === "messaging/invalid-registration-token" || code === "messaging/invalid-argument") dead.push(tokens[i]);
  });
  if (dead.length) await ref.update({ fcmTokens: FieldValue.arrayRemove(...dead) }).catch(() => {});
}

exports.pushOnMessage = onDocumentCreated("chats/{cid}/messages/{mid}", async (event) => {
  const m = event.data.data() || {};
  const chat = (await db.doc(`chats/${event.params.cid}`).get()).data() || {};
  const members = chat.members || [];
  const text = m.text || (m.file ? `Lampiran: ${m.file.name || "file"}` : "");
  if (!text) return;
  const names = chat.names || {};
  if (m.from === "system") {
    // Pesan otomatis dari server: kirim ke kedua pihak, ketuk membuka proyek.
    const targets = m.to ? [m.to] : members;
    await Promise.all(targets.map((uid) => notify(uid, "JasaGambar", text, { projectId: m.projectId, other: members.find((x) => x !== uid), kind: "proyek" })));
    return;
  }
  const to = members.find((x) => x !== m.from);
  if (!to) return;
  let sender = names[m.from];
  if (!sender) {
    const u = (await db.doc(`users/${m.from}`).get()).data() || {};
    sender = (u.role === "pemberi" && u.company) || u.name || "Pesan baru";
  }
  if (m.event) await notify(to, sender, text, { projectId: m.projectId, other: m.from, kind: "proyek" });
  else await notify(to, sender, text, { other: m.from, kind: "chat" });
});

// ---------- notifikasi pekerjaan baru ----------
/** Apakah proyek [p] cocok dengan pekerja [u] menurut mode notifikasinya. */
function jobMatches(p, u) {
  const discs = Array.isArray(u.disciplines) ? u.disciplines : [];
  const cats = Array.isArray(u.categories) ? u.categories : [];
  const mySoft = Array.isArray(u.software) ? u.software : [];
  const needSoft = Array.isArray(p.software) ? p.software : [];
  // Bidang: disiplin sama; bila pekerja belum memilih disiplin di bidang itu, cukup bidangnya sama.
  const discInCat = discs.some((d) => d === p.discipline);
  const bidang = discInCat || (cats.includes(p.category) && !p.discipline) ||
    (cats.includes(p.category) && !discs.length);
  const software = needSoft.some((x) => mySoft.includes(x));
  switch (u.jobAlertMode) {
    case "software": return software;
    // Keduanya: bidang wajib; software dicek hanya bila proyek mencantumkannya.
    case "keduanya": return bidang && (needSoft.length === 0 || software);
    default: return bidang;
  }
}

exports.pushOnNewProject = onDocumentCreated("projects/{pid}", async (event) => {
  const p = event.data.data() || {};
  if (p.status !== "terbuka") return;
  const snap = await db.collection("users").where("jobAlert", "==", true).get();
  const targets = snap.docs.filter((d) => {
    const u = d.data();
    return u.role === "pekerja" && d.id !== p.ownerId && Boolean(u.test) === Boolean(p.test) && jobMatches(p, u);
  });
  const title = `Pekerjaan baru: ${[p.discipline, p.jobType].filter(Boolean).join(" · ") || p.category || "proyek"}`;
  const body = `${p.title || "Proyek baru"} · Budget ${rupiah(Number(p.budget) || 0)}${p.deadline ? " · tenggat " + p.deadline : ""}`;
  await Promise.all(targets.map((d) => notify(d.id, title, body, { projectId: event.params.pid, kind: "proyek" }).catch((e) => logger.warn("push proyek baru gagal", d.id, e.message))));
  logger.info("pushOnNewProject", { project: event.params.pid, sent: targets.length });
});

exports.pushOnWithdrawal = onDocumentUpdated("withdrawals/{id}", async (event) => {
  const b = event.data.before.data() || {};
  const a = event.data.after.data() || {};
  if (b.status === a.status) return;
  if (a.status === "berhasil") await notify(a.freelancerId, "Penarikan berhasil", `${rupiah(a.amount || 0)} sudah dikirim ke rekening ${a.bankName || ""}.`.trim(), { kind: "saldo" });
  if (a.status === "gagal") await notify(a.freelancerId, "Penarikan gagal", `${rupiah(a.amount || 0)} dikembalikan ke saldo Anda. Periksa data rekening.`, { kind: "saldo" });
});

exports.countOffer = onDocumentCreated("projects/{pid}/offers/{fid}", async (event) => {
  await db.doc(`projects/${event.params.pid}`).update({ offerCount: FieldValue.increment(1) });
});

// ---------------------------------------------------------------------------
// Hapus akun (wajib Google Play): dipanggil dari tombol "Hapus akun" di aplikasi.
// Ditolak bila masih ada proyek berjalan, saldo, atau penarikan yang belum selesai,
// supaya tidak ada dana yang hilang. Catatan transaksi (proyek selesai, saldo, penarikan)
// tetap disimpan untuk kewajiban hukum, tetapi nama dan foto di dalamnya dianonimkan.
// ---------------------------------------------------------------------------
const ACTIVE_STATUSES = ["menunggu_pembayaran", "dikerjakan", "review", "revisi", "sengketa"];
const PENDING_WITHDRAWALS = ["menunggu", "diproses", "perlu_dicek"];
const DELETED_NAME = "Pengguna dihapus";

exports.deleteAccount = onCall({ timeoutSeconds: 300 }, async (req) => {
  const uid = req.auth && req.auth.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Masuk dulu.");

  const [owned, worked, wallet, withdrawals] = await Promise.all([
    db.collection("projects").where("ownerId", "==", uid).get(),
    db.collection("projects").where("freelancerId", "==", uid).get(),
    db.doc(`wallets/${uid}`).get(),
    db.collection("withdrawals").where("freelancerId", "==", uid).get(),
  ]);
  if ([...owned.docs, ...worked.docs].some((d) => ACTIVE_STATUSES.includes(d.get("status")))) {
    throw new HttpsError("failed-precondition", "Masih ada proyek yang berjalan. Selesaikan atau batalkan dulu sebelum menghapus akun.");
  }
  if ((wallet.get("balance") || 0) > 0) {
    throw new HttpsError("failed-precondition", "Saldo Anda masih ada. Tarik saldo dulu sebelum menghapus akun.");
  }
  if (withdrawals.docs.some((d) => PENDING_WITHDRAWALS.includes(d.get("status")))) {
    throw new HttpsError("failed-precondition", "Masih ada penarikan saldo yang diproses. Tunggu sampai selesai.");
  }

  const writer = db.bulkWriter();
  // Proyek milik pengguna: yang belum pernah dibayar dihapus, yang sudah ada transaksinya dianonimkan.
  for (const d of owned.docs) {
    const paid = d.get("escrow.status") && d.get("escrow.status") !== "belum" && d.get("escrow.status") !== "menunggu_bayar";
    if (paid) writer.update(d.ref, { ownerName: DELETED_NAME, ownerPhoto: "", ownerDeleted: true });
    else await db.recursiveDelete(d.ref, writer);
  }
  for (const d of worked.docs) writer.update(d.ref, { freelancerName: DELETED_NAME, freelancerPhoto: "", freelancerDeleted: true });

  // Penawaran pengguna di proyek lain: yang masih terbuka dihapus, sisanya dianonimkan.
  const offers = await db.collectionGroup("offers").where("freelancerId", "==", uid).get();
  for (const o of offers.docs) {
    if (o.get("status") === "menunggu" || o.get("status") === "ditolak" || o.get("status") === "kedaluwarsa") {
      writer.delete(o.ref);
      const pid = o.ref.parent.parent;
      const still = await pid.get();
      if (still.exists && still.get("status") === "terbuka") writer.update(pid, { offerCount: FieldValue.increment(-1) });
    } else {
      writer.update(o.ref, { freelancerName: DELETED_NAME, freelancerPhoto: "", note: "" });
    }
  }

  // Percakapan yang melibatkan pengguna.
  const chats = await db.collection("chats").where("members", "array-contains", uid).get();
  for (const c of chats.docs) await db.recursiveDelete(c.ref, writer);

  writer.delete(db.doc(`users/${uid}`));
  writer.delete(db.doc(`private/${uid}`));
  await writer.close();

  // File: foto profil, portofolio, dan unggahan lain di users/{uid}/.
  await admin.storage().bucket().deleteFiles({ prefix: `users/${uid}/` }).catch((e) => logger.warn("hapus file gagal", uid, e.message));

  await admin.auth().deleteUser(uid).catch((e) => {
    if (e.code !== "auth/user-not-found") throw e;
  });
  logger.info("akun dihapus", uid);
  return { ok: true };
});
