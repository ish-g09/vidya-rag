'use strict';

const $ = (sel) => document.querySelector(sel);
const state = { status: null, lastSources: [], busy: false, runs: [] };

// ---------- helpers ----------
function esc(s) {
  return String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}
async function api(path, opts = {}) {
  const res = await fetch(path, opts);
  let body = null;
  try { body = await res.json(); } catch (_) { /* empty body */ }
  if (!res.ok) throw new Error((body && body.error) || `Request failed (${res.status})`);
  return body;
}
function fmtMs(ms) { return ms >= 1000 ? (ms / 1000).toFixed(1) + ' s' : ms + ' ms'; }
function pct(x) { return (x * 100).toFixed(0) + '%'; }

// ---------- tabs ----------
document.querySelectorAll('.tab').forEach((btn) => btn.addEventListener('click', () => {
  document.querySelectorAll('.tab').forEach((b) => b.classList.toggle('active', b === btn));
  document.querySelectorAll('.tab-panel').forEach((p) => p.classList.toggle('active', p.id === 'tab-' + btn.dataset.tab));
  if (btn.dataset.tab === 'eval') loadRuns();
}));

// ---------- status polling ----------
async function refreshStatus() {
  try {
    const s = await api('/api/status');
    state.status = s;
    const banner = $('#banner');
    if (!s.ollamaReachable) {
      banner.className = 'banner error';
      banner.textContent = 'Ollama is not running. Start it with "ollama serve" (or open the Ollama app), then refresh.';
    } else if (!s.defaultModelInstalled) {
      banner.className = 'banner error';
      banner.textContent = `Model ${s.defaultModel} is not installed. Run: ollama pull ${s.defaultModel}`;
    } else if (!s.ready) {
      banner.className = 'banner';
      const prog = s.progressTotal ? ` (${s.progressDone}/${s.progressTotal})` : '';
      banner.textContent = `Preparing the document: ${s.state}${prog}…`;
    } else {
      banner.className = 'banner hidden';
    }
    if (s.ready) $('#docinfo').textContent = `${s.document} · ${s.pages} pages · ${s.chunks} passages`;
    fillModels(s);
    $('#mic').disabled = !s.voiceAvailable;
    if (!s.voiceAvailable) $('#mic').title = 'Speech model not installed (run ./setup.sh)';
    return s;
  } catch (e) {
    $('#banner').className = 'banner error';
    $('#banner').textContent = 'Cannot reach the Vidya server. Is it running?';
    return null;
  }
}

let modelsFilled = false;
function fillModels(s) {
  if (modelsFilled || !s.installedModels) return;
  const chatModels = s.installedModels.filter((m) => !/embed/i.test(m));
  if (!chatModels.length) return;
  for (const sel of [$('#model'), $('#eval-model')]) {
    sel.innerHTML = chatModels.map((m) => `<option value="${esc(m)}">${esc(m)}</option>`).join('');
    const def = chatModels.find((m) => m === s.defaultModel || m === s.defaultModel + ':latest');
    if (def) sel.value = def;
  }
  $('#mode').value = s.defaultMode || 'HYBRID';
  $('#eval-mode').value = s.defaultMode || 'HYBRID';
  modelsFilled = true;
}

async function pollUntilReady() {
  const s = await refreshStatus();
  if (!s || !s.ready || !s.ollamaReachable) setTimeout(pollUntilReady, 1500);
}

// ---------- chat ----------
function addMsg(cls, html) {
  const chat = $('#chat');
  const w = chat.querySelector('.welcome');
  if (w) w.remove();
  const div = document.createElement('div');
  div.className = 'msg ' + cls;
  div.innerHTML = html;
  chat.appendChild(div);
  chat.scrollTop = chat.scrollHeight;
  return div;
}

