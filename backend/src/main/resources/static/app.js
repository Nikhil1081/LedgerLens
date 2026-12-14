// LedgerLens single-page UI. Plain JS, no build step. Token is kept in memory only.
const state = { token: null, roles: [], user: null };
const $ = (sel) => document.querySelector(sel);

async function api(path, options = {}) {
  const headers = options.headers || {};
  if (state.token) headers.Authorization = `Bearer ${state.token}`;
  if (options.json) {
    headers['Content-Type'] = 'application/json';
    options.body = JSON.stringify(options.json);
  }
  const res = await fetch(path, { ...options, headers });
  if (res.status === 401 && state.token) { logout(); throw new Error('Session expired, sign in again'); }
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  if (!res.ok) throw new Error((data && data.error) || `${res.status} ${res.statusText}`);
  return data;
}

function escapeHtml(s) {
  return String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}
const highlightCitations = (text) => escapeHtml(text).replace(/\[(S\d+(?:\s*,\s*S\d+)*)\]/g, '<span class="cite">[$1]</span>');
const money = (v) => Number(v).toLocaleString(undefined, { maximumFractionDigits: 2 });

// ---- auth ----
$('#login-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const f = new FormData(e.target);
  $('#login-error').textContent = '';
  try {
    const t = await api('/api/auth/login', { method: 'POST', json: { username: f.get('username'), password: f.get('password') } });
    state.token = t.token;
    const me = await api('/api/auth/me');
    state.user = me.username; state.roles = me.roles || [];
    showApp();
  } catch (err) { $('#login-error').textContent = err.message; }
});

function logout() {
  state.token = null;
  $('#tabs').hidden = true; $('#who').textContent = '';
  document.querySelectorAll('.tab').forEach((t) => (t.hidden = true));
  $('#login').hidden = false;
}

function showApp() {
  $('#login').hidden = true; $('#tabs').hidden = false;
  $('#who').innerHTML = `${escapeHtml(state.user)} · ${escapeHtml(state.roles.join(', '))} · <a href="#" id="logout">Sign out</a>`;
  $('#logout').addEventListener('click', (e) => { e.preventDefault(); logout(); });
  document.querySelectorAll('.admin-only').forEach((el) => (el.hidden = !state.roles.includes('ADMIN')));
  switchTab('ask');
}

document.querySelectorAll('#tabs button').forEach((b) => b.addEventListener('click', () => switchTab(b.dataset.tab)));
function switchTab(name) {
  document.querySelectorAll('#tabs button').forEach((b) => b.classList.toggle('active', b.dataset.tab === name));
  document.querySelectorAll('.tab').forEach((t) => (t.hidden = t.id !== name));
  if (name === 'documents') loadDocuments();
  if (name === 'transactions') loadBatches();
}

// ---- answers (chat + explanations share one renderer) ----
function renderAnswer(question, a) {
  const node = $('#answer-tpl').content.firstElementChild.cloneNode(true);
  node.querySelector('.q').textContent = question;
  node.querySelector('.a').innerHTML = highlightCitations(a.answer);
  const badge = node.querySelector('.badge');
  if (!a.found) { badge.textContent = 'Not covered by the uploaded policies'; badge.className = 'badge none'; }
  else if (!a.grounded) { badge.textContent = 'Unverified: the model did not cite a source. Check the excerpts below.'; badge.className = 'badge warn'; }
  else { badge.textContent = `Grounded in ${a.citations.length} source${a.citations.length > 1 ? 's' : ''} · ${a.latencyMs} ms`; badge.className = 'badge ok'; }
  const list = node.querySelector('.sources');
  for (const c of a.citations) {
    const li = document.createElement('li');
    li.innerHTML = `<b>[${escapeHtml(c.label)}] ${escapeHtml(c.filename)}, page ${c.page}</b> (similarity ${c.similarity})<br>${escapeHtml(c.snippet)}`;
    list.appendChild(li);
  }
  return node;
}

$('#ask-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const input = e.target.question; const btn = e.target.querySelector('button');
  const question = input.value.trim(); if (!question) return;
  btn.disabled = true; btn.textContent = 'Thinking…';
  try {
    const a = await api('/api/chat', { method: 'POST', json: { question } });
    $('#answers').prepend(renderAnswer(question, a));
    input.value = '';
  } catch (err) { alert(err.message); }
  finally { btn.disabled = false; btn.textContent = 'Ask'; }
});

