// Gateway layanan "Compile mod Rust" Amber: Cloudflare Worker (module). Panduan: compile-service/README.md.
//
// Tugasnya kecil: menerima mod dari aplikasi, menyimpannya sebentar, menyuruh GitHub Actions di repo pembangun
// (GH_REPO) mengompilasinya, lalu memberi tahu aplikasi kapan hasilnya siap dan dari mana diunduh. Library hasilnya TIDAK
// lewat sini: ia terbit sebagai berkas Release publik di repo pembangun, dan aplikasi mengunduhnya dari sana.
//
// Keamanan: runner mengirim laporan "sedang membangun" atau "gagal" dengan token per-pekerjaan (HMAC), tapi token itu
// tampil di halaman run yang publik, jadi laporan hanya dipercaya untuk kemajuan, tidak pernah untuk hasil. Hasil
// ("selesai") HANYA diputuskan oleh status.json yang diterbitkan workflow sebagai berkas Release repo pembangun (hanya
// workflow dengan izin menulis yang bisa membuatnya); SHA-256 dan ukuran library diambil dari sana.
//
// Butuh: KV `JOBS`; rahasia `GH_TOKEN` (token GitHub dengan izin Actions: write HANYA untuk repo pembangun) dan
// `RUNNER_SECRET` (acak, panjang); variabel `GH_REPO` (pemilik/nama), `GH_WORKFLOW` (compile.yml), `GH_REF` (main),
// `DAILY_LIMIT` (build baru sehari untuk semua orang), `PER_IP_LIMIT` (sehari per alamat). `RELEASE_BASE` dan `GITHUB_API`
// hanya untuk pengujian lokal (bawaannya github.com dan api.github.com).

const MAX_BODY = 8 * 1024 * 1024;
const MAX_BUNDLES = 8;
const JOB_TTL = 7 * 24 * 3600;
const BUNDLE_TTL = 12 * 3600;
const FAIL_REMEMBERED = 3600; // gagal: dicatat segini lama, lalu boleh dibangun lagi
const MAX_RUNNING = 110 * 60; // lebih lama dari ini = dianggap hilang
const ENGINE = /^[0-9a-f]{12}-[a-z0-9]{1,20}-[0-9a-f]{8}$/;
const JOB = /^[0-9a-f]{24}$/;
const MOD_ID = /^[a-z0-9_]{1,64}$/;

const json = (status, body, headers = {}) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", ...headers },
  });
const fail = (status, error) => json(status, { error });

// Pesan tetap untuk pemain. Peluncur Amber meminta bahasa Indonesia (`lang=id`, lalu menerjemahkannya sendiri); game
// di dalam mesin tidak mengirim apa-apa dan mendapat bahasa Inggris.
const MESSAGES = {
  engine: ["Versi mesin tidak dikenal. Perbarui aplikasi.", "Unknown engine version. Update the app."],
  big: ["Mod terlalu besar (maksimal 8 MB bersama-sama).", "The mods are too big (8 MB at most, all together)."],
  files: [
    "Berkas mod tidak sah: yang dikirim harus .hnmod (zip), paling banyak 8.",
    "Not valid mod files: send .hnmod files (zip), at most 8.",
  ],
  perIp: ["Batas compile harianmu habis. Coba lagi besok.", "Your daily compile limit is used up. Try again tomorrow."],
  everyone: [
    "Batas compile hari ini untuk semua pemain sudah tercapai. Coba lagi besok.",
    "Today's compile limit for all players has been reached. Try again tomorrow.",
  ],
  dispatch: ["GitHub menolak memulai build. Coba lagi nanti.", "GitHub refused to start the build. Try again later."],
  timeout: ["Build terlalu lama dan dibatalkan. Coba lagi nanti.", "The build took too long and was cancelled. Try again later."],
  gone: ["Pekerjaan tidak ditemukan. Kirim ulang modnya.", "Job not found. Send the mods again."],
  notReady: ["Library belum siap.", "The library is not ready yet."],
};
const said = (request, key) => MESSAGES[key][new URL(request.url).searchParams.get("lang") === "id" ? 0 : 1];

const hex = (buffer) => [...new Uint8Array(buffer)].map((b) => b.toString(16).padStart(2, "0")).join("");
const sha256 = async (data) => hex(await crypto.subtle.digest("SHA-256", data));
const text = (s) => new TextEncoder().encode(s);

