import { firebaseConfig, PLAY_STORE_URL, APK_URL } from "./firebase-config.js";

const LOGO = '<svg viewBox="0 0 512 512" xmlns="http://www.w3.org/2000/svg"><defs><linearGradient id="jgb" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#0B1F5C"/><stop offset=".55" stop-color="#1F4FD8"/><stop offset="1" stop-color="#2B7BE4"/></linearGradient><pattern id="jgg" width="32" height="32" patternUnits="userSpaceOnUse"><path d="M32 0H0V32" fill="none" stroke="#fff" stroke-opacity=".08" stroke-width="2"/></pattern></defs><rect width="512" height="512" fill="url(#jgb)"/><rect width="512" height="512" fill="url(#jgg)"/><g fill="none" stroke-linecap="round" stroke-linejoin="round"><path d="M120 250 L256 130 L392 250" stroke="#fff" stroke-width="30"/><path d="M152 236 V372 H360 V236" stroke="#fff" stroke-width="30"/><path d="M210 372 V300 H300 V250" stroke="#2DD4BF" stroke-width="24"/><circle cx="300" cy="238" r="16" fill="#2DD4BF" stroke="none"/><path d="M152 420 H360 M152 404 V436 M360 404 V436" stroke="#F59E0B" stroke-width="12"/></g></svg>';

const $ = (s, r = document) => r.querySelector(s);
const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const safeUrl = (u) => /^https:\/\//i.test(String(u || "")) ? esc(u) : "";
const rp = (n) => Number(n) > 0 ? new Intl.NumberFormat("id-ID", { style: "currency", currency: "IDR", maximumFractionDigits: 0 }).format(n) : "Nego";
const fd = (s) => { const m = /^(\d{4})-(\d\d)-(\d\d)$/.exec(s || ""); return m ? new Date(+m[1], m[2] - 1, +m[3]).toLocaleDateString("id-ID", { day: "numeric", month: "short", year: "numeric" }) : "-"; };
const ago = (t) => { if (!t) return ""; const d = Math.floor((Date.now() - t) / 864e5); return d <= 0 ? "Hari ini" : d === 1 ? "Kemarin" : d < 30 ? `${d} hari lalu` : new Date(t).toLocaleDateString("id-ID", { day: "numeric", month: "short", year: "numeric" }); };
const ini = (n) => String(n || "?").trim().split(/\s+/).slice(0, 2).map((w) => w[0] || "").join("").toUpperCase();
const ms = (n, style = "") => `<span class="ms"${style ? ` style="${style}"` : ""}>${n}</span>`;

const CATS = { MEP: ["bolt", "#F59E0B"], Arsitektur: ["architecture", "#0FA3A3"], Struktur: ["foundation", "#1F4FD8"] };
const catIcon = (c) => CATS[c] || ["draw", "#1F4FD8"];
const STATUS = {
  terbuka: ["Terbuka", "#16A34A"], menunggu_pembayaran: ["Menunggu dana rekber", "#F59E0B"], dikerjakan: ["Dikerjakan", "#1F4FD8"],
  review: ["Menunggu review", "#0FA3A3"], revisi: ["Revisi", "#F59E0B"], selesai: ["Selesai", "#5B6475"], dibatalkan: ["Dibatalkan", "#E5484D"], sengketa: ["Sengketa", "#E5484D"],
};
const pill = (s) => { const [l, c] = STATUS[s] || [s || "-", "#5B6475"]; return `<span class="pill" style="color:${c};background:${c}1A"><i></i>${esc(l)}</span>`; };
const shownName = (u) => (u.role === "pemberi" && u.company ? u.company : u.name) || "Pengguna";
const avatar = (url, name, cls = "av", square = false) => {
  const u = safeUrl(url);
  return `<div class="${cls}${square ? " sq" : ""}">${u ? `<img src="${u}" alt="" loading="lazy" referrerpolicy="no-referrer">` : esc(ini(name))}</div>`;
};