function renderAnswer(r) {
  let html = esc(r.answer).replace(/\[P(\d+)\]/g, (m, n) => {
    const src = r.sources[Number(n) - 1];
    return src ? `<span class="cite" data-p="${n}" title="Page ${src.page}">p.${src.page}</span>` : '';
  });
  const usedPages = [...new Set(r.sources.filter((s) => s.cited).map((s) => s.page))];
  if (!r.refused && usedPages.length) {
    html += `<div class="pages-used">${usedPages.map((p) => `<button class="page-btn" data-page="${p}">Open page ${p}</button>`).join('')}</div>`;
  } else if (!r.refused) {
    html += `<div class="pages-used"><span class="muted small">The model did not cite a passage; see the retrieved pages on the right.</span></div>`;
  }
  html += `<div class="meta"><span>${esc(r.model)}</span><span>${esc(r.retrievalMode.toLowerCase())} retrieval</span>
           <span>search ${fmtMs(r.retrievalMs)}</span><span>answer ${fmtMs(r.generationMs)}</span></div>`;
  return html;
}

function highlight(text, question) {
  const words = [...new Set(question.toLowerCase().match(/[a-z0-9.]{3,}/g) || [])]
    .filter((w) => !['what', 'which', 'when', 'how', 'many', 'much', 'does', 'the', 'and', 'for', 'this', 'are', 'with', 'from', 'that', 'there', 'under'].includes(w))
    .map((w) => w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'));
  let out = esc(text);
  if (!words.length) return out;
  const re = new RegExp(`\\b(${words.join('|')})`, 'gi');
  return out.replace(re, '<mark>$1</mark>');
}

function renderSources(r) {
  state.lastSources = r.sources;
  const box = $('#sources');
  if (!r.sources.length) { box.innerHTML = '<p class="muted">No passages retrieved.</p>'; return; }
  box.innerHTML = r.sources.map((s) => {
    const why = [s.vectorRank ? `meaning #${s.vectorRank}` : null, s.bm25Rank ? `keyword #${s.bm25Rank}` : null].filter(Boolean).join(' · ');
    return `<div class="source ${s.cited ? 'cited' : ''}" id="src-${s.passage}">
      <div class="source-head">
        <strong>Page ${s.page}</strong>
        ${s.cited ? '<span class="pill used">used in answer</span>' : '<span class="pill">retrieved</span>'}
        <span class="pill" title="Why this passage was retrieved">${esc(why)}</span>
      </div>
      ${s.section ? `<div class="source-section">${esc(s.section)}</div>` : ''}
      <div class="source-text">${highlight(s.text, r.question)}</div>
      <div class="source-actions">
        <button class="linkish expand">Show more</button>
        <button class="linkish open-page" data-page="${s.page}">Open page ${s.page} in PDF</button>
      </div>
    </div>`;
  }).join('');
}

async function ask(question) {
  question = question.trim();
  if (!question || state.busy) return;
  if (state.status && !state.status.ready) {
    addMsg('error', 'The document is still being prepared. Please wait a few seconds.');
    return;
  }
  state.busy = true;
  $('#send').disabled = true;
  addMsg('user', esc(question));
  const pending = addMsg('bot', '<span class="typing"><span></span><span></span><span></span></span>');
  try {
    const r = await api('/api/ask', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ question, model: $('#model').value, mode: $('#mode').value }),
    });
    pending.innerHTML = renderAnswer(r);
    if (r.refused) pending.classList.add('refused');
    renderSources(r);
  } catch (e) {
    pending.className = 'msg error';
    pending.textContent = e.message;
  } finally {
    state.busy = false;
    $('#send').disabled = false;
    $('#chat').scrollTop = $('#chat').scrollHeight;
  }
}

