(() => {
  let endpoints = [], catalog = [], editing = null, replayTarget = null, replayPending = false;
  const $ = id => document.getElementById(id);
  const notice = (message, error = false) => { const n = $('notice'); n.hidden = false; n.textContent = message; n.className = `notice ${error ? 'error' : ''}`; };
  const label = v => String(v || '').replaceAll('_', ' ').replace(/\b\w/g, c => c.toUpperCase());
  function renderEvents(selected = []) { const box = $('events'); box.replaceChildren(); catalog.forEach(e => { const l = document.createElement('label'), i = document.createElement('input'), t = document.createElement('span'); i.type = 'checkbox'; i.name = 'events'; i.value = e.id; i.checked = selected.includes(e.id); t.textContent = `${e.displayName} — ${e.description}`; l.append(i, t); box.append(l); }); }
  function render() {
    const list = $('list'); list.replaceChildren();
    if (!endpoints.length) { const p = document.createElement('p'); p.className = 'muted'; p.textContent = 'No webhook endpoints configured.'; list.append(p); return; }
    endpoints.forEach(w => {
      const card = document.createElement('article'), h = document.createElement('h2'), status = document.createElement('span'), meta = document.createElement('p'), actions = document.createElement('div');
      card.className = 'card'; h.textContent = w.name; status.className = `status ${w.status.toLowerCase()}`; status.textContent = label(w.status); meta.className = 'meta'; meta.textContent = `${w.url} · ${w.events.map(label).join(', ')} · version ${w.configVersion}`; actions.className = 'actions';
      const history = button('Delivery history', () => showHistory(w)); const recovery = button('Failure recovery', () => showRecovery(w)); actions.append(history, recovery);
      if (w.status === 'ACTIVE') actions.append(button('Disable', () => change(w, 'disable'))); else if (w.status === 'DISABLED') actions.append(button('Activate', () => change(w, 'activate')));
      actions.append(button('Edit', () => open(w)), button('Rotate secret', () => rotateSecret(w)), button('Archive', () => archiveEndpoint(w)));
      card.append(h, status, meta, actions); list.append(card);
    });
  }
  function button(text, fn) { const b = document.createElement('button'); b.type = 'button'; b.textContent = text; b.addEventListener('click', fn); return b; }
  function open(w) { editing = w || null; $('formTitle').textContent = w ? 'Edit endpoint' : 'Create endpoint'; const f = $('endpointForm'); f.reset(); if (w) { f.elements.name.value = w.name; f.elements.description.value = w.description || ''; f.elements.url.value = w.url; f.elements.configVersion.value = w.configVersion; } renderEvents(w?.events || []); $('editor').showModal(); }
  async function change(w, action) { try { await WebhookAPI[action](w.id); notice(`Endpoint ${action}d.`); await load(); } catch (e) { notice(e.message, true); } }
  async function rotateSecret(w) { if (!confirm('Rotate this signing secret? Existing deliveries will no longer verify.')) return; try { const r = await WebhookAPI.rotate(w.id); $('secret').textContent = r.signingSecret; $('secretDialog').showModal(); await load(); } catch (e) { notice(e.message, true); } }
  async function archiveEndpoint(w) { if (!confirm('Archive this endpoint?')) return; try { await WebhookAPI.archive(w.id); notice('Endpoint archived.'); await load(); } catch (e) { notice(e.message, true); } }
  async function showHistory(w) { const box = $('history'); box.replaceChildren(); try { const page = await WebhookAPI.deliveries(w.id); if (!page.content?.length) box.textContent = 'No deliveries recorded yet.'; else page.content.forEach(d => { const row = document.createElement('p'); row.className = 'meta'; row.textContent = `${label(d.eventType)} · ${label(d.status)} · attempt ${d.attemptCount}/${d.maxAttempts}${d.lastHttpStatus ? ` · HTTP ${d.lastHttpStatus}` : ''}${d.failureCode ? ` · ${d.failureCode}` : ''}`; box.append(row); }); $('historyDialog').showModal(); } catch (e) { notice(e.message, true); } }
  async function showRecovery(w) {
    const box = $('recovery'); box.replaceChildren(); const loading = document.createElement('p'); loading.className = 'muted'; loading.textContent = 'Loading recovery records…'; box.append(loading);
    try {
      const [page, audit] = await Promise.all([WebhookAPI.failed(w.id), WebhookAPI.recoveryHistory(w.id)]); box.replaceChildren();
      if (!page.content?.length) { const empty = document.createElement('p'); empty.className = 'muted'; empty.textContent = 'No failed or dead-lettered deliveries.'; box.append(empty); }
      page.content?.forEach(d => {
        const row = document.createElement('article'), summary = document.createElement('p'), why = document.createElement('p'); row.className = 'recovery-row';
        summary.textContent = `${label(d.eventType)} · ${label(d.status)} · ${d.deliveryId}`;
        why.className = 'meta'; why.textContent = `${d.failureCode || 'Delivery failed'}${d.httpStatus ? ` · HTTP ${d.httpStatus}` : ''}${d.failureMessage ? ` · ${d.failureMessage}` : ''} · attempts ${d.attemptCount}/${d.maxAttempts}`; row.append(summary, why);
        if (d.replayEligible) row.append(button('Request replay', () => confirmReplay(w, d)));
        else { const reason = document.createElement('p'); reason.className = 'muted'; reason.textContent = d.replayIneligibilityReason || (d.status === 'FAILED' ? 'Replay is unavailable for this permanent failure.' : 'Replay is unavailable in the current delivery state.'); row.append(reason); }
        box.append(row);
      });
      const histTitle = document.createElement('h3'); histTitle.textContent = 'Recovery history'; box.append(histTitle);
      if (!audit.content?.length) { const empty = document.createElement('p'); empty.className = 'muted'; empty.textContent = 'No recovery actions recorded.'; box.append(empty); }
      audit.content?.forEach(a => { const row = document.createElement('p'); row.className = 'meta'; row.textContent = `${label(a.action)} · ${label(a.outcome)} · ${a.deliveryId} · ${new Date(a.createdAt).toLocaleString()}`; box.append(row); });
      $('recoveryDialog').showModal();
    } catch (e) { box.replaceChildren(); const error = document.createElement('p'); error.setAttribute('role', 'alert'); error.textContent = `Could not load recovery details: ${e.message}`; box.append(error); $('recoveryDialog').showModal(); }
  }
  function confirmReplay(w, d) { replayTarget = { endpoint: w, delivery: d }; $('replayDescription').textContent = `Replay ${d.deliveryId} (${label(d.eventType)})? The same event may cause external side effects again.`; $('replayDialog').showModal(); }
  $('confirmReplay').addEventListener('click', async e => { e.preventDefault(); if (!replayTarget || replayPending) return; replayPending = true; const b = $('confirmReplay'); b.disabled = true; b.textContent = 'Queueing…'; try { await WebhookAPI.replay(replayTarget.endpoint.id, replayTarget.delivery.deliveryId); $('replayDialog').close(); notice('Replay accepted and queued. Delivery is at-least-once.'); await showRecovery(replayTarget.endpoint); await showHistory(replayTarget.endpoint); } catch (err) { notice(err.message || 'Replay was rejected.', true); $('replayDescription').textContent = `Replay failed: ${err.message}. The delivery may no longer be eligible.`; } finally { replayPending = false; b.disabled = false; b.textContent = 'Queue replay'; replayTarget = null; } });
  $('newEndpoint').onclick = () => open();
  $('endpointForm').addEventListener('submit', async e => { e.preventDefault(); const f = e.target, events = [...f.querySelectorAll('input[name=events]:checked')].map(x => x.value), data = {name:f.elements.name.value,description:f.elements.description.value,url:f.elements.url.value,events}; try { const r = editing ? await WebhookAPI.update(editing.id,{...data,configVersion:Number(f.elements.configVersion.value)}) : await WebhookAPI.create(data); $('editor').close(); if (r.signingSecret) { $('secret').textContent = r.signingSecret; $('secretDialog').showModal(); } notice(editing ? 'Endpoint updated.' : 'Endpoint created.'); await load(); } catch (err) { notice(err.message, true); } });
  async function load() { try { catalog = (await WebhookAPI.catalog()).events; endpoints = (await WebhookAPI.list()).content || []; render(); } catch (e) { notice(e.message, true); } }
  load();
})();