const SAMPLE = {
  projects: [
    { id: "contoh-1", title: "Wiring diagram panel LVMDP dan 6 SDP gedung kantor", category: "MEP", discipline: "Elektrikal", jobType: "Wiring diagram panel", budget: 6000000, deadline: "2027-01-10", ownerId: "contoh-p1", ownerName: "PT Sinar Teknik", offerCount: 3, status: "terbuka", createdAt: Date.now() - 2 * 864e5,
      scope: "Gedung kantor 6 lantai.\n\nLingkup:\n- Single line diagram LVMDP dan 6 SDP\n- Wiring diagram kontrol ATS/AMF\n- Layout panel (tampak depan dan dalam)\n- Daftar material panel\n\nOutput: file DWG dan PDF, ukuran A3.", files: [{ name: "Denah-lantai-tipikal.pdf" }, { name: "Daftar-beban.xlsx" }] },
    { id: "contoh-2", title: "Sistem air bersih dan air kotor toilet ruko 3 lantai", category: "MEP", discipline: "Plumbing", jobType: "Sistem air bersih", budget: 3500000, deadline: "2026-12-30", ownerId: "contoh-p2", ownerName: "CV Tirta Bangun", offerCount: 1, status: "terbuka", createdAt: Date.now() - 4 * 864e5,
      scope: "Gambar instalasi air bersih, air kotor, dan vent untuk 6 toilet, termasuk isometri dan detail shaft.", files: [] },
    { id: "contoh-3", title: "Gambar kerja arsitektur rumah tinggal 2 lantai", category: "Arsitektur", discipline: "Gambar kerja", jobType: "Gambar kerja arsitektur", budget: 7500000, deadline: "2027-01-20", ownerId: "contoh-p3", ownerName: "Griya Karya", offerCount: 2, status: "terbuka", createdAt: Date.now() - 864e5,
      scope: "Luas bangunan sekitar 180 m². Denah, tampak, potongan, detail kusen, rencana plafon, dan rencana lantai.", files: [] },
    { id: "contoh-4", title: "Detail penulangan pelat dan balok gudang", category: "Struktur", discipline: "Beton bertulang", jobType: "Detail penulangan", budget: 5000000, deadline: "2027-01-05", ownerId: "contoh-p4", ownerName: "PT Kokoh Abadi", offerCount: 0, status: "terbuka", createdAt: Date.now() - 6 * 864e5,
      scope: "Gudang 30 x 60 m. Hitungan sudah ada, butuh gambar detail penulangan pelat, balok, dan kolom.", files: [] },
  ],
  talents: [
    { id: "contoh-t1", role: "pekerja", name: "Andi Prasetyo", headline: "Drafter elektrikal, spesialis panel", categories: ["MEP"], disciplines: ["Elektrikal"], software: ["AutoCAD", "ETAP"], years: 7, rate: 350000, rates: [{ name: "Dasar", price: 350000, unit: "gambar", revisions: 1, days: 3, desc: "SLD atau layout panel, file PDF" }, { name: "Standar", price: 500000, unit: "gambar", revisions: 2, days: 4, desc: "DWG + PDF, termasuk detail" }, { name: "Lengkap", price: 750000, unit: "gambar", revisions: 3, days: 5, desc: "DWG + PDF + daftar material" }], city: "Kota Bekasi", bio: "Berpengalaman membuat shop drawing panel dan instalasi listrik gedung bertingkat.", certs: "SKK Teknik Tenaga Listrik", portfolio: [] },
    { id: "contoh-t2", role: "pekerja", name: "Siti Rahmawati", headline: "Engineer plumbing dan fire protection", categories: ["MEP"], disciplines: ["Plumbing", "Fire protection"], software: ["AutoCAD", "Revit"], years: 5, rate: 300000, city: "Kota Surabaya", bio: "", portfolio: [] },
    { id: "contoh-t3", role: "pekerja", name: "Dimas Saputra", headline: "Arsitek, gambar kerja dan rendering", categories: ["Arsitektur"], disciplines: ["Gambar kerja", "Rendering 3D"], software: ["ArchiCAD", "Lumion"], years: 6, rate: 400000, city: "Kota Yogyakarta", bio: "", portfolio: [] },
    { id: "contoh-t4", role: "pekerja", name: "Rudi Hartono", headline: "Engineer struktur beton dan baja", categories: ["Struktur"], disciplines: ["Beton bertulang", "Baja"], software: ["ETABS", "SAP2000", "Tekla"], years: 10, rate: 600000, city: "Kota Medan", bio: "", portfolio: [] },
  ],
  owners: {
    "contoh-p1": { role: "pemberi", name: "Budi", company: "PT Sinar Teknik", field: "Kontraktor MEP", city: "Jakarta" },
    "contoh-p2": { role: "pemberi", name: "Rina", company: "CV Tirta Bangun", field: "Kontraktor umum", city: "Bandung" },
    "contoh-p3": { role: "pemberi", name: "Agus", company: "Griya Karya", field: "Developer", city: "Semarang" },
    "contoh-p4": { role: "pemberi", name: "Hendra", company: "PT Kokoh Abadi", field: "Kontraktor sipil", city: "Kota Medan" },
  },
};