$('#ask-form').addEventListener('submit', (e) => {
  e.preventDefault();
  const q = $('#question').value;
  $('#question').value = '';
  ask(q);
});
$('#chat').addEventListener('click', (e) => {
  const chip = e.target.closest('.chip');
  if (chip) return ask(chip.textContent);
  const cite = e.target.closest('.cite');
  if (cite) {
    const el = document.getElementById('src-' + cite.dataset.p);
    if (el) { el.scrollIntoView({ behavior: 'smooth', block: 'center' }); el.classList.remove('flash'); void el.offsetWidth; el.classList.add('flash'); }
  }
  const pb = e.target.closest('.page-btn');
  if (pb) openPdf(pb.dataset.page);
});
$('#sources').addEventListener('click', (e) => {
  if (e.target.classList.contains('expand')) {
    const t = e.target.closest('.source').querySelector('.source-text');
    t.classList.toggle('open');
    e.target.textContent = t.classList.contains('open') ? 'Show less' : 'Show more';
  }
  if (e.target.classList.contains('open-page')) openPdf(e.target.dataset.page);
});

// ---------- PDF viewer ----------
function openPdf(page) {
  $('#pdf-title').textContent = `Source document · page ${page}`;
  $('#pdf-frame').src = `/document.pdf#page=${encodeURIComponent(page)}`;
  $('#pdf-dialog').showModal();
}
$('#pdf-close').addEventListener('click', () => { $('#pdf-dialog').close(); $('#pdf-frame').src = 'about:blank'; });

// ---------- offline voice input ----------
const rec = { ctx: null, stream: null, node: null, source: null, chunks: [], rate: 48000, active: false, startedAt: 0 };

async function startRecording() {
  try {
    rec.stream = await navigator.mediaDevices.getUserMedia({ audio: { channelCount: 1, echoCancellation: true, noiseSuppression: true } });
  } catch (e) {
    $('#mic-status').textContent = 'Microphone permission denied.';
    return;
  }
  rec.ctx = new (window.AudioContext || window.webkitAudioContext)();
  rec.rate = rec.ctx.sampleRate;
  rec.source = rec.ctx.createMediaStreamSource(rec.stream);
  rec.node = rec.ctx.createScriptProcessor(4096, 1, 1);
  rec.chunks = [];
  rec.node.onaudioprocess = (ev) => rec.chunks.push(new Float32Array(ev.inputBuffer.getChannelData(0)));
  rec.source.connect(rec.node);
  rec.node.connect(rec.ctx.destination);
  rec.active = true;
  rec.startedAt = Date.now();
  $('#mic').classList.add('recording');
  $('#mic-status').textContent = 'Listening… click the mic again to stop.';
}

async function stopRecording() {
  rec.active = false;
  $('#mic').classList.remove('recording');
  try { rec.source.disconnect(); rec.node.disconnect(); } catch (_) { /* already disconnected */ }
  rec.stream.getTracks().forEach((t) => t.stop());
  await rec.ctx.close();
  if (Date.now() - rec.startedAt < 600) { $('#mic-status').textContent = 'Too short, try again.'; return; }

  $('#mic-status').textContent = 'Transcribing on this laptop…';
  const length = rec.chunks.reduce((n, c) => n + c.length, 0);
  const merged = new Float32Array(length);
  let off = 0;
  for (const c of rec.chunks) { merged.set(c, off); off += c.length; }
  const pcm16k = await resample(merged, rec.rate, 16000);
  const wav = encodeWav(pcm16k, 16000);
  try {
    const r = await api('/api/voice', { method: 'POST', headers: { 'Content-Type': 'audio/wav' }, body: wav });
    if (!r.text) { $('#mic-status').textContent = 'Did not catch that. Please try again.'; return; }
    $('#mic-status').textContent = `Heard: “${r.text}” (transcribed offline in ${fmtMs(r.ms)})`;
    $('#question').value = r.text;
    ask(r.text);
    $('#question').value = '';
  } catch (e) {
    $('#mic-status').textContent = e.message;
  }
}

async function resample(data, fromRate, toRate) {
  if (fromRate === toRate) return data;
  const frames = Math.ceil(data.length * toRate / fromRate);
  const off = new OfflineAudioContext(1, frames, toRate);
  const buf = off.createBuffer(1, data.length, fromRate);
  buf.copyToChannel(data, 0);
  const src = off.createBufferSource();
  src.buffer = buf;
  src.connect(off.destination);
  src.start();
  const rendered = await off.startRendering();
  return rendered.getChannelData(0);
}

