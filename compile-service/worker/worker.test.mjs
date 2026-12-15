// Uji gateway tanpa jaringan: node --test compile-service/worker/
import assert from "node:assert/strict";
import test from "node:test";
import worker from "./worker.js";

const ENGINE = "32961a037f41-amber7-0a1b2c3d";

function fakeKv() {
  const map = new Map();
  return {
    map,
    async get(key, type) {
      if (!map.has(key)) return null;
      const value = map.get(key);
      if (type === "arrayBuffer") return value.slice().buffer;
      return typeof value === "string" ? value : new TextDecoder().decode(value);
    },
    async put(key, value) {
      map.set(key, typeof value === "string" ? value : new Uint8Array(value));
    },
    async delete(key) {
      map.delete(key);
    },
  };
}

const env = () => ({
  JOBS: fakeKv(),
  GH_TOKEN: "ghp_fake",
  RUNNER_SECRET: "rahasia-panjang-acak",
  GH_REPO: "o/AmberCompile",
  GH_WORKFLOW: "compile.yml",
  GH_REF: "main",
  DAILY_LIMIT: "5",
  PER_IP_LIMIT: "3",
});

// Mod palsu: awalan zip + isi yang berbeda-beda.
function bundle(tag, size = 200) {
  const b = new Uint8Array(size);
  b.set([0x50, 0x4b, 0x03, 0x04]);
  b.set(new TextEncoder().encode(tag), 8);
  return b;
}
function body(...bundles) {
  const parts = [];
  for (const b of bundles) {
    const head = new Uint8Array(4);
    new DataView(head.buffer).setUint32(0, b.length);
    parts.push(head, b);
  }
  const out = new Uint8Array(parts.reduce((n, p) => n + p.length, 0));
  let at = 0;
  for (const p of parts) {
    out.set(p, at);
    at += p.length;
  }
  return out;
}

const post = (e, bytes, engine = ENGINE, ip = "1.1.1.1") =>
  worker.fetch(
    new Request(`https://gw.test/v1/build?engine=${engine}`, {
      method: "POST",
      body: bytes,
      headers: { "cf-connecting-ip": ip },
    }),
    e,
  );
const get = (e, path, headers = {}) => worker.fetch(new Request(`https://gw.test${path}`, { headers }), e);

// fetch global: GitHub dispatch dan status.json Release.
function mockFetch({ dispatchStatus = 204, releases = {} } = {}) {
  const calls = [];
  globalThis.fetch = async (url, init = {}) => {
    calls.push({ url: String(url), init });
    if (String(url).includes("/dispatches")) return new Response(null, { status: dispatchStatus });
    if (releases[String(url)] !== undefined) return new Response(releases[String(url)], { status: 200 });
    return new Response("nope", { status: 404 });
  };
  return calls;
}

test("kesehatan", async () => {
  const r = await get(env(), "/");
  assert.equal(r.status, 200);
  assert.equal((await r.json()).service, "amber-compile");
});

test("bentuk badan yang salah ditolak", async () => {
  mockFetch();
  const e = env();
  assert.equal((await post(e, new Uint8Array(0))).status, 400);
  assert.equal((await post(e, new Uint8Array([1, 2, 3]))).status, 400);
  assert.equal((await post(e, body(new Uint8Array(100)))).status, 400); // bukan zip
  assert.equal((await post(e, body(bundle("a")), "salah")).status, 400);
  const nine = Array.from({ length: 9 }, (_, i) => bundle("m" + i));
  assert.equal((await post(e, body(...nine))).status, 400);
  const big = new Uint8Array(9 * 1024 * 1024);
  assert.equal((await post(e, big)).status, 413);
});