// ---------- data ----------
const live = !String(firebaseConfig.projectId || "").includes("GANTI");
let fs = null;
async function fb() {
  if (fs) return fs;
  const V = "12.19.0";
  const { initializeApp } = await import(`https://www.gstatic.com/firebasejs/${V}/firebase-app.js`);
  const m = await import(`https://www.gstatic.com/firebasejs/${V}/firebase-firestore.js`);
  fs = { ...m, db: m.getFirestore(initializeApp(firebaseConfig)) };
  return fs;
}
const cache = { projects: null, talents: null, sample: !live };
async function listProjects() {
  if (cache.projects) return cache.projects;
  if (live) try {
    const f = await fb();
    const q = await f.getDocs(f.query(f.collection(f.db, "projects"), f.where("status", "==", "terbuka"), f.orderBy("createdAt", "desc"), f.limit(100)));
    return (cache.projects = q.docs.map((d) => ({ id: d.id, ...d.data() })).filter((x) => !x.test));
  } catch (e) { console.error(e); }
  cache.sample = true;
  return (cache.projects = SAMPLE.projects);
}
async function listTalents() {
  if (cache.talents) return cache.talents;
  if (live) try {
    const f = await fb();
    const q = await f.getDocs(f.query(f.collection(f.db, "users"), f.where("role", "==", "pekerja"), f.limit(100)));
    return (cache.talents = q.docs.map((d) => ({ id: d.id, ...d.data() })).filter((x) => !x.test).sort((a, b) => (b.years || 0) - (a.years || 0)));
  } catch (e) { console.error(e); }
  cache.sample = true;
  return (cache.talents = SAMPLE.talents);
}
async function getDocData(col, id) {
  if (id.startsWith("contoh-")) {
    if (col === "projects") return SAMPLE.projects.find((p) => p.id === id) || null;
    return SAMPLE.talents.find((t) => t.id === id) || SAMPLE.owners[id] || null;
  }
  if (!live) return null;
  const f = await fb();
  const s = await f.getDoc(f.doc(f.db, col, id));
  return s.exists() ? { id: s.id, ...s.data() } : null;
}

// ---------- views ----------
const view = $("#view");
const state = { q: "", cat: "" };

function projectCard(p) {
  const [ic, col] = catIcon(p.category);
  return `<a class="card" href="#/proyek/${encodeURIComponent(p.id)}">
    <div class="row" style="align-items:flex-start">
      <div class="tile" style="background:${col}1F;color:${col}">${ms(ic)}</div>
      <div class="sp"><h3>${esc(p.title)}</h3><div class="meta" style="margin-top:4px">${esc([p.category, p.discipline, p.jobType].filter(Boolean).join(" · "))}</div></div>
    </div>
    <div class="hr"></div>
    <div class="row"><div class="sp"><div class="meta">Budget</div><div class="price">${rp(p.budget)}</div></div>
      <div class="meta" style="flex-direction:column;align-items:flex-end;gap:2px"><span>${ms("event")}${fd(p.deadline)}</span><span>${ms("group")}${Number(p.offerCount) || 0} penawaran</span></div></div>
    <div class="row">${avatar(p.ownerPhoto, p.ownerName, "av mini", true)}<span class="meta">${esc(p.ownerName || "Pemberi kerja")}</span><span class="sp"></span><span class="meta">${esc(ago(p.createdAt))}</span></div>
  </a>`;
}
function talentCard(t) {
  return `<a class="card" href="#/pekerja/${encodeURIComponent(t.id)}">
    <div class="row">${avatar(t.photoUrl, t.name)}<div class="sp"><h3>${esc(t.name || "Pekerja")}</h3><div class="meta">${esc(t.headline || "Drafter / engineer")}</div></div></div>
    <div class="tags">${[...(t.categories || []), ...(t.software || []).slice(0, 4)].map((x) => `<span class="tag">${esc(x)}</span>`).join("")}</div>
    <div class="meta"><span>${ms("location_on")}${esc(t.city || "-")}</span><span>${ms("workspace_premium")}<b>${Number(t.years) || 0}</b> th</span><span class="sp"></span><span class="price" style="font-size:15px">${rateText(t)}</span></div>
  </a>`;
}