async function hmac(secret, message) {
  const key = await crypto.subtle.importKey("raw", text(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
  return hex(await crypto.subtle.sign("HMAC", key, text(message)));
}

function sameText(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

const now = () => Math.floor(Date.now() / 1000);
const tokenOf = (env, job) => hmac(env.RUNNER_SECRET, `job:${job}`).then((h) => h.slice(0, 40));

async function runnerAllowed(request, env, job) {
  const header = request.headers.get("authorization") || "";
  const given = header.startsWith("Bearer ") ? header.slice(7) : "";
  return sameText(given, await tokenOf(env, job));
}

/** Bundel dalam badan permintaan: [u32 besar][byte]... dan tiap satu berupa zip. null bila bentuknya salah. */
function readBundles(bytes) {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
  const bundles = [];
  let at = 0;
  while (at < bytes.length) {
    if (at + 4 > bytes.length || bundles.length >= MAX_BUNDLES) return null;
    const size = view.getUint32(at);
    at += 4;
    if (size < 30 || at + size > bytes.length) return null;
    const bundle = bytes.subarray(at, at + size);
    if (!(bundle[0] === 0x50 && bundle[1] === 0x4b && bundle[2] === 0x03 && bundle[3] === 0x04)) return null;
    bundles.push(bundle);
    at += size;
  }
  return bundles.length ? bundles : null;
}

async function jobIdOf(engine, bundles) {
  const sums = [];
  for (const b of bundles) sums.push(await sha256(b));
  sums.sort();
  return (await sha256(text(`${engine}\n${sums.join("\n")}`))).slice(0, 24);
}

const releaseUrl = (env, job, name) => `${env.RELEASE_BASE || "https://github.com"}/${env.GH_REPO}/releases/download/b-${job}/${name}`;

async function loadJob(env, id) {
  const raw = await env.JOBS.get(`job:${id}`);
  return raw ? JSON.parse(raw) : null;
}
const saveJob = (env, job) => env.JOBS.put(`job:${job.job}`, JSON.stringify(job), { expirationTtl: JOB_TTL });

/** Isi job yang aman dikirim ke aplikasi. */
function publicJob(job, request) {
  const out = { job: job.job, state: job.state };
  if (job.code && MESSAGES[job.code]) out.error = said(request, job.code);
  else if (job.error) out.error = job.error;
  if (job.state === "done") {
    out.sha256 = job.sha256;
    out.size = job.size;
    // Bentuk yang dibaca mesin (build.json): tiap mod berupa objek dengan id dan izin Android yang dibutuhkannya.
    out.build = { ...job.build, mods: (job.build.mods || []).map((id) => ({ id, permissions: [] })), abi: "arm64-v8a" };
  }
  if (job.state === "building" && job.started) out.seconds = Math.max(0, now() - job.started);
  return out;
}

/** status.json dari Release: satu-satunya bukti selesai. null bila belum ada atau tidak sah. */
async function releaseStatus(env, job) {
  let response;
  try {
    response = await fetch(releaseUrl(env, job.job, "status.json"), { redirect: "follow" });
  } catch {
    return null;
  }
  if (!response.ok) return null;
  let s;
  try {
    s = JSON.parse(await response.text());
  } catch {
    return null;
  }
  if (!s || typeof s !== "object") return null;
  const mods = Array.isArray(s.mods) ? s.mods : null;
  if (
    s.job !== job.job ||
    s.engine !== job.engine ||
    typeof s.sha256 !== "string" ||
    !/^[0-9a-f]{64}$/.test(s.sha256) ||
    !Number.isInteger(s.size) ||
    s.size < 1024 ||
    s.size > 400 * 1024 * 1024 ||
    !mods ||
    mods.length > 64 ||
    !mods.every((m) => typeof m === "string" && MOD_ID.test(m))
  ) {
    return null;
  }
  return { sha256: s.sha256, size: s.size, mods };
}

/** Memperbarui pekerjaan yang sedang jalan: selesai (dari Release) atau terlalu lama. */
async function refresh(env, job) {
  if (job.state !== "queued" && job.state !== "building") return job;
  const found = await releaseStatus(env, job);
  if (found) {
    job = {
      ...job,
      state: "done",
      sha256: found.sha256,
      size: found.size,
      build: { mods: found.mods, engine: job.engine, built: now() },
    };
    await saveJob(env, job);
    return job;
  }
  if (now() - job.created > MAX_RUNNING) {
    job = { ...job, state: "failed", code: "timeout", failedAt: now() };
    await saveJob(env, job);
  }
  return job;
}

async function counter(env, key, limit) {
  const used = parseInt((await env.JOBS.get(key)) || "0", 10) || 0;
  if (used >= limit) return false;
  await env.JOBS.put(key, String(used + 1), { expirationTtl: 2 * 24 * 3600 });
  return true;
}

async function dispatch(env, request, job) {
  const origin = new URL(request.url).origin;
  const response = await fetch(`${env.GITHUB_API || "https://api.github.com"}/repos/${env.GH_REPO}/actions/workflows/${env.GH_WORKFLOW}/dispatches`, {
    method: "POST",
    headers: {
      authorization: `Bearer ${env.GH_TOKEN}`,
      accept: "application/vnd.github+json",
      "x-github-api-version": "2022-11-28",
      "user-agent": "amber-compile-gateway",
      "content-type": "application/json",
    },
    body: JSON.stringify({
      ref: env.GH_REF || "main",
      inputs: { job: job.job, engine: job.engine, gateway: origin, token: await tokenOf(env, job.job) },
    }),
  });
  return response.status;
}

async function build(request, env) {
  const url = new URL(request.url);
  const engine = url.searchParams.get("engine") || "";
  if (!ENGINE.test(engine)) return fail(400, said(request, "engine"));
  const declared = parseInt(request.headers.get("content-length") || "0", 10);
  if (declared > MAX_BODY) return fail(413, said(request, "big"));
  const body = new Uint8Array(await request.arrayBuffer());
  if (body.length > MAX_BODY) return fail(413, said(request, "big"));
  const bundles = readBundles(body);
  if (!bundles) return fail(400, said(request, "files"));

  const id = await jobIdOf(engine, bundles);
  const known = await loadJob(env, id);
  if (known) {
    const current = await refresh(env, known);
    const failedAgo = now() - (current.failedAt || 0);
    // Yang sama dipakai ulang: selesai, sedang jalan, atau baru gagal. Gagal lama boleh dicoba lagi.
    if (current.state !== "failed" || failedAgo < FAIL_REMEMBERED) return json(200, publicJob(current, request));
  }

  const ip = request.headers.get("cf-connecting-ip") || "unknown";
  const day = new Date().toISOString().slice(0, 10);
  const who = (await sha256(text(`${ip}|${env.RUNNER_SECRET}`))).slice(0, 16);
  if (!(await counter(env, `rl:${day}:${who}`, parseInt(env.PER_IP_LIMIT || "6", 10)))) {
    return fail(429, said(request, "perIp"));
  }
  if (!(await counter(env, `rl:${day}:all`, parseInt(env.DAILY_LIMIT || "120", 10)))) {
    return fail(429, said(request, "everyone"));
  }

  await env.JOBS.put(`bundle:${id}`, body, { expirationTtl: BUNDLE_TTL });
  const job = { job: id, engine, state: "queued", created: now() };
  await saveJob(env, job);
  let status = 0;
  try {
    status = await dispatch(env, request, job);
  } catch {
    status = 0;
  }
  if (status !== 204) {
    const failed = { ...job, state: "failed", failedAt: now(), code: "dispatch" };
    await saveJob(env, failed);
    await env.JOBS.delete(`bundle:${id}`);
    return json(502, publicJob(failed, request));
  }
  return json(200, publicJob(job, request));
}

async function report(request, env, id) {
  if (!(await runnerAllowed(request, env, id))) return fail(403, "Token tidak cocok.");
  const job = await loadJob(env, id);
  if (!job) return fail(404, "Pekerjaan tidak ada.");
  let data;
  try {
    data = await request.json();
  } catch {
    return fail(400, "Laporan tidak terbaca.");
  }
  if (job.state === "queued" && data.state === "building") {
    await saveJob(env, { ...job, state: "building", started: now() });
  } else if ((job.state === "queued" || job.state === "building") && data.state === "failed") {
    const message = String(data.error || "Build gagal.").replace(/[^\P{C}\n]/gu, "").slice(0, 600);
    await saveJob(env, { ...job, state: "failed", failedAt: now(), error: message });
  }
  return json(200, { ok: true });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";
    try {
      if (path === "/" && request.method === "GET") return json(200, { ok: true, service: "amber-compile" });
      if (path === "/v1/build" && request.method === "POST") return await build(request, env);

      let m = path.match(/^\/v1\/job\/([0-9a-f]{24})(\/lib)?$/);
      if (m && request.method === "GET") {
        const job = await loadJob(env, m[1]);
        if (!job) return fail(404, said(request, "gone"));
        const current = await refresh(env, job);
        if (!m[2]) return json(200, publicJob(current, request));
        if (current.state !== "done") return fail(409, said(request, "notReady"));
        return new Response(null, { status: 302, headers: { location: releaseUrl(env, current.job, "libhorizon_android.so") } });
      }

      m = path.match(/^\/v1\/bundle\/([0-9a-f]{24})$/);
      if (m && request.method === "GET") {
        if (!(await runnerAllowed(request, env, m[1]))) return fail(403, "Token tidak cocok.");
        const bytes = await env.JOBS.get(`bundle:${m[1]}`, "arrayBuffer");
        if (!bytes) return fail(404, "Mod sudah dihapus dari penyimpanan.");
        return new Response(bytes, { headers: { "content-type": "application/octet-stream", "cache-control": "no-store" } });
      }

      m = path.match(/^\/v1\/report\/([0-9a-f]{24})$/);
      if (m && request.method === "POST") return await report(request, env, m[1]);
    } catch (error) {
      return fail(500, "Gateway bermasalah: " + String((error && error.message) || error).slice(0, 120));
    }
    return fail(404, "Alamat tidak dikenal.");
  },
};