// ---- documents ----
async function loadDocuments() {
  const docs = await api('/api/documents');
  $('#doc-table tbody').innerHTML = docs.map((d) => `<tr>
      <td>${escapeHtml(d.filename)}</td>
      <td class="status-${d.status}" title="${escapeHtml(d.error || '')}">${d.status}</td>
      <td>${d.pageCount ?? ''}</td><td>${d.chunkCount ?? ''}</td>
      <td>${new Date(d.createdAt).toLocaleString()}</td></tr>`).join('') || '<tr><td colspan="5" class="muted">No documents yet.</td></tr>';
}
$('#doc-refresh').addEventListener('click', loadDocuments);
$('#doc-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const body = new FormData(e.target);
  $('#doc-msg').textContent = 'Uploading…';
  try {
    const r = await api('/api/documents', { method: 'POST', body });
    $('#doc-msg').textContent = r.message; e.target.reset(); loadDocuments();
  } catch (err) { $('#doc-msg').textContent = err.message; }
});

// ---- transactions ----
async function loadBatches(selectId) {
  const batches = await api('/api/transactions/batches');
  const sel = $('#batch-select');
  sel.innerHTML = batches.map((b) => `<option value="${b.id}">${escapeHtml(b.filename)} · ${b.flaggedCount}/${b.rowCount} flagged · ${escapeHtml(b.scorer)}</option>`).join('');
  if (selectId) sel.value = selectId;
  if (sel.value) loadFlagged(sel.value); else $('#txn-table tbody').innerHTML = '<tr><td colspan="7" class="muted">Upload a CSV to start.</td></tr>';
}
$('#batch-select').addEventListener('change', (e) => loadFlagged(e.target.value));

async function loadFlagged(batchId) {
  const rows = await api(`/api/transactions/batches/${batchId}?flaggedOnly=true&limit=100`);
  $('#txn-table tbody').innerHTML = rows.map((t) => `<tr data-id="${t.id}">
      <td class="score">${t.anomalyScore.toFixed(2)}</td><td>${t.type}</td><td>${money(t.amount)}</td>
      <td>${escapeHtml(t.nameOrig)}<br><span class="muted">${money(t.oldBalanceOrig)} → ${money(t.newBalanceOrig)}</span></td>
      <td>${escapeHtml(t.nameDest)}<br><span class="muted">${money(t.oldBalanceDest)} → ${money(t.newBalanceDest)}</span></td>
      <td class="muted">${t.reasons.map(escapeHtml).join('<br>')}</td>
      <td><button class="ghost explain">Explain</button></td></tr>`).join('') || '<tr><td colspan="7" class="muted">Nothing flagged in this batch.</td></tr>';
}

$('#txn-table').addEventListener('click', async (e) => {
  if (!e.target.classList.contains('explain')) return;
  const tr = e.target.closest('tr'); const id = tr.dataset.id;
  const next = tr.nextElementSibling;
  if (next && next.classList.contains('explain-row')) { next.remove(); return; }
  e.target.disabled = true; e.target.textContent = '…';
  try {
    const a = await api(`/api/transactions/${id}/explain`, { method: 'POST' });
    const row = document.createElement('tr'); row.className = 'explain-row';
    const td = document.createElement('td'); td.colSpan = 7;
    td.appendChild(renderAnswer(`Why was transaction #${id} flagged?`, a));
    row.appendChild(td); tr.after(row);
  } catch (err) { alert(err.message); }
  finally { e.target.disabled = false; e.target.textContent = 'Explain'; }
});

$('#txn-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const body = new FormData(e.target);
  $('#txn-msg').textContent = 'Scoring…';
  try {
    const b = await api('/api/transactions', { method: 'POST', body });
    $('#txn-msg').textContent = `Scored ${b.rowCount} rows with ${b.scorer}; ${b.flaggedCount} flagged.`;
    e.target.reset(); loadBatches(b.id);
  } catch (err) { $('#txn-msg').textContent = err.message; }
});