async function home(tab) {
  const pk = tab === "pekerja";
  view.innerHTML = `
  <div class="hero"><div class="wrap">
    <div class="eyebrow">${pk ? "Talenta gambar teknik" : "Marketplace gambar teknik"}</div>
    <h1 style="margin-top:8px;max-width:20ch">${pk ? "Temukan drafter dan engineer untuk proyek Anda" : "Gambar teknik dikerjakan oleh orang yang tepat"}</h1>
    <p>${pk ? "Lihat profil, keahlian, dan portofolio pekerja MEP, arsitektur, dan struktur." : "Kontraktor memasang proyek gambar, drafter dan engineer mengirim penawaran. Dana ditahan di rekber sampai hasil diterima."}</p>
    <label class="search">${ms("search")}<input id="q" placeholder="${pk ? "Cari nama, keahlian, kota" : "Cari judul atau lingkup"}" value="${esc(state.q)}" autocomplete="off"></label>
  </div></div>
  <div class="wrap lift">
    <div class="chips" id="cats"></div>
    <div class="grid" id="list">${'<div class="card skel" style="height:190px"></div>'.repeat(3)}</div>
    <p class="note" id="srcnote"></p>
  </div>
  <section class="sec"><div class="wrap">
    <h2>Cara kerja</h2>
    <div class="how">${[["Pasang proyek", "Pemberi kerja menulis lingkup, budget, dan tenggat."], ["Terima penawaran", "Pekerja mengirim harga dan waktu. Pilih yang paling cocok."], ["Dana ke rekber", "Bayar lewat QRIS, VA, atau e-wallet. Dana ditahan dulu."], ["Kirim hasil", "Pekerja mengunggah gambar. Revisi hingga 3 kali."], ["Dana cair", "Hasil diterima, dana masuk saldo pekerja."]].map(([b, t], i) => `<div class="card"><div class="n">${i + 1}</div><b>${b}</b><span class="meta">${t}</span></div>`).join("")}</div>
  </div></section>`;
  const items = await (pk ? listTalents() : listProjects());
  const draw = () => {
    $("#cats").innerHTML = ["", ...Object.keys(CATS)].map((c) => `<button class="chip${state.cat === c ? " on" : ""}" data-cat="${c}">${c ? ms(catIcon(c)[0], state.cat === c ? "" : `color:${catIcon(c)[1]}`) : ms("grid_view")}${c || "Semua"}</button>`).join("");
    const q = state.q.trim().toLowerCase();
    const l = items.filter((x) => (!state.cat || (pk ? (x.categories || []).includes(state.cat) : x.category === state.cat))
      && (!q || JSON.stringify(pk ? [x.name, x.headline, x.city, x.software, x.disciplines] : [x.title, x.scope, x.jobType, x.discipline, x.ownerName]).toLowerCase().includes(q)));
    $("#list").innerHTML = l.length ? l.map(pk ? talentCard : projectCard).join("")
      : `<div class="empty">${ms(pk ? "person_search" : "inbox")}${pk ? "Belum ada pekerja yang cocok." : "Belum ada proyek terbuka yang cocok."}</div>`;
    $("#srcnote").textContent = cache.sample ? "Data di atas adalah contoh." : "";
  };
  draw();
  $("#q").addEventListener("input", (e) => { state.q = e.target.value; draw(); });
  view.onclick = (e) => { const c = e.target.closest("[data-cat]"); if (c) { state.cat = c.dataset.cat; draw(); } };
}