test("build baru: dispatch, token, dan pekerjaan yang sama dipakai ulang", async () => {
  const calls = mockFetch();
  const e = env();
  const first = await post(e, body(bundle("a"), bundle("b")));
  assert.equal(first.status, 200);
  const job = await first.json();
  assert.equal(job.state, "queued");
  assert.match(job.job, /^[0-9a-f]{24}$/);
  const sent = calls.filter((c) => c.url.includes("/dispatches"));
  assert.equal(sent.length, 1);
  assert.match(sent[0].url, /repos\/o\/AmberCompile\/actions\/workflows\/compile\.yml\/dispatches$/);
  const payload = JSON.parse(sent[0].init.body);
  assert.equal(payload.ref, "main");
  assert.equal(payload.inputs.job, job.job);
  assert.equal(payload.inputs.engine, ENGINE);
  assert.equal(payload.inputs.gateway, "https://gw.test");
  assert.match(payload.inputs.token, /^[0-9a-f]{40}$/);
  assert.equal(sent[0].init.headers.authorization, "Bearer ghp_fake");

  // Urutan bundel tidak mengubah pekerjaan; permintaan kedua tidak men-dispatch lagi.
  const again = await (await post(e, body(bundle("b"), bundle("a")))).json();
  assert.equal(again.job, job.job);
  assert.equal(calls.filter((c) => c.url.includes("/dispatches")).length, 1);
  // Mesin lain = pekerjaan lain.
  const other = await (await post(e, body(bundle("a"), bundle("b")), "32961a037f41-amber7-ffffffff")).json();
  assert.notEqual(other.job, job.job);
});

test("runner: bundel hanya dengan token; laporan building lalu failed", async () => {
  mockFetch();
  const e = env();
  const job = await (await post(e, body(bundle("x")))).json();
  assert.equal((await get(e, `/v1/bundle/${job.job}`)).status, 403);
  assert.equal((await get(e, `/v1/bundle/${job.job}`, { authorization: "Bearer salah" })).status, 403);

  // Token benar diambil dari dispatch terakhir.
  const calls = mockFetch();
  const e2 = env();
  const j2 = await (await post(e2, body(bundle("y")))).json();
  const t2 = JSON.parse(calls.find((c) => c.url.includes("/dispatches")).init.body).inputs.token;
  const ok = await get(e2, `/v1/bundle/${j2.job}`, { authorization: `Bearer ${t2}` });
  assert.equal(ok.status, 200);
  assert.deepEqual([...new Uint8Array(await ok.arrayBuffer())].slice(0, 8), [0, 0, 0, 200, 0x50, 0x4b, 3, 4]);
  // Token pekerjaan lain tidak berlaku.
  assert.equal((await get(e2, `/v1/bundle/${job.job}`, { authorization: `Bearer ${t2}` })).status, 403);

  const rep = (state, extra = {}, auth = t2) =>
    worker.fetch(
      new Request(`https://gw.test/v1/report/${j2.job}`, {
        method: "POST",
        headers: { authorization: `Bearer ${auth}` },
        body: JSON.stringify({ state, ...extra }),
      }),
      e2,
    );
  assert.equal((await rep("building", {}, "salah")).status, 403);
  assert.equal((await rep("building")).status, 200);
  const building = await (await get(e2, `/v1/job/${j2.job}`)).json();
  assert.equal(building.state, "building");
  assert.ok(building.seconds >= 0);
  await rep("failed", { error: "Mod ditolak: build.rs\u0007\nbaris dua" });
  const failed = await (await get(e2, `/v1/job/${j2.job}`)).json();
  assert.equal(failed.state, "failed");
  assert.equal(failed.error, "Mod ditolak: build.rs\nbaris dua");
  // Gagal tidak bisa dibalik oleh laporan "building".
  await rep("building");
  assert.equal((await (await get(e2, `/v1/job/${j2.job}`)).json()).state, "failed");
});

