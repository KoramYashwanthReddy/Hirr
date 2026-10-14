(() => {
    let catalog, workflows = [], editingId = null;
    const $ = id => document.getElementById(id);

    const notice = (message, error = false) => {
        const n = $('notice');
        n.hidden = false;
        n.textContent = message;
        n.className = `notice ${error ? 'error' : 'success'}`;
        setTimeout(() => { n.hidden = true; }, 5000);
    };

    const label = value => String(value || '').replaceAll('_', ' ');

    function option(select, value, text) {
        const o = document.createElement('option');
        o.value = value;
        o.textContent = text;
        select.append(o);
    }

    function renderWorkflows() {
        const list = $('list');
        list.replaceChildren();
        if (!workflows.length) {
            const p = document.createElement('p');
            p.className = 'muted';
            p.textContent = 'No workflows yet. Create a draft to get started.';
            list.append(p);
            return;
        }

        workflows.forEach(w => {
            const card = document.createElement('article');
            card.className = 'card';
            const h = document.createElement('h2');
            h.textContent = w.name;
            const meta = document.createElement('p');
            meta.className = 'muted';
            meta.textContent = `When ${label(w.eventType)} → ${label(w.actionType)} · v${w.version}`;
            const status = document.createElement('span');
            status.className = `status ${String(w.status).toLowerCase()}`;
            status.textContent = w.status;

            const actions = document.createElement('div');
            actions.className = 'actions';

            if (w.status === 'DRAFT' || w.status === 'PAUSED') {
                const edit = document.createElement('button');
                edit.textContent = 'Edit';
                edit.onclick = () => openEditor(w);
                actions.append(edit);
            }
            if (w.status === 'DRAFT' || w.status === 'PAUSED') {
                const activate = document.createElement('button');
                activate.className = 'primary';
                activate.textContent = 'Activate';
                activate.onclick = () => change(w, 'activate');
                actions.append(activate);
            }
            if (w.status === 'ACTIVE') {
                const pause = document.createElement('button');
                pause.textContent = 'Pause';
                pause.onclick = () => change(w, 'pause');
                actions.append(pause);
            }
            if (w.status !== 'ARCHIVED') {
                const archive = document.createElement('button');
                archive.textContent = 'Archive';
                archive.onclick = () => change(w, 'archive');
                actions.append(archive);
            }

            card.append(h, meta, status, actions);
            list.append(card);
        });
    }

    function openEditor(w) {
        editingId = w?.id || null;
        $('formTitle').textContent = editingId ? 'Edit Workflow' : 'Create Workflow';
        const form = $('workflowForm');
        form.reset();
        if (w) {
            Object.entries(w).forEach(([key, value]) => {
                if (form.elements[key]) form.elements[key].value = value || '';
            });
        }
        $('editor').showModal();
    }

    $('cancelEditor')?.addEventListener('click', () => $('editor').close());

    async function change(w, state) {
        if (state === 'archive' && !confirm('Archive this workflow?')) return;
        try {
            await WorkflowAPI.transition(w.id, state);
            notice(`Workflow ${state}d.`);
            await load();
        } catch (e) {
            notice(e.message, true);
        }
    }

    $('newWorkflow').onclick = () => openEditor();

    $('workflowForm').addEventListener('submit', async e => {
        e.preventDefault();
        const data = Object.fromEntries(new FormData(e.target));
        data.priority = 10;
        if (!data.conditions) data.conditions = null;
        try {
            if (editingId) await WorkflowAPI.update(editingId, data);
            else await WorkflowAPI.create(data);
            $('editor').close();
            notice(editingId ? 'Workflow updated.' : 'Workflow created.');
            await load();
        } catch (err) {
            notice(err.message, true);
        }
    });

    async function loadSummary() {
        try {
            const summary = await EventBusAPI.summary();
            $('activeCount').textContent = summary.activeWorkflows;
            $('totalCount').textContent = summary.totalWorkflows;
            const tagContainer = $('triggerTags');
            tagContainer.replaceChildren();
            if (summary.subscribedTriggerTypes && summary.subscribedTriggerTypes.length) {
                summary.subscribedTriggerTypes.forEach(t => {
                    const tag = document.createElement('span');
                    tag.className = 'tag';
                    tag.textContent = label(t);
                    tagContainer.append(tag);
                });
            } else {
                const empty = document.createElement('span');
                empty.className = 'muted';
                empty.style.fontSize = '12px';
                empty.textContent = 'None currently active';
                tagContainer.append(empty);
            }
        } catch (err) {
            console.warn('Failed loading EventBus summary', err);
        }
    }

    async function loadEventBusActivity() {
        const container = $('eventBusContent');
        container.innerHTML = '<p class="muted">Loading recent domain events...</p>';
        try {
            const res = await EventBusAPI.history({ page: 0, size: 10 });
            const events = res?.content || [];
            if (!events.length) {
                container.innerHTML = '<p class="muted">No recent domain events recorded for your account.</p>';
                return;
            }

            const table = document.createElement('table');
            table.className = 'event-table';
            table.innerHTML = `
                <thead>
                    <tr>
                        <th>Event ID</th>
                        <th>Type</th>
                        <th>Status</th>
                        <th>Occurred</th>
                        <th>Triggers</th>
                    </tr>
                </thead>
                <tbody></tbody>
            `;
            const tbody = table.querySelector('tbody');

            events.forEach(evt => {
                const tr = document.createElement('tr');
                const statusCls = String(evt.status || '').toLowerCase();
                const shortId = evt.eventId ? evt.eventId.substring(0, 8) + '...' : '-';
                const timeStr = evt.occurredAt ? new Date(evt.occurredAt).toLocaleTimeString() : '-';

                tr.innerHTML = `
                    <td class="mono" title="${evt.eventId}">${shortId}</td>
                    <td><strong>${label(evt.eventType)}</strong></td>
                    <td><span class="status ${statusCls}">${evt.status}</span></td>
                    <td class="muted">${timeStr}</td>
                    <td><button class="secondary check-triggers" style="padding:4px 8px; font-size:12px;">Inspect</button></td>
                `;

                const btn = tr.querySelector('.check-triggers');
                btn.onclick = async () => {
                    btn.disabled = true;
                    btn.textContent = 'Loading...';
                    try {
                        const triggers = await EventBusAPI.triggerResults(evt.eventId);
                        let detailTr = tr.nextElementSibling;
                        if (detailTr && detailTr.classList.contains('trigger-detail-row')) {
                            detailTr.remove();
                            btn.textContent = 'Inspect';
                            btn.disabled = false;
                            return;
                        }
                        detailTr = document.createElement('tr');
                        detailTr.className = 'trigger-detail-row';
                        const td = document.createElement('td');
                        td.colSpan = 5;

                        if (!triggers.length) {
                            td.innerHTML = `<div class="detail-box muted">No matching user workflows were executed for this event.</div>`;
                        } else {
                            td.innerHTML = `<div class="detail-box">
                                <strong>Integration Trigger Executions (${triggers.length}):</strong>
                                <ul style="margin:6px 0 0; padding-left:20px;">
                                    ${triggers.map(t => `<li>Rule #${t.ruleId} (${label(t.actionType)}) &rarr; <strong>${t.status}</strong> (attempts: ${t.attemptCount}) ${t.failureReason ? `<span style="color:#dc2626;">- ${t.failureReason}</span>` : ''}</li>`).join('')}
                                </ul>
                            </div>`;
                        }
                        detailTr.append(td);
                        tr.after(detailTr);
                        btn.textContent = 'Hide';
                        btn.disabled = false;
                    } catch (e) {
                        btn.textContent = 'Inspect';
                        btn.disabled = false;
                        alert('Failed to load triggers: ' + e.message);
                    }
                };

                tbody.append(tr);
            });

            container.replaceChildren(table);
        } catch (err) {
            container.innerHTML = `<p class="notice error">Failed to load events: ${err.message}</p>`;
        }
    }

    $('viewEventBus')?.addEventListener('click', () => {
        $('eventBusDialog').showModal();
        loadEventBusActivity();
    });
    $('closeEventBusDialog')?.addEventListener('click', () => $('eventBusDialog').close());
    $('doneEvents')?.addEventListener('click', () => $('eventBusDialog').close());
    $('refreshEvents')?.addEventListener('click', () => loadEventBusActivity());

    async function load() {
        try {
            catalog = await WorkflowAPI.catalog();
            const trigger = $('trigger'), action = $('action');
            trigger.replaceChildren();
            action.replaceChildren();
            catalog.triggers.forEach(v => option(trigger, v, label(v)));
            catalog.actions.forEach(v => option(action, v, label(v)));
            workflows = await WorkflowAPI.list();
            renderWorkflows();
            await loadSummary();
        } catch (e) {
            notice(e.message, true);
            $('list').replaceChildren();
        }
    }

    load();
})();