function notFound(what) {
  view.innerHTML = `<div class="dhero"><div class="wrap"><a class="back" href="#/">${ms("chevron_left")}Kembali</a></div></div>
    <div class="wrap lift"><div class="empty">${ms("search_off")}${what} tidak ditemukan atau sudah dihapus.<div style="margin-top:14px"><a class="btn pri" href="#/">Lihat proyek lain</a></div></div></div>`;
}
function loadingDetail() {
  view.innerHTML = `<div class="dhero"><div class="wrap"><div class="skel" style="height:28px;width:100px;opacity:.3"></div><div class="skel" style="height:44px;width:70%;margin-top:18px;opacity:.3"></div></div></div>
    <div class="wrap lift"><div class="card skel" style="height:260px"></div></div>`;
}

async function projectDetail(id) {
  loadingDetail();
  let p = null;
  try { p = await getDocData("projects", id); } catch (e) { console.error(e); }
  if (!p || p.test) return notFound("Proyek");
  document.title = `${p.title} · JasaGambar`;
  const [ic, col] = catIcon(p.category);
  const owner = p.ownerId ? await getDocData("users", p.ownerId).catch(() => null) : null;
  const ownerName = owner ? shownName(owner) : p.ownerName || "Pemberi kerja";
  const open = p.status === "terbuka";
  view.innerHTML = `
  <div class="dhero"><div class="wrap">
    <a class="back" href="#/">${ms("chevron_left")}Proyek</a>
    <div class="row" style="margin-top:18px;align-items:flex-start">
      <div class="tile" style="background:rgba(255,255,255,.16);color:#fff;width:56px;height:56px;border-radius:18px">${ms(ic, "font-size:30px")}</div>
      <div class="sp"><div class="eyebrow">${esc([p.category, p.discipline].filter(Boolean).join(" · "))}</div><h1 style="font-size:clamp(24px,4vw,36px);margin-top:4px">${esc(p.title)}</h1></div>
    </div>
  </div></div>
  <div class="wrap lift dgrid">
    <div style="display:flex;flex-direction:column;gap:14px">
      <div class="card">
        <div class="row"><h2 style="font-size:19px" class="sp">Lingkup pekerjaan</h2>${pill(p.status)}</div>
        <div class="tags">${[p.category, p.discipline, p.jobType].filter(Boolean).map((t) => `<span class="tag">${esc(t)}</span>`).join("")}</div>
        <div class="scope">${esc(p.scope || "Belum ada keterangan.")}</div>
      </div>
      ${(p.files || []).length ? `<div class="card"><h2 style="font-size:19px">File referensi</h2><div class="files">${p.files.map((f) => `<div class="file">${ms("description", "color:#1F4FD8")}<span class="sp">${esc(f.name || "File")}</span>${ms("lock", "color:#9AA4B5;font-size:18px")}</div>`).join("")}</div>
        <div class="meta">${ms("info")}File bisa diunduh setelah masuk di aplikasi.</div></div>` : ""}
      <div class="card">
        <h2 style="font-size:19px">Dipasang oleh</h2>
        <div class="row">${avatar(owner?.photoUrl || p.ownerPhoto, ownerName, "av", true)}<div class="sp"><b>${esc(ownerName)}</b><div class="meta">${esc([owner?.field, owner?.city].filter(Boolean).join(" · ") || "Pemberi kerja")}</div></div></div>
        ${owner?.bio ? `<div class="meta" style="color:var(--ink)">${esc(owner.bio)}</div>` : ""}
      </div>
    </div>
    <aside class="side">
      <div class="card">
        <div class="meta">Budget</div><div class="price" style="font-size:26px">${rp(p.budget)}</div>
        <dl class="kv" style="margin:6px 0 0">
          <dt>${ms("event")}Tenggat</dt><dd>${fd(p.deadline)}</dd>
          <dt>${ms("group")}Penawaran</dt><dd>${Number(p.offerCount) || 0}</dd>
          <dt>${ms("schedule")}Dipasang</dt><dd>${esc(ago(p.createdAt) || "-")}</dd>
        </dl>
        ${open ? `<button class="btn pri block" data-app="Kirim penawaran untuk proyek ini lewat aplikasi JasaGambar. Masuk cukup dengan akun Google.">${ms("send")}Kirim penawaran</button>` : `<div class="info">${ms("info")}Proyek ini sudah tidak menerima penawaran.</div>`}
        <button class="btn block" data-share>${ms("share")}Bagikan</button>
      </div>
      <div class="info">${ms("verified_user")}<span>Pembayaran ditahan di rekber dan baru diteruskan ke pekerja setelah hasil diterima.</span></div>
    </aside>
  </div>`;
}