function encodeWav(samples, rate) {
  const buffer = new ArrayBuffer(44 + samples.length * 2);
  const v = new DataView(buffer);
  const str = (o, s) => { for (let i = 0; i < s.length; i++) v.setUint8(o + i, s.charCodeAt(i)); };
  str(0, 'RIFF'); v.setUint32(4, 36 + samples.length * 2, true); str(8, 'WAVE');
  str(12, 'fmt '); v.setUint32(16, 16, true); v.setUint16(20, 1, true); v.setUint16(22, 1, true);
  v.setUint32(24, rate, true); v.setUint32(28, rate * 2, true); v.setUint16(32, 2, true); v.setUint16(34, 16, true);
  str(36, 'data'); v.setUint32(40, samples.length * 2, true);
  for (let i = 0; i < samples.length; i++) {
    const s = Math.max(-1, Math.min(1, samples[i]));
    v.setInt16(44 + i * 2, s < 0 ? s * 0x8000 : s * 0x7fff, true);
  }
  return new Blob([buffer], { type: 'audio/wav' });
}

$('#mic').addEventListener('click', () => (rec.active ? stopRecording() : startRecording()));

// ---------- evaluation ----------
let evalTimer = null;
$('#eval-run').addEventListener('click', async () => {
  try {
    await api('/api/eval/run', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ label: $('#eval-label').value, model: $('#eval-model').value, mode: $('#eval-mode').value }),
    });
    $('#eval-run').disabled = true;
    pollEval();
  } catch (e) { alert(e.message); }
});

async function pollEval() {
  clearTimeout(evalTimer);
  try {
    const s = await api('/api/eval/status');
    const box = $('#eval-progress');
    if (s.running) {
      box.classList.remove('hidden');
      $('#eval-bar').style.width = (s.total ? (100 * s.done / s.total) : 0) + '%';
      $('#eval-text').textContent = `${s.done}/${s.total} · ${s.current || 'warming up model…'}`;
      $('#eval-run').disabled = true;
      evalTimer = setTimeout(pollEval, 1500);
    } else {
      $('#eval-run').disabled = false;
      if (s.error) { box.classList.remove('hidden'); $('#eval-text').textContent = 'Failed: ' + s.error; }
      else if (s.runId) { box.classList.add('hidden'); }
      loadRuns();
    }
  } catch (_) { evalTimer = setTimeout(pollEval, 3000); }
}

async function loadRuns() {
  try { state.runs = await api('/api/eval/runs'); } catch (_) { return; }
  const runs = state.runs;
  if (!runs.length) { $('#runs-table').innerHTML = '<p class="muted">No runs yet.</p>'; return; }
  $('#runs-table').innerHTML = `<table><thead><tr>
      <th>Label</th><th>Model</th><th>Retrieval</th><th>Accuracy</th><th>Easy</th><th>Hard</th><th>Not-in-doc</th>
      <th>Hallucination</th><th>Retrieval hit</th><th>Avg time</th><th>p95</th><th>Model RAM</th><th>App RAM</th></tr></thead><tbody>
    ${runs.map((r) => { const s = r.summary; const c = s.accuracyByCategory; return `<tr>
      <td>${esc(r.label)}<div class="muted small">${esc(r.id)}</div></td><td>${esc(r.model)}</td><td>${esc(r.retrievalMode)}</td>
      <td class="num"><strong>${pct(s.accuracy)}</strong></td><td class="num">${pct(c.easy ?? 0)}</td><td class="num">${pct(c.hard ?? 0)}</td>
      <td class="num">${pct(c.unanswerable ?? 0)}</td><td class="num">${pct(s.hallucinationRate)} (${s.hallucinations})</td>
      <td class="num">${pct(s.retrievalHitRate)}</td><td class="num">${fmtMs(s.avgLatencyMs)}</td><td class="num">${fmtMs(s.p95LatencyMs)}</td>
      <td class="num">${s.peakModelMemoryMb} MB</td><td class="num">${s.peakJvmRssMb} MB</td></tr>`; }).join('')}
    </tbody></table>`;
  const opts = runs.map((r) => `<option value="${esc(r.id)}">${esc(r.label)} (${esc(r.id.slice(0, 15))})</option>`).join('');
  const a = $('#cmp-a'), b = $('#cmp-b');
  const prevA = a.value, prevB = b.value;
  a.innerHTML = opts; b.innerHTML = opts;
  a.value = prevA && runs.some((r) => r.id === prevA) ? prevA : runs[Math.max(0, runs.length - 2)].id;
  b.value = prevB && runs.some((r) => r.id === prevB) ? prevB : runs[runs.length - 1].id;
  renderCompare();
}

