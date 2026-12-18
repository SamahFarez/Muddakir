/* Muddakir AI recitation listener.
   Model: HisnLabs Tajweed v2 (Apache-2.0) — hears a recited ayah and writes it in the Quran phonetic script, for Hafs or Warsh.
   Rule engine: a JavaScript port of HisnLabs' imam.py (Apache-2.0): compares what was heard with the expected script of the
   ayah (precomputed with quran-transcript, files in ai/ref/h and ai/ref/w) and gives per-word remarks.
   Everything runs on the phone: the audio never leaves the device. */
(function () {
  "use strict";
  const BASE = (document.currentScript && document.currentScript.src) ? document.currentScript.src.replace(/air\.js.*$/, "") : "ai/";
  const MODEL_URL = "https://huggingface.co/HisnLabs/tajweed-v2/resolve/main/onnx/model-int8.onnx";
  const CACHE = "muddakir-ai-v1";
  const PH = ["ء","ب","ت","ث","ج","ح","خ","د","ذ","ر","ز","س","ش","ص","ض","ط","ظ","ع","غ","ف","ق","ك","ل","م","ن","ه","و","ي","ا","ۦ","ۥ","َ","ُ","ِ","۪","ـ","ٲ","ڇ","ں","۾","ۜ","ؙ"];
  const LEAD = Math.round(16000 * 0.4);
  const LONG = { "ا": "alif", "ۥ": "waw", "ۦ": "yaa" };
  const HARAKAT = new Set(["َ", "ُ", "ِ"]);
  const ONSET = 3;
  const KINDS = ["madd", "qalqalah", "ikhfa", "iqlab", "ghunnah", "idgham_ghunnah", "idgham", "shadda"];
  const RULES = ["NormalMaddRule", "MonfaselMaddRule", "MottaselMaddRule", "MottaselMaddPauseRule", "LazemMaddRule", "AaredMaddRule", "LeenMaddRule", "BadalMadd", "LeenHamzaMadd"];
  const MADD = {
    NormalMaddRule: ["المد الطبيعي", "natural madd", "madd naturel"],
    MonfaselMaddRule: ["المد المنفصل", "separated madd (munfasil)", "madd munfasil"],
    MottaselMaddRule: ["المد المتصل", "joined madd (muttasil)", "madd muttasil"],
    MottaselMaddPauseRule: ["المد المتصل وقفا", "joined madd at a stop", "madd muttasil à l’arrêt"],
    LazemMaddRule: ["المد اللازم", "necessary madd (lazim)", "madd lazim"],
    AaredMaddRule: ["المد العارض للسكون", "madd before a stop (ʿarid)", "madd ʿarid (à l’arrêt)"],
    LeenMaddRule: ["مد اللين", "soft madd (lin)", "madd lin"],
    BadalMadd: ["مد البدل", "madd after a hamza (badal)", "madd badal"],
    LeenHamzaMadd: ["مد اللين المهموز", "soft madd before a hamza (lin)", "madd lin devant une hamza"]
  };
  const WARSH_GOLDEN = { MonfaselMaddRule: 6, MottaselMaddRule: 6, MottaselMaddPauseRule: 6 };
  const TIME_SIX = 8.3, TIME_FIVE = 7.0;
  const LI = { ar: 0, en: 1, fr: 2 };
  const COUNTS_AR = { 2: "حركتان", 3: "ثلاث حركات", 4: "أربع حركات", 5: "خمس حركات", 6: "ست حركات" };
  const counts = (n, l) => l === "ar" ? (n ? (COUNTS_AR[n] || n + " حركات") : "بلا مد") : n + (l === "fr" ? " temps" : " counts");
  const VOWEL = { "َ": ["فتحة", "a (fatha)", "a (fatha)"], "ُ": ["ضمة", "u (damma)", "ou (damma)"], "ِ": ["كسرة", "i (kasra)", "i (kasra)"] };
  const T = {
    madd_short: ["{name}: {heard} بدل {want}", "{name} too short: {heard} instead of {want}", "{name} trop court : {heard} au lieu de {want}"],
    madd_long: ["{name}: {heard} بدل {want}", "{name} too long: {heard} instead of {want}", "{name} trop long : {heard} au lieu de {want}"],
    madd_missing: ["{name}: المد محذوف", "{name} dropped: the vowel must be lengthened", "{name} oublié : la voyelle doit être allongée"],
    madd_added: ["مد زائد في غير موضعه", "a vowel lengthened where there is no madd", "une voyelle allongée là où il n’y a pas de madd"],
    madd_uneven: ["{name}: سوِّ بين المدود ({lens})", "{name}: keep the same length every time ({lens})", "{name} : garde la même longueur à chaque fois ({lens})"],
    ghunnah_short: ["الغنة ناقصة: أطِل الغنة حركتين", "ghunnah too short: hold the nasal sound for 2 counts", "ghunna trop courte : tiens le son nasal 2 temps"],
    ikhfa_izhar: ["إخفاء: أظهرتَ النون، والصواب إخفاؤها مع الغنة", "ikhfaʾ: the nun was pronounced clearly; hide it with ghunnah", "ikhfaʾ : le noun a été prononcé clairement ; il faut le cacher avec la ghunna"],
    ikhfa_short: ["إخفاء: الغنة قصيرة", "ikhfaʾ: the ghunnah is too short", "ikhfaʾ : la ghunna est trop courte"],
    iqlab_missed: ["إقلاب: تُقلب النون ميمًا مخفاة مع الغنة", "iqlab: the nun becomes a hidden mim with ghunnah before ب", "iqlab : le noun devient un mim caché avec ghunna devant ب"],
    idgham_missed: ["إدغام: أظهرتَ النون، والصواب إدغامها في {letter}", "idgham: the nun was pronounced; merge it into {letter}", "idgham : le noun a été prononcé ; il faut le fondre dans {letter}"],
    idgham_ghunnah_short: ["إدغام بغنة: الغنة ناقصة", "idgham with ghunnah: the ghunnah is missing", "idgham avec ghunna : la ghunna manque"],
    shadda_missing: ["الشدة على {letter} غير ظاهرة", "the shadda on {letter} was not pronounced", "la chadda sur {letter} n’a pas été prononcée"],
    qalqalah_missing: ["القلقلة غير ظاهرة على {letter}", "qalqalah missing on {letter}: let it bounce", "qalqala absente sur {letter} : fais-la rebondir"],
    letter: ["نطقتَ {heard} بدل {want}", "pronounced {heard} instead of {want}", "{heard} prononcé au lieu de {want}"],
    vowel: ["الحركة: {heard} بدل {want}", "wrong vowel: {heard} instead of {want}", "mauvaise voyelle : {heard} au lieu de {want}"],
    dropped: ["سقط حرف: {want}", "a sound was dropped: {want}", "un son a été omis : {want}"],
    added: ["زيادة: {heard}", "an extra sound: {heard}", "un son en trop : {heard}"],
    word_missing: ["لم تُقرأ هذه الكلمة", "this word was not heard", "ce mot n’a pas été entendu"],
    warsh_naql: ["ورش (النقل): تُنقل حركة الهمزة إلى الساكن قبلها ولا تُنطق الهمزة", "Warsh (naql): the hamza's vowel moves to the letter before it, and the hamza is not pronounced", "Warsh (naql) : la voyelle de la hamza passe à la lettre d’avant, et la hamza ne se prononce pas"],
    warsh_ibdal: ["ورش (الإبدال): تُبدل الهمزة حرف مدّ ولا تُنطق همزةً", "Warsh (ibdal): the hamza becomes a long vowel, it is not pronounced as a hamza", "Warsh (ibdal) : la hamza devient une voyelle longue, elle ne se prononce pas"],
    warsh_hamza: ["ورش: لا تُنطق الهمزة هنا", "Warsh: the hamza is not pronounced here", "Warsh : la hamza ne se prononce pas ici"]
  };
  const msg = (kind, l, k) => T[kind][LI[l]].replace(/\{(\w+)\}/g, (_, a) => (k && k[a] != null) ? k[a] : "");

  /* ---------- Levenshtein opcodes (same shape as python-Levenshtein) ---------- */
  function opcodes(A, B) {
    /* like python-Levenshtein: the common prefix and suffix are matched first */
    let p = 0; while (p < A.length && p < B.length && A[p] === B[p]) p++;
    let q = 0; while (q < A.length - p && q < B.length - p && A[A.length - 1 - q] === B[B.length - 1 - q]) q++;
    const mid = opcodesDP(A.slice(p, A.length - q), B.slice(p, B.length - q)).map(o => [o[0], o[1] + p, o[2] + p, o[3] + p, o[4] + p]);
    const out = [];
    if (p) out.push(["equal", 0, p, 0, p]);
    for (const o of mid) { const l = out[out.length - 1]; if (l && l[0] === o[0] && l[2] === o[1] && l[4] === o[3]) { l[2] = o[2]; l[4] = o[4]; } else out.push(o); }
    if (q) { const o = ["equal", A.length - q, A.length, B.length - q, B.length]; const l = out[out.length - 1]; if (l && l[0] === "equal" && l[2] === o[1]) { l[2] = o[2]; l[4] = o[4]; } else out.push(o); }
    return out;
  }
  function opcodesDP(a, b) {
    const n = a.length, m = b.length, W = m + 1, D = new Uint32Array((n + 1) * W);
    for (let i = 0; i <= n; i++) D[i * W] = i;
    for (let j = 0; j <= m; j++) D[j] = j;
    for (let i = 1; i <= n; i++) for (let j = 1; j <= m; j++) {
      const c = a[i - 1] === b[j - 1] ? 0 : 1;
      D[i * W + j] = Math.min(D[(i - 1) * W + j - 1] + c, D[(i - 1) * W + j] + 1, D[i * W + j - 1] + 1);
    }
    const ops = []; let i = n, j = m;
    while (i > 0 || j > 0) {
      const eq = i > 0 && j > 0 && a[i - 1] === b[j - 1];
      if (eq && D[i * W + j] === D[(i - 1) * W + j - 1]) { ops.push(["equal", i - 1, j - 1]); i--; j--; }
      else if (i > 0 && D[i * W + j] === D[(i - 1) * W + j] + 1) { ops.push(["delete", i - 1, j]); i--; }
      else if (j > 0 && D[i * W + j] === D[i * W + j - 1] + 1) { ops.push(["insert", i, j - 1]); j--; }
      else { ops.push(["replace", i - 1, j - 1]); i--; j--; }
    }
    ops.reverse();
    const out = [];
    for (const [t, x, y] of ops) {
      const last = out[out.length - 1];
      const i1 = x, i2 = t === "insert" ? x : x + 1, j1 = y, j2 = t === "delete" ? y : y + 1;
      if (last && last[0] === t && last[2] === i1 && last[4] === j1) { last[2] = i2; last[4] = j2; }
      else out.push([t, i1, i2, j1, j2]);
    }
    return out;
  }
  const lev = (a, b) => { let d = 0; for (const o of opcodes(a, b)) if (o[0] !== "equal") d += Math.max(o[2] - o[1], o[4] - o[3]); return d; };

  /* ---------- Whisper 80-bin log-mel (faster-whisper's FeatureExtractor, no 30 s padding) ---------- */
  let MELF = null, COS = null, SIN = null, WIN = null;
  function melInit() {
    if (MELF) return;
    const sr = 16000, nfft = 400, nm = 80, nb = nfft / 2 + 1;
    const fft = Array.from({ length: nb }, (_, k) => k * sr / nfft);
    const mels = Array.from({ length: nm + 2 }, (_, i) => i * 45.245640471924965 / (nm + 1));
    const fsp = 200 / 3, minLogHz = 1000, minLogMel = minLogHz / fsp, logstep = Math.log(6.4) / 27;
    const freqs = mels.map(m => m >= minLogMel ? minLogHz * Math.exp(logstep * (m - minLogMel)) : fsp * m);
    MELF = [];
    for (let i = 0; i < nm; i++) {
      const row = new Float32Array(nb), en = 2 / (freqs[i + 2] - freqs[i]);
      for (let k = 0; k < nb; k++) {
        const lower = -(freqs[i] - fft[k]) / (freqs[i + 1] - freqs[i]), upper = (freqs[i + 2] - fft[k]) / (freqs[i + 2] - freqs[i + 1]);
        row[k] = Math.max(0, Math.min(lower, upper)) * en;
      }
      let a = 0, b = nb - 1; while (a < nb && !row[a]) a++; while (b > a && !row[b]) b--;
      MELF.push({ a, b, w: row });
    }
    COS = new Float32Array(nb * nfft); SIN = new Float32Array(nb * nfft);
    for (let k = 0; k < nb; k++) for (let n = 0; n < nfft; n++) { const t = 2 * Math.PI * k * n / nfft; COS[k * nfft + n] = Math.cos(t); SIN[k * nfft + n] = Math.sin(t); }
    WIN = new Float32Array(nfft); for (let n = 0; n < nfft; n++) WIN[n] = 0.5 - 0.5 * Math.cos(2 * Math.PI * n / nfft);
  }
  function logMel(x) {
    melInit();
    const nfft = 400, hop = 160, nb = 201, pad = 200, L = x.length + 2 * pad;
    const y = new Float32Array(L);
    for (let i = 0; i < L; i++) { let k = i - pad; if (k < 0) k = -k; if (k >= x.length) k = 2 * (x.length - 1) - k; y[i] = x[Math.max(0, Math.min(x.length - 1, k))]; }
    const nfr = 1 + Math.floor((L - nfft) / hop) - 1;  /* the last frame is dropped */
    const out = new Float32Array(80 * nfr), fr = new Float32Array(nfft), pw = new Float32Array(nb);
    let mx = -Infinity;
    for (let f = 0; f < nfr; f++) {
      const o = f * hop; for (let n = 0; n < nfft; n++) fr[n] = y[o + n] * WIN[n];
      for (let k = 0; k < nb; k++) { let re = 0, im = 0; const b = k * nfft; for (let n = 0; n < nfft; n++) { re += fr[n] * COS[b + n]; im -= fr[n] * SIN[b + n]; } pw[k] = re * re + im * im; }
      for (let m = 0; m < 80; m++) { const F = MELF[m]; let s = 0; for (let k = F.a; k <= F.b; k++) s += F.w[k] * pw[k]; const v = Math.log10(Math.max(s, 1e-10)); out[m * nfr + f] = v; if (v > mx) mx = v; }
    }
    for (let i = 0; i < out.length; i++) out[i] = (Math.max(out[i], mx - 8) + 4) / 4;
    return { data: out, frames: nfr };
  }

  /* ---------- model ---------- */
  const AIR = { state: "idle", progress: 0, err: "" };
  let sess = null, loading = null;
  function loadScript(src) { return new Promise((ok, no) => { const s = document.createElement("script"); s.src = src; s.onload = ok; s.onerror = () => no(new Error("script " + src)); document.head.appendChild(s); }); }
  async function modelBytes(onp) {
    let cache = null; try { cache = await caches.open(CACHE); const hit = await cache.match(MODEL_URL); if (hit) return new Uint8Array(await hit.arrayBuffer()); } catch (e) { }
    const r = await fetch(MODEL_URL); if (!r.ok) throw new Error("model " + r.status);
    const total = +r.headers.get("content-length") || 23e6; const rd = r.body.getReader(); const parts = []; let got = 0;
    for (;;) { const { done, value } = await rd.read(); if (done) break; parts.push(value); got += value.length; onp && onp(Math.min(.99, got / total)); }
    const buf = new Uint8Array(got); let o = 0; for (const p of parts) { buf.set(p, o); o += p.length; }
    try { if (cache) await cache.put(MODEL_URL, new Response(buf, { headers: { "content-type": "application/octet-stream" } })); } catch (e) { }
    return buf;
  }
  AIR.isCached = async () => { try { const c = await caches.open(CACHE); return !!(await c.match(MODEL_URL)); } catch (e) { return false; } };
  AIR.load = function (onp) {
    if (sess) return Promise.resolve(sess);
    if (loading) return loading;
    AIR.state = "loading";
    loading = (async () => {
      if (!window.ort) await loadScript(BASE + "ort/ort.wasm.min.js");
      ort.env.wasm.wasmPaths = BASE + "ort/"; ort.env.wasm.numThreads = 1;
      const bytes = await modelBytes(onp);
      sess = await ort.InferenceSession.create(bytes, { executionProviders: ["wasm"] });
      AIR.state = "ready"; onp && onp(1); return sess;
    })().catch(e => { AIR.state = "error"; AIR.err = String(e && e.message || e); loading = null; throw e; });
    return loading;
  };
  AIR.useModelUrl = u => { sess = null; loading = null; AIR._url = u; };
  /* audio: Float32Array, 16 kHz mono, one ayah or phrase (≤ 30 s). riwaya: "hafs" | "warsh" */
  AIR.hear = async function (audio, riwaya) {
    const s = await AIR.load();
    const a = new Float32Array(audio.length + 2 * LEAD); a.set(audio, LEAD);
    const M = logMel(a); let F = Math.min(3000, Math.floor(M.frames / 2) * 2);
    const mel = new Float32Array(80 * F); for (let m = 0; m < 80; m++) mel.set(M.data.subarray(m * M.frames, m * M.frames + F), m * F);
    const res = await s.run({ mel: new ort.Tensor("float32", mel, [1, 80, F]), riwaya: new ort.Tensor("int64", BigInt64Array.from([riwaya === "warsh" ? 1n : 0n]), [1]) });
    const lp = res.logprobs || res[Object.keys(res)[0]]; const [, NF, NC] = lp.dims; const d = lp.data;
    const step = a.length / 16000 / NF; let prev = 0; const out = [], probs = [], times = []; let lastT = -1;
    for (let t = 0; t < NF; t++) {
      let bi = 0, bv = -Infinity; for (let c = 0; c < NC; c++) { const v = d[t * NC + c]; if (v > bv) { bv = v; bi = c; } }
      if (bi !== 0) lastT = t;
      if (bi !== prev && bi !== 0) { out.push(PH[bi - 1]); probs.push(Math.exp(bv)); times.push((t + 0.5) * step - LEAD / 16000); }
      prev = bi;
    }
    times.push(lastT >= 0 ? (lastT + 1) * step - LEAD / 16000 : 0);
    return { heard: out.join(""), probs, times };
  };

  /* ---------- expected script of an ayah ---------- */
  const REF = {};
  async function surahRefs(s, riwaya) {
    const k = riwaya === "warsh" ? "w" : "h";
    if (!REF[k]) REF[k] = fetch(BASE + "ref/" + k + ".json").then(r => { if (!r.ok) throw new Error("ref"); return r.json(); }).catch(e => { REF[k] = null; throw e; });
    return (await REF[k])[s - 1];
  }
  AIR.ref = async function (s, a, riwaya) {
    const L = await surahRefs(s, riwaya); const r = L[a - 1]; if (!r) return null;
    const spans = []; for (let i = 0; i < r.s.length; i += 2) spans.push([r.s[i], r.s[i + 1]]);
    const units = r.u.map(u => { const al = new Set(); for (let b = 0; b < 8; b++) if (u[5] >> b & 1) al.add(b); return { s: u[0], e: u[1], kind: KINDS[u[2]], word: u[3], golden: u[4], allowed: al, rule: u[6] >= 0 ? RULES[u[6]] : "", char: u[7] }; });
    return { phonemes: r.p, spans, units, words: spans.map((_, i) => i), text: r.t || null, riwaya: riwaya === "warsh" ? "warsh" : "hafs", ends: [spans.length - 1] };
  };

  /* ---------- the rule engine (port of imam.listen) ---------- */
  function boundaries(ref, heard) {
    const b = new Array(ref.length + 1).fill(0);
    for (const [, i1, i2, j1, j2] of opcodes(ref, heard)) for (let k = i1; k <= i2; k++) b[k] = j1 + (i2 > i1 ? Math.round((k - i1) * (j2 - j1) / (i2 - i1)) : 0);
    b[ref.length] = heard.length; return b;
  }
  function run(heard, a, b, c) {
    let k = -1; for (let x = a; x < b; x++) if (heard[x] === c) { k = x; break; }
    if (k < 0) return [0, a, a];
    let s = k, e = k; while (s > 0 && heard[s - 1] === c) s--; while (e < heard.length && heard[e] === c) e++;
    return [e - s, s, e];
  }
  function dur(heard, times, s, e) { const a = (s && HARAKAT.has(heard[s - 1])) ? times[s - 1] : times[s]; return Math.max(0, times[Math.min(e, times.length - 1)] - a); }
  function tempoOf(ref, heard, b, times, tempo) {
    if (!times || times.length !== heard.length + 1) return null;
    const ends = new Set(ref.ends || [ref.spans.length - 1]); let nat = [];
    for (const u of ref.units) if (u.kind === "madd" && u.rule === "NormalMaddRule" && !ends.has(u.word)) {
      const [n, s, e] = run(heard, Math.max(0, b[u.s] - 1), Math.min(heard.length, b[u.e] + 1), u.char);
      if (n >= 1 && n <= 3) nat.push(dur(heard, times, s, e));
    }
    nat = nat.filter(d => d > .08 && d < 2);
    if (tempo) { tempo.push(...nat); tempo.splice(0, Math.max(0, tempo.length - 40)); }
    const src = nat.length >= 2 ? nat : (tempo && tempo.length >= 3 ? tempo : []);
    if (!src.length) return null; const srt = [...src].sort((x, y) => x - y); return srt[Math.floor(srt.length / 2)] / 2;
  }
  function stripLen(s) { let o = ""; for (const c of s) { if (o && o[o.length - 1] === c) continue; o += c; } return [...o].filter(c => !LONG[c] && !"ںڇ۾".includes(c)).join(""); }
  const nameL = (r, l) => MADD[r][LI[l]];

  AIR.listen = function (ref, heard, opt) {
    opt = opt || {}; const lang = opt.lang || "ar", probs = opt.probs, times = opt.times, minProb = opt.minProb ?? .3, jaliThr = opt.minProbJali ?? .7;
    heard = heard.replace(/ /g, ""); const P = ref.phonemes, nW = ref.spans.length;
    const b = boundaries(P, heard); const notes = Array.from({ length: nW }, () => []); const covered = new Array(P.length).fill(false);
    let span = [0, 0], pos = null;
    const unsure = (hs, he, thr) => { if (!probs) return false; const seg = probs.slice(Math.max(0, hs - 1), Math.min(probs.length, he + 1)); return seg.length > 0 && Math.min(...seg) < (thr != null ? thr : minProb); };
    const add = (w, rule, sev, exp, got, kind, k) => { if (unsure(span[0], span[1])) return; notes[w].push({ rule, severity: sev, expected: exp, heard: got, pos, msg: msg(kind, lang, k) }); };
    const moreNun = (u, hs, he) => (heard.slice(Math.max(0, hs - 2), he).split("ن").length) > (P.slice(Math.max(0, u.s - 2), u.e).split("ن").length);
    const maddSeen = {}, maddHeard = Array.from({ length: nW }, () => []); const unit = tempoOf(ref, heard, b, times, opt.tempo);
    for (const u of ref.units) {
      for (let x = u.s; x < u.e; x++) covered[x] = true;
      const hs = b[u.s], he = b[u.e]; pos = u.s; span = [hs, he];
      if (u.kind === "madd") {
        let [n, rs, re] = run(heard, Math.max(0, hs - 1), Math.min(heard.length, he + 1), u.char);
        if (u.rule.startsWith("Leen") && n > 0) n += 1;
        const sym = n; let allowed = u.allowed, shown = n ? (n <= 3 ? 2 : n <= 5 ? 4 : 6) : 0;
        if (unit && (n === 4 || n === 5)) {
          const tc = dur(heard, times, rs, re) / unit; n = tc >= TIME_SIX ? 6 : tc >= TIME_FIVE ? 5 : 4; shown = tc >= TIME_SIX ? 6 : 4;
          if (ref.riwaya === "warsh" && WARSH_GOLDEN[u.rule]) { allowed = new Set([6]); shown = tc >= TIME_FIVE ? 6 : 4; }
        }
        const al = [...allowed]; const near = al.length ? al.reduce((p, a) => Math.abs(a - n) < Math.abs(p - n) ? a : p, al[0]) : n;
        (maddSeen[u.rule] = maddSeen[u.rule] || []).push([u.word, sym]);
        if (shown && u.rule !== "NormalMaddRule") maddHeard[u.word].push({ rule: u.rule, heard: shown, name: nameL(u.rule, lang) });
        if (n === 0 && !u.rule.startsWith("Leen")) add(u.word, u.rule, "jali", u.golden, 0, "madd_missing", { name: nameL(u.rule, lang) });
        else if (Math.abs(n - near) > 1 && !unsure(hs, he)) {
          const want = u.allowed.has(u.golden) ? u.golden : near;
          notes[u.word].push({ rule: u.rule, severity: "khafi", expected: al.sort(), heard: n, pos: u.s, msg: msg(n > near ? "madd_long" : "madd_short", lang, { name: nameL(u.rule, lang), heard: counts(n, lang), want: counts(want, lang) }) });
        }
      } else if (u.kind === "qalqalah") {
        if (!heard.slice(Math.max(0, hs - 1), he + 1).includes("ڇ")) add(u.word, "qalqalah", "khafi", "ڇ", "", "qalqalah_missing", { letter: u.s ? P[u.s - 1] : "" });
      } else if (u.kind === "ikhfa") {
        const [n] = run(heard, hs, Math.max(he, hs + 1), "ں");
        if (n === 0 && heard.slice(hs, he + 1).includes("ن")) add(u.word, "ikhfa", "khafi", u.golden, 0, "ikhfa_izhar");
        else if (n && n < u.golden - 1) add(u.word, "ikhfa", "khafi", u.golden, n, "ikhfa_short");
      } else if (u.kind === "iqlab") {
        if (!heard.slice(Math.max(0, hs - 1), he + 1).includes("۾")) add(u.word, "iqlab", "khafi", u.golden, 0, "iqlab_missed");
      } else if (u.kind === "ghunnah" || u.kind === "idgham_ghunnah") {
        const [n] = run(heard, Math.max(0, hs - 1), Math.min(heard.length, he + 1), u.char);
        if (u.kind === "idgham_ghunnah" && u.char !== "ن" && moreNun(u, hs, he)) add(u.word, "idgham", "khafi", u.golden, n, "idgham_missed", { letter: u.char });
        else if (n < u.golden) add(u.word, u.kind, "khafi", u.golden, n, u.kind === "ghunnah" ? "ghunnah_short" : "idgham_ghunnah_short");
      } else if (u.kind === "shadda" || u.kind === "idgham") {
        const [n] = run(heard, Math.max(0, hs - 1), Math.min(heard.length, he + 1), u.char);
        if (u.kind === "idgham" && moreNun(u, hs, he)) add(u.word, "idgham", "khafi", 2, n, "idgham_missed", { letter: u.char });
        else if (n === 1) add(u.word, "shadda", "jali", 2, 1, "shadda_missing", { letter: u.char });
      }
    }
    const wordEnd = new Set(ref.spans.map(s => s[1]));
    for (const [tag, i1, i2, j1, j2] of opcodes(P, heard)) {
      if (tag === "equal") continue;
      const exp = P.slice(i1, i2), got = heard.slice(j1, j2);
      if (i2 > i1 && covered.slice(i1, i2).every(Boolean)) {
        const ok = new Set([...exp, ...Object.keys(LONG), "ڇ", "ں", "۾", "ن", "م"]);
        if (!got || [...got].every(c => ok.has(c))) continue;
      }
      if (tag === "insert" && ref.units.some(u => u.kind === "madd" && u.s <= i1 && i1 <= u.e && [...got].every(c => c === u.char))) continue;
      if (ref.riwaya === "warsh" && (tag === "insert" || tag === "replace")) { const g = stripLen(got); if (got.includes("ء") && [...g].every(c => c === "ء" || HARAKAT.has(c))) {
        if (opt.warshHamza !== false && i1 >= ONSET && !unsure(j1, j2, Math.max(jaliThr, .85))) {
          let w2 = ref.spans.findIndex(([a, z]) => a <= i1 && i1 < z); if (w2 < 0) w2 = nW - 1;
          const T2 = ref.text || [], cur = T2[w2] || "", atStart = ref.spans[w2] && i1 - ref.spans[w2][0] <= 1;
          const kind = atStart && /^[اٱ][\u064E\u064F\u0650]/.test(cur.replace(/[\u06EA\u06EC\u06DF\u06E1]/g, "")) ? "warsh_naql" : /[وي]/.test(P.slice(i1, i2)) || tag === "replace" ? "warsh_ibdal" : "warsh_hamza";
          pos = i1; span = [j1, j2];
          if (!notes[w2].some(n => n.rule === kind)) notes[w2].push({ rule: kind, severity: "khafi", expected: "", heard: got, pos: i1, msg: msg(kind, lang) });
        }
        continue; } }
      let w = ref.spans.findIndex(([a, z]) => a <= i1 && i1 < z); if (w < 0) w = nW - 1;
      pos = i1; span = [j1, j2];
      if (i1 < ONSET) continue;
      const eC = stripLen(exp), gC = stripLen(got);
      if (eC === gC) continue;
      if (unsure(j1, j2, jaliThr)) continue;
      /* a stop (waqf) inside the ayah: the word's last vowel / tanween / ة is dropped or changed: not a mistake */
      if (wordEnd.has(i2) && i2 < P.length && (tag === "delete" || tag === "replace") && [...exp].every(c => HARAKAT.has(c) || c === "ن" || c === "ت") && exp.length <= 3 && (!got || /^[هاَُِ]*$/.test(got))) continue;
      if (tag === "replace" && eC.length === 1 && gC.length === 1 && HARAKAT.has(eC) && HARAKAT.has(gC)) {
        notes[w].push({ rule: "vowel", severity: "jali", expected: exp, heard: got, pos: i1, msg: msg("vowel", lang, { want: VOWEL[eC][LI[lang]], heard: VOWEL[gC][LI[lang]] }) });
      } else if (tag === "replace") add(w, "letter", "jali", exp, got, "letter", { want: exp, heard: got });
      else if (tag === "delete") { if ([...exp].every(c => LONG[c] || HARAKAT.has(c)) && exp.length === 1) continue; add(w, "dropped", "jali", exp, "", "dropped", { want: exp }); }
      else if (tag === "insert") {
        if (i1 === 0 || i1 === P.length) continue;
        if ([...got].every(c => LONG[c])) { if (got.length >= 2) add(w, "madd_added", "khafi", "", got, "madd_added"); continue; }
        if (got.length === 1 && HARAKAT.has(got)) continue;
        add(w, "added", "jali", "", got, "added", { heard: got });
      }
    }
    ref.spans.forEach(([a, z], k) => { if (z > a && b[z] - b[a] <= Math.max(0, Math.floor((z - a) / 4))) notes[k] = [{ rule: "word", severity: "jali", expected: P.slice(a, z), heard: heard.slice(b[a], b[z]), pos: a, msg: msg("word_missing", lang) }]; });
    for (const [rule, seen] of Object.entries(maddSeen)) {
      if (["MonfaselMaddRule", "MottaselMaddRule", "AaredMaddRule", "BadalMadd"].includes(rule) && seen.length >= 2) {
        const lens = seen.map(x => x[1]).filter(Boolean);
        if (lens.length && Math.max(...lens) - Math.min(...lens) >= 2) {
          const avg = Math.round(lens.reduce((x, y) => x + y, 0) / lens.length); const w = seen.reduce((p, x) => Math.abs(x[1] - avg) > Math.abs(p[1] - avg) ? x : p)[0];
          notes[w].push({ rule: rule + ":uneven", severity: "khafi", expected: "same", heard: lens, pos: null, msg: msg("madd_uneven", lang, { name: nameL(rule, lang), lens: lens.join(" / ") }) });
        }
      }
    }
    return ref.spans.map((_, k) => ({ index: k, ok: !notes[k].length, jali: notes[k].some(n => n.severity === "jali"), missing: notes[k].some(n => n.rule === "word"), notes: notes[k], madd: maddHeard[k] }));
  };
  /* several ayahs recited in one breath (linking): one reference made of their references */
  AIR.refRange = async function (s, a1, a2, riwaya) {
    const parts = []; for (let a = a1; a <= a2; a++) { const r = await AIR.ref(s, a, riwaya); if (!r) return null; parts.push(r); }
    if (parts.length === 1) return Object.assign(parts[0], { ayahOf: parts[0].spans.map(() => a1) });
    let ph = "", spans = [], units = [], text = [], ends = [], ayahOf = [];
    parts.forEach((r, k) => { const o = ph.length, w0 = spans.length; ph += r.phonemes; spans = spans.concat(r.spans.map(([x, y]) => [x + o, y + o]));
      units = units.concat(r.units.map(u => Object.assign({}, u, { s: u.s + o, e: u.e + o, word: u.word + w0 }))); text = text.concat(r.text || []);
      ayahOf = ayahOf.concat(r.spans.map(() => a1 + k)); ends.push(spans.length - 1); });
    return { phonemes: ph, spans, units, words: spans.map((_, i) => i), text, riwaya: parts[0].riwaya, ends, ayahOf };
  };
  AIR.checkRange = async function (audio, s, a1, a2, riwaya, lang, tempo) {
    const ref = await AIR.refRange(s, a1, a2, riwaya); if (!ref) return null;
    const max = 16000 * 29; let heard = "", probs = [], times = [];
    for (let o = 0; o < audio.length; o += max) {
      const h = await AIR.hear(audio.subarray(o, Math.min(audio.length, o + max)), riwaya);
      const off = o / 16000; heard += h.heard; probs = probs.concat(h.probs); times = times.slice(0, -1).concat(h.times.map(t => t + off));
    }
    return { words: AIR.listen(ref, heard, { lang, probs, times, tempo }), heard, ref };
  };
  /* one call: audio of surah s, ayah a → per-word results */
  AIR.check = async function (audio, s, a, riwaya, lang, tempo) {
    const ref = await AIR.ref(s, a, riwaya); if (!ref) return null;
    const max = 16000 * 29; let heard = "", probs = [], times = [];
    for (let o = 0; o < audio.length; o += max) {  /* longer than 30 s: heard in parts */
      const h = await AIR.hear(audio.subarray(o, Math.min(audio.length, o + max)), riwaya);
      const off = o / 16000; heard += h.heard; probs = probs.concat(h.probs); times = times.slice(0, -1).concat(h.times.map(t => t + off));
    }
    const words = AIR.listen(ref, heard, { lang, probs, times, tempo });
    return { words, heard, ref };
  };

  /* ---------- microphone: 16 kHz mono, stops by itself after a silence ---------- */
  AIR.rec = function (opt) {
    opt = opt || {}; const st = { chunks: [], len: 0, stopped: false, speech: false, quiet: 0 };
    let ctx, src, node, stream, rate;
    const P = new Promise(async (resolve, reject) => {
      try {
        /* no echo cancellation: on Android it puts the phone in "call" mode and the reciter's sound goes to the earpiece */
        stream = await navigator.mediaDevices.getUserMedia({ audio: { channelCount: 1, echoCancellation: false, noiseSuppression: true, autoGainControl: true } });
        try { ctx = new AudioContext({ sampleRate: 16000 }); } catch (e) { ctx = new AudioContext(); }
        if (ctx.state === "suspended") { try { await ctx.resume(); } catch (e) { } }
        rate = ctx.sampleRate; src = ctx.createMediaStreamSource(stream); node = ctx.createScriptProcessor(4096, 1, 1);
        node.onaudioprocess = e => {
          if (st.stopped) return; const x = e.inputBuffer.getChannelData(0); st.chunks.push(new Float32Array(x)); st.len += x.length;
          let r = 0; for (let i = 0; i < x.length; i++) r += x[i] * x[i]; r = Math.sqrt(r / x.length);
          opt.onLevel && opt.onLevel(Math.min(1, r * 8));
          const sec = x.length / rate;
          if (r > (opt.thr || .02)) { st.speech = true; st.quiet = 0; } else if (st.speech) st.quiet += sec;
          if (st.speech && opt.silence && st.quiet >= opt.silence) finish();
          if (st.len / rate > (opt.maxSec || 120)) finish();
        };
        src.connect(node); node.connect(ctx.destination);
        st.finish = finish; opt.onStart && opt.onStart();
        function finish() {
          if (st.stopped) return; st.stopped = true;
          try { node.disconnect(); src.disconnect(); stream.getTracks().forEach(t => t.stop()); ctx.close(); } catch (e) { }
          const all = new Float32Array(st.len); let o = 0; for (const c of st.chunks) { all.set(c, o); o += c.length; }
          resolve({ audio: rate === 16000 ? all : resample(all, rate), speech: st.speech });
        }
      } catch (e) { reject(e); }
    });
    P.stop = () => st.finish && st.finish();
    return P;
  };
  function resample(x, from) {
    const r = 16000 / from, n = Math.floor(x.length * r), y = new Float32Array(n);
    for (let i = 0; i < n; i++) { const t = i / r, k = Math.floor(t), f = t - k; y[i] = (x[k] || 0) * (1 - f) + (x[k + 1] || 0) * f; }
    return y;
  }
  AIR._logMel = logMel; AIR._opcodes = opcodes;
  window.AIR = AIR;
})();