// Paket tarif (maks 3). Profil lama hanya punya satu angka "rate".
function rates(t) {
  const r = (Array.isArray(t.rates) ? t.rates : []).filter((x) => Number(x.price) > 0).slice(0, 3);
  return r.length ? r : Number(t.rate) > 0 ? [{ name: "Tarif", price: Number(t.rate), unit: "gambar" }] : [];
}
function rateText(t) {
  const r = rates(t);
  if (!r.length) return "Tarif nego";
  const min = r.reduce((a, b) => (Number(b.price) < Number(a.price) ? b : a));
  return "Mulai " + rp(min.price) + "/" + esc(min.unit || "gambar");
}

async function talentDetail(id) {
  loadingDetail();
  let t = null;
  try { t = await getDocData("users", id); } catch (e) { console.error(e); }
  if (!t || t.role !== "pekerja" || t.test) return notFound("Pekerja");
  document.title = `${t.name} · JasaGambar`;
  const pf = (t.portfolio || []).filter((x) => safeUrl(x.url));
  const packs = rates(t);
  view.innerHTML = `
  <div class="dhero"><div class="wrap">
    <a class="back" href="#/pekerja">${ms("chevron_left")}Pekerja</a>
    <div class="row" style="margin-top:18px;gap:18px;flex-wrap:wrap">
      ${avatar(t.photoUrl, t.name, "big-av")}
      <div class="sp"><h1 style="font-size:clamp(24px,4vw,36px)">${esc(t.name || "Pekerja")}</h1>
        <div style="opacity:.9;margin-top:4px">${esc(t.headline || "Drafter / engineer")}</div>
        <div class="hchips" style="margin-top:12px"><span class="hchip">${ms("location_on")}${esc(t.city || "-")}</span><span class="hchip">${ms("workspace_premium")}${Number(t.years) || 0} tahun pengalaman</span></div></div>
    </div>
  </div></div>
  <div class="wrap lift dgrid">
    <div style="display:flex;flex-direction:column;gap:14px">
      <div class="card"><h2 style="font-size:19px">Tentang</h2><div class="scope">${esc(t.bio || "Belum ada keterangan.")}</div>
        ${t.certs ? `<div class="row" style="margin-top:4px">${ms("verified", "color:#16A34A")}<span>${esc(t.certs)}</span></div>` : ""}</div>
      <div class="card"><h2 style="font-size:19px">Keahlian</h2>
        <div class="meta">Bidang</div><div class="tags">${[...(t.categories || []), ...(t.disciplines || [])].map((x) => `<span class="tag">${esc(x)}</span>`).join("") || "-"}</div>
        <div class="meta" style="margin-top:6px">Software</div><div class="tags">${(t.software || []).map((x) => `<span class="tag">${esc(x)}</span>`).join("") || "-"}</div></div>
      <div class="card"><h2 style="font-size:19px">Portofolio</h2>
        ${pf.length ? `<div class="pf">${pf.map((x) => `<a href="${safeUrl(x.url)}" target="_blank" rel="noopener"><div class="th">${String(x.type || "").startsWith("image/") ? `<img src="${safeUrl(x.url)}" alt="${esc(x.title)}" loading="lazy">` : ms("picture_as_pdf")}</div><div class="cap"><b>${esc(x.title || x.name)}</b>${x.desc ? `<div class="meta">${esc(x.desc)}</div>` : ""}</div></a>`).join("")}</div>`
          : `<div class="empty" style="padding:24px">${ms("image")}Belum ada contoh gambar.</div>`}</div>
    </div>
    <aside class="side">
      <div class="card">
        ${packs.length ? `<div class="meta">Paket tarif</div><div class="packs">${packs.map((r) => `<div class="pack"><div class="row"><b class="sp">${esc(r.name || "Paket")}</b><span class="price">${rp(r.price)}<small>/${esc(r.unit || "gambar")}</small></span></div>
          <div class="meta">${[t.rates && t.rates.length ? `Maks ${Number(r.revisions) || 0}x revisi` : "", Number(r.days) > 0 ? `${Number(r.days)} hari` : ""].filter(Boolean).join(" · ")}</div>${r.desc ? `<div class="pdesc">${esc(r.desc)}</div>` : ""}</div>`).join("")}</div>`
          : `<div class="meta">Tarif</div><div class="price" style="font-size:26px">Nego</div>`}
        <button class="btn pri block" data-app="Pasang proyek di aplikasi JasaGambar, lalu pekerja ini bisa mengirim penawaran. Masuk cukup dengan akun Google.">${ms("add_circle")}Pasang proyek</button>
        <button class="btn block" data-share>${ms("share")}Bagikan profil</button>
      </div>
      <div class="info">${ms("verified_user")}<span>Bayar lewat rekber JasaGambar. Dana baru diteruskan setelah hasil Anda terima.</span></div>
    </aside>
  </div>`;
}