function renderCompare() {
  const A = state.runs.find((r) => r.id === $('#cmp-a').value);
  const B = state.runs.find((r) => r.id === $('#cmp-b').value);
  if (!A || !B) { $('#compare').innerHTML = ''; return; }
  const row = (name, a, b, fmt, higherIsBetter) => {
    const d = b - a;
    const cls = d === 0 ? '' : ((d > 0) === higherIsBetter ? 'delta-up' : 'delta-down');
    return `<tr><td>${name}</td><td class="num">${fmt(a)}</td><td class="num">${fmt(b)}</td><td class="num ${cls}">${d === 0 ? '—' : (d > 0 ? '+' : '') + fmt(d)}</td></tr>`;
  };
  const sa = A.summary, sb = B.summary;
  const pctf = (x) => (x * 100).toFixed(0) + '%';
  let html = `<table><thead><tr><th>Metric</th><th>Before: ${esc(A.label)}</th><th>After: ${esc(B.label)}</th><th>Change</th></tr></thead><tbody>
    ${row('Accuracy', sa.accuracy, sb.accuracy, pctf, true)}
    ${row('Easy', sa.accuracyByCategory.easy ?? 0, sb.accuracyByCategory.easy ?? 0, pctf, true)}
    ${row('Hard', sa.accuracyByCategory.hard ?? 0, sb.accuracyByCategory.hard ?? 0, pctf, true)}
    ${row('Not in document (correct refusals)', sa.accuracyByCategory.unanswerable ?? 0, sb.accuracyByCategory.unanswerable ?? 0, pctf, true)}
    ${row('Hallucination rate', sa.hallucinationRate, sb.hallucinationRate, pctf, false)}
    ${row('Retrieval hit rate', sa.retrievalHitRate, sb.retrievalHitRate, pctf, true)}
    ${row('Average response time', sa.avgLatencyMs, sb.avgLatencyMs, (x) => fmtMs(Math.round(x)), false)}
    ${row('Model memory (MB)', sa.peakModelMemoryMb, sb.peakModelMemoryMb, (x) => String(x), false)}
    </tbody></table>
    <h4>Per question</h4>
    <table><thead><tr><th>ID</th><th>Question</th><th>Before</th><th>After</th></tr></thead><tbody>`;
  for (const ia of A.items) {
    const ib = B.items.find((x) => x.id === ia.id);
    if (!ib) continue;
    html += `<tr><td>${esc(ia.id)}</td><td>${esc(ia.question)}<div class="muted small">Expected: ${esc(ia.expected)}</div></td>
      <td><span class="v-${esc(ia.verdict)}">${esc(ia.verdict)}</span><div class="muted small">${esc(String(ia.answer).slice(0, 220))}</div></td>
      <td><span class="v-${esc(ib.verdict)}">${esc(ib.verdict)}</span><div class="muted small">${esc(String(ib.answer).slice(0, 220))}</div></td></tr>`;
  }
  html += '</tbody></table>';
  $('#compare').innerHTML = html;
}
$('#cmp-a').addEventListener('change', renderCompare);
$('#cmp-b').addEventListener('change', renderCompare);

// ---------- boot ----------
pollUntilReady();
pollEval();