test("selesai hanya dari status.json Release, dan lib dialihkan ke sana", async () => {
  const calls = mockFetch();
  const e = env();
  const job = await (await post(e, body(bundle("z")))).json();
  const base = `https://github.com/o/AmberCompile/releases/download/b-${job.job}`;
  const sha = "a".repeat(64);
  const good = { job: job.job, engine: ENGINE, sha256: sha, size: 50_000_000, mods: ["amber_lyrics", "z_mod"] };

  // Belum ada Release: masih antre; lib belum siap.
  assert.equal((await (await get(e, `/v1/job/${job.job}`)).json()).state, "queued");
  assert.equal((await get(e, `/v1/job/${job.job}/lib`)).status, 409);

  // status.json palsu (pekerjaan atau mesin lain, sha rusak, mod tidak sah) tidak diterima.
  for (const bad of [
    { ...good, job: "0".repeat(24) },
    { ...good, engine: "32961a037f41-amber7-ffffffff" },
    { ...good, sha256: "xyz" },
    { ...good, size: 10 },
    { ...good, mods: ["../x"] },
  ]) {
    mockFetch({ releases: { [`${base}/status.json`]: JSON.stringify(bad) } });
    assert.equal((await (await get(e, `/v1/job/${job.job}`)).json()).state, "queued");
  }
  mockFetch({ releases: { [`${base}/status.json`]: "null" } });
  assert.equal((await (await get(e, `/v1/job/${job.job}`)).json()).state, "queued");

  mockFetch({ releases: { [`${base}/status.json`]: JSON.stringify(good) } });
  const done = await (await get(e, `/v1/job/${job.job}`)).json();
  assert.equal(done.state, "done");
  assert.equal(done.sha256, sha);
  assert.equal(done.size, 50_000_000);
  // Bentuk yang dibaca mesin dan NativeMods.java (build.json): objek dengan id dan izin.
  assert.deepEqual(done.build.mods, [
    { id: "amber_lyrics", permissions: [] },
    { id: "z_mod", permissions: [] },
  ]);
  assert.equal(done.build.abi, "arm64-v8a");

  const lib = await get(e, `/v1/job/${job.job}/lib`);
  assert.equal(lib.status, 302);
  assert.equal(lib.headers.get("location"), `${base}/libhorizon_android.so`);

  // Setelah selesai, meminta hal yang sama langsung mengembalikan hasilnya tanpa dispatch baru.
  const calls2 = mockFetch();
  const again = await (await post(e, body(bundle("z")))).json();
  assert.equal(again.state, "done");
  assert.equal(calls2.filter((c) => c.url.includes("/dispatches")).length, 0);
  assert.ok(calls.length > 0);
});

test("dispatch ditolak GitHub: gagal dan bundel dihapus", async () => {
  mockFetch({ dispatchStatus: 404 });
  const e = env();
  const r = await post(e, body(bundle("q")));
  assert.equal(r.status, 502);
  const j = await r.json();
  assert.equal(j.state, "failed");
  assert.equal(e.JOBS.map.has(`bundle:${j.job}`), false);
});

test("pekerjaan yang terlalu lama dianggap gagal", async () => {
  mockFetch();
  const e = env();
  const job = await (await post(e, body(bundle("old")))).json();
  const record = JSON.parse(e.JOBS.map.get(`job:${job.job}`));
  record.created -= 3 * 3600;
  e.JOBS.map.set(`job:${job.job}`, JSON.stringify(record));
  const after = await (await get(e, `/v1/job/${job.job}`)).json();
  assert.equal(after.state, "failed");
  // Game di dalam mesin tidak mengirim bahasa: Inggris. Peluncur meminta lang=id.
  assert.match(after.error, /took too long/);
  const indonesian = await (await get(e, `/v1/job/${job.job}?lang=id`)).json();
  assert.match(indonesian.error, /terlalu lama/);
});

test("batas harian per alamat dan untuk semua", async () => {
  mockFetch();
  const e = env();
  for (let i = 0; i < 3; i++) assert.equal((await post(e, body(bundle("ip" + i)), ENGINE, "9.9.9.9")).status, 200);
  assert.equal((await post(e, body(bundle("ip3")), ENGINE, "9.9.9.9")).status, 429);
  // Permintaan yang sama (sudah ada) tidak dihitung.
  assert.equal((await post(e, body(bundle("ip0")), ENGINE, "9.9.9.9")).status, 200);
  // Alamat lain masih boleh sampai batas semua (5).
  assert.equal((await post(e, body(bundle("o1")), ENGINE, "8.8.8.8")).status, 200);
  assert.equal((await post(e, body(bundle("o2")), ENGINE, "8.8.8.8")).status, 200);
  const all = await post(e, body(bundle("o3")), ENGINE, "7.7.7.7");
  assert.equal(all.status, 429);
});

test("alamat tak dikenal dan job tak ada", async () => {
  const e = env();
  assert.equal((await get(e, "/v1/nope")).status, 404);
  assert.equal((await get(e, `/v1/job/${"0".repeat(24)}`)).status, 404);
});