// ---------- router ----------
async function route() {
  const h = location.hash.replace(/^#\/?/, "");
  const [a, b] = h.split("/").map((x) => decodeURIComponent(x || ""));
  document.querySelectorAll("[data-nav]").forEach((n) => n.classList.toggle("on", (a === "pekerja") === (n.dataset.nav === "pekerja") && !b));
  document.title = "JasaGambar · Jasa gambar MEP, arsitektur, dan struktur";
  window.scrollTo(0, 0);
  if (a === "proyek" && b) return projectDetail(b);
  if (a === "pekerja" && b) return talentDetail(b);
  if (a === "pekerja") { if (state.tab !== "pekerja") state.cat = ""; state.tab = "pekerja"; return home("pekerja"); }
  if (state.tab !== "proyek") state.cat = "";
  state.tab = "proyek"; return home("proyek");
}
// Tautan lama (#jelajah, #cara) diarahkan ke beranda.
addEventListener("hashchange", route);

// ---------- dialog & aksi ----------
const isIOS = /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
const standalone = matchMedia("(display-mode: standalone)").matches || navigator.standalone;
function openApp(msg) {
  $("#appMsg").textContent = msg || "Daftar, pasang proyek, kirim penawaran, chat, dan pembayaran rekber dilakukan di aplikasi JasaGambar. Masuk cukup dengan akun Google.";
  const links = [];
  if (PLAY_STORE_URL) links.push(`<a class="btn pri" href="${esc(PLAY_STORE_URL)}" rel="noopener">${ms("shop")}Google Play</a>`);
  if (APK_URL) links.push(`<a class="btn" href="${esc(APK_URL)}" rel="noopener">${ms("download")}Unduh APK</a>`);
  if (!links.length) links.push(`<span class="note">Aplikasi Android segera tersedia di Google Play.</span>`);
  $("#appLinks").innerHTML = links.join("");
  const tip = $("#iosTip");
  tip.innerHTML = isIOS && !standalone ? `Pengguna iPhone: ketuk ${ms("ios_share", "font-size:16px")} <b>Bagikan</b> di Safari, lalu <b>Tambahkan ke Layar Utama</b> untuk memasang JasaGambar.` : "";
  tip.classList.toggle("show", isIOS && !standalone);
  $("#appDlg").classList.add("open");
}
document.addEventListener("click", async (e) => {
  const t = e.target.closest("[data-app],[data-share],#appClose");
  if (!t) return;
  if (t.id === "appClose") return $("#appDlg").classList.remove("open");
  if (t.hasAttribute("data-share")) {
    const url = location.href;
    try { if (navigator.share) await navigator.share({ title: document.title, url }); else { await navigator.clipboard.writeText(url); t.innerHTML = `${ms("check")}Link disalin`; } } catch {}
    return;
  }
  openApp(t.dataset.app);
});
$("#appDlg").addEventListener("click", (e) => { if (e.target.id === "appDlg") $("#appDlg").classList.remove("open"); });
document.addEventListener("keydown", (e) => { if (e.key === "Escape") $("#appDlg").classList.remove("open"); });

document.querySelectorAll("[data-logo]").forEach((el) => { el.innerHTML = LOGO; });
if ("serviceWorker" in navigator) navigator.serviceWorker.register("sw.js").catch(() => {});
route();
