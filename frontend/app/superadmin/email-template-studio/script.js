/**
 * Module 19: Super Admin Email Template Studio Controller Script
 * Location: /app/superadmin/email-template-studio/script.js
 *
 * Enforces strict DOM XSS safety:
 * - Never injects untrusted template or comparison strings via innerHTML.
 * - Uses an isolated <iframe sandbox=""> with srcdoc for HTML email rendering.
 * - Requires backend confirmation before reporting draft save, publication, rollback, or test send.
 */
(function () {
    'use strict';

    const state = {
        templates: [],
        selectedTemplateKey: null,
        selectedLocale: 'en',
        currentTemplate: null,
        versions: [],
        testSendPosture: null,
        pendingModalAction: null,
        isSubmitting: false
    };

    document.addEventListener('DOMContentLoaded', () => {
        if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.render === 'function') {
            window.SuperAdminSidebar.render();
        }
        bindUiEvents();
        loadStudioInitialData();
    });

    function bindUiEvents() {
        const searchInput = document.getElementById('ets-search-input');
        const familySelect = document.getElementById('ets-filter-family');
        const localeSelect = document.getElementById('ets-filter-locale');

        if (searchInput) searchInput.addEventListener('input', () => loadTemplateCatalog());
        if (familySelect) familySelect.addEventListener('change', () => loadTemplateCatalog());
        if (localeSelect) localeSelect.addEventListener('change', () => loadTemplateCatalog());

        const refreshBtn = document.getElementById('btn-ets-refresh');
        if (refreshBtn) refreshBtn.addEventListener('click', () => loadStudioInitialData());

        const dismissAlertBtn = document.getElementById('btn-ets-dismiss-alert');
        if (dismissAlertBtn) {
            dismissAlertBtn.addEventListener('click', () => {
                document.getElementById('ets-alert-banner').hidden = true;
            });
        }

        const editorLocale = document.getElementById('ets-field-locale');
        if (editorLocale) {
            editorLocale.addEventListener('change', (e) => {
                if (state.selectedTemplateKey) {
                    selectTemplate(state.selectedTemplateKey, e.target.value);
                }
            });
        }

        document.getElementById('btn-ets-validate').addEventListener('click', () => handleValidateAndPreview());
        document.getElementById('btn-ets-save-draft').addEventListener('click', () => handleSaveDraft());
        document.getElementById('btn-ets-open-publish').addEventListener('click', () => openPublishModal());
        document.getElementById('btn-ets-open-test-send').addEventListener('click', () => openTestSendModal());

        // Preview format tabs
        ['html', 'text', 'source'].forEach(tab => {
            const btn = document.getElementById(`tab-preview-${tab}`);
            if (btn) {
                btn.addEventListener('click', () => switchPreviewTab(tab));
            }
        });

        // Viewport width buttons
        document.getElementById('btn-viewport-desktop').addEventListener('click', () => setPreviewViewport(false));
        document.getElementById('btn-viewport-mobile').addEventListener('click', () => setPreviewViewport(true));

        // Confirmation modal buttons
        document.getElementById('btn-ets-modal-cancel').addEventListener('click', closeConfirmModal);
        document.getElementById('btn-ets-modal-confirm').addEventListener('click', executeConfirmedModalAction);
    }

    async function loadStudioInitialData() {
        try {
            const [posture] = await Promise.all([
                window.EmailTemplateStudioApi.getTestSendPosture().catch(() => null),
                loadTemplateCatalog(),
                loadAuditTrail()
            ]);
            if (posture) {
                state.testSendPosture = posture;
                renderTestSendPosturePill(posture);
            }
        } catch (err) {
            showBanner('error', 'Failed to initialize Email Template Studio', err.message);
        }
    }

    async function loadTemplateCatalog() {
        const search = document.getElementById('ets-search-input').value;
        const family = document.getElementById('ets-filter-family').value;
        const locale = document.getElementById('ets-filter-locale').value;

        try {
            const pageData = await window.EmailTemplateStudioApi.listTemplates({
                search,
                family,
                locale,
                page: 0,
                size: 50
            });
            state.templates = (pageData && pageData.content) ? pageData.content : [];
            document.getElementById('ets-template-count').textContent = `${state.templates.length} templates`;
            renderTemplateList();

            if (!state.selectedTemplateKey && state.templates.length > 0) {
                selectTemplate(state.templates[0].templateKey, state.templates[0].locale);
            }
        } catch (err) {
            showBanner('error', 'Template Catalog Error', err.message);
        }
    }

    function renderTemplateList() {
        const listEl = document.getElementById('ets-template-list');
        listEl.textContent = '';

        if (state.templates.length === 0) {
            const emptyLi = document.createElement('li');
            emptyLi.className = 'ets-tpl-key';
            emptyLi.textContent = 'No email templates match the current filter.';
            listEl.appendChild(emptyLi);
            return;
        }

        state.templates.forEach(tpl => {
            const li = document.createElement('li');
            const isSelected = tpl.templateKey === state.selectedTemplateKey && tpl.locale === state.selectedLocale;
            li.className = `ets-template-item${isSelected ? ' active' : ''}`;
            li.tabIndex = 0;

            const topRow = document.createElement('div');
            topRow.className = 'ets-tpl-item-top';

            const nameSpan = document.createElement('span');
            nameSpan.className = 'ets-tpl-name';
            nameSpan.textContent = tpl.name;

            const badge = document.createElement('span');
            badge.className = `ets-badge ${statusBadgeClass(tpl.status)}`;
            badge.textContent = `${tpl.status} (v${tpl.activeVersionNumber || '-'})`;

            topRow.appendChild(nameSpan);
            topRow.appendChild(badge);

            const metaDiv = document.createElement('div');
            metaDiv.className = 'ets-tpl-key';
            metaDiv.textContent = `${tpl.templateKey} · [${tpl.locale}] · ${tpl.family}`;

            li.appendChild(topRow);
            li.appendChild(metaDiv);

            li.addEventListener('click', () => selectTemplate(tpl.templateKey, tpl.locale));
            li.addEventListener('keydown', (ev) => {
                if (ev.key === 'Enter' || ev.key === ' ') {
                    ev.preventDefault();
                    selectTemplate(tpl.templateKey, tpl.locale);
                }
            });

            listEl.appendChild(li);
        });
    }

    async function selectTemplate(templateKey, locale) {
        state.selectedTemplateKey = templateKey;
        state.selectedLocale = locale || 'en';
        renderTemplateList();

        try {
            const [detail, versions, previewResult] = await Promise.all([
                window.EmailTemplateStudioApi.getTemplateDetail(templateKey, state.selectedLocale),
                window.EmailTemplateStudioApi.getVersionHistory(templateKey, state.selectedLocale),
                window.EmailTemplateStudioApi.previewTemplate(templateKey, state.selectedLocale, null, null)
            ]);

            state.currentTemplate = detail;
            state.versions = versions || [];

            populateEditorForm(detail);
            renderVersionHistoryTable(state.versions);
            renderPreviewAndValidation(previewResult);
            loadAuditTrail(templateKey, state.selectedLocale);
        } catch (err) {
            // If a newly selected locale variant does not exist yet in DB, allow creating a new localized draft
            if (err.status === 404 && state.currentTemplate) {
                document.getElementById('ets-active-meta').textContent =
                    `New localized variant [${state.selectedLocale}] for ${templateKey}`;
                showBanner('warning', 'New Locale Variant', `Locale '${state.selectedLocale}' has no saved version yet. Save a draft to initialize this locale.`);
            } else {
                showBanner('error', 'Failed to load template detail', err.message);
            }
        }
    }

    function populateEditorForm(tpl) {
        const editableSource = tpl.draftVersion || tpl.activeVersion || tpl;
        document.getElementById('ets-field-key').value = tpl.templateKey || '';
        document.getElementById('ets-field-locale').value = tpl.locale || 'en';
        document.getElementById('ets-field-subject').value = editableSource.subjectTemplate || '';
        document.getElementById('ets-field-title').value = editableSource.titleTemplate || '';
        document.getElementById('ets-field-preheader').value = editableSource.preheaderTemplate || '';
        document.getElementById('ets-field-body').value = editableSource.bodyMessageTemplate || '';
        document.getElementById('ets-field-badge-label').value = editableSource.statusBadgeLabel || '';
        document.getElementById('ets-field-badge-tone').value = editableSource.statusBadgeTone || 'INFO';
        document.getElementById('ets-field-cta-label').value = editableSource.primaryCtaLabel || '';
        document.getElementById('ets-field-cta-url').value = editableSource.primaryCtaUrl || '';
        document.getElementById('ets-field-security-callout').value = editableSource.securityCallout || '';
        document.getElementById('ets-field-reason').value = '';

        const activeMeta = document.getElementById('ets-active-meta');
        activeMeta.textContent = `Active: v${tpl.activeVersionNumber || 'none'} · Latest: v${tpl.latestVersionNumber || 1} · Lock: #${tpl.lockVersion}`;

        const badge = document.getElementById('ets-status-badge');
        badge.className = `ets-badge ${statusBadgeClass(tpl.status)}`;
        badge.textContent = tpl.hasUnpublishedDraft
            ? `DRAFT v${tpl.draftVersionNumber} (Active v${tpl.activeVersionNumber})`
            : `${tpl.status} v${tpl.activeVersionNumber}`;

        const chipsContainer = document.getElementById('ets-variable-chips');
        chipsContainer.textContent = '';
        (tpl.requiredVariables || []).forEach(v => {
            const chip = document.createElement('span');
            chip.className = 'ets-var-chip required';
            chip.textContent = `${v} (required)`;
            chipsContainer.appendChild(chip);
        });
        (tpl.optionalVariables || []).forEach(v => {
            const chip = document.createElement('span');
            chip.className = 'ets-var-chip';
            chip.textContent = `${v} (optional)`;
            chipsContainer.appendChild(chip);
        });
    }

    function collectDraftPayload() {
        return {
            locale: document.getElementById('ets-field-locale').value,
            subjectTemplate: document.getElementById('ets-field-subject').value,
            titleTemplate: document.getElementById('ets-field-title').value,
            preheaderTemplate: document.getElementById('ets-field-preheader').value,
            bodyMessageTemplate: document.getElementById('ets-field-body').value,
            statusBadgeLabel: document.getElementById('ets-field-badge-label').value,
            statusBadgeTone: document.getElementById('ets-field-badge-tone').value,
            primaryCtaLabel: document.getElementById('ets-field-cta-label').value,
            primaryCtaUrl: document.getElementById('ets-field-cta-url').value,
            securityCallout: document.getElementById('ets-field-security-callout').value,
            changeReason: document.getElementById('ets-field-reason').value,
            expectedLockVersion: state.currentTemplate ? state.currentTemplate.lockVersion : null
        };
    }

    async function handleValidateAndPreview() {
        if (!state.selectedTemplateKey) return;
        const payload = collectDraftPayload();
        try {
            const result = await window.EmailTemplateStudioApi.validateDraft(
                state.selectedTemplateKey,
                payload.locale,
                payload
            );
            renderPreviewAndValidation(result);
            if (result.valid) {
                showBanner('success', 'Validation Passed', 'Template draft conforms to Module 18 rendering, variable, localization, and security contracts.');
            } else {
                showBanner('error', 'Validation Failed', `Found ${result.errorCount} validation error(s). Fix errors before publishing.`);
            }
        } catch (err) {
            showBanner('error', 'Validation Request Failed', err.message);
        }
    }

    async function handleSaveDraft() {
        if (!state.selectedTemplateKey || state.isSubmitting) return;
        state.isSubmitting = true;
        const payload = collectDraftPayload();
        try {
            const saved = await window.EmailTemplateStudioApi.saveDraft(
                state.selectedTemplateKey,
                payload.locale,
                payload
            );
            const verNum = saved.savedVersion ? saved.savedVersion.versionNumber : '';
            const activeVer = saved.template ? saved.template.activeVersionNumber : '';
            showBanner(
                saved.validation && saved.validation.valid ? 'success' : 'warning',
                `Saved Immutable Version v${verNum}`,
                `Draft v${verNum} recorded. Active published version remains v${activeVer || 'none'}.`
            );
            await selectTemplate(state.selectedTemplateKey, payload.locale);
            await loadTemplateCatalog();
        } catch (err) {
            showBanner('error', 'Draft Save Failed', err.message);
        } finally {
            state.isSubmitting = false;
        }
    }

    function renderPreviewAndValidation(validationResponse) {
        if (!validationResponse) return;
        const panel = document.getElementById('ets-validation-panel');
        const list = document.getElementById('ets-diagnostics-list');
        list.textContent = '';

        const errors = validationResponse.errors || [];
        const warnings = validationResponse.warnings || [];

        if (errors.length === 0 && warnings.length === 0) {
            panel.hidden = true;
        } else {
            panel.hidden = false;
            errors.forEach(err => {
                const li = document.createElement('li');
                li.className = 'ets-diag-item';
                li.textContent = `[${err.errorCode}] (${err.field}): ${err.message}`;
                list.appendChild(li);
            });
            warnings.forEach(warn => {
                const li = document.createElement('li');
                li.className = 'ets-diag-item warning';
                li.textContent = `[${warn.errorCode}] (${warn.field}): ${warn.message}`;
                list.appendChild(li);
            });
        }

        const rendered = validationResponse.renderedPreview;
        if (rendered) {
            document.getElementById('ets-preview-subject').textContent = `Subject: ${rendered.subject || '--'}`;
            const locBadge = document.getElementById('ets-preview-locale-badge');
            locBadge.textContent = `${rendered.resolvedLocale} (${rendered.textDirection})`;

            // Render inside isolated <iframe sandbox=""> via srcdoc
            const iframe = document.getElementById('ets-preview-iframe');
            iframe.setAttribute('sandbox', '');
            iframe.srcdoc = rendered.htmlBody || '';

            document.getElementById('ets-preview-plain').textContent = rendered.plainTextBody || '';
            document.getElementById('ets-preview-source').textContent = rendered.htmlBody || '';
        }
    }

    function renderVersionHistoryTable(versions) {
        const tbody = document.getElementById('ets-version-tbody');
        tbody.textContent = '';

        if (!versions || versions.length === 0) {
            const tr = document.createElement('tr');
            const td = document.createElement('td');
            td.colSpan = 8;
            td.textContent = 'No version history found.';
            tr.appendChild(td);
            tbody.appendChild(tr);
            return;
        }

        versions.forEach(v => {
            const tr = document.createElement('tr');

            const tdVer = document.createElement('td');
            tdVer.textContent = `v${v.versionNumber}${v.active ? ' (ACTIVE)' : ''}${v.restoredFromVersion ? ` [from v${v.restoredFromVersion}]` : ''}`;

            const tdStatus = document.createElement('td');
            const statusSpan = document.createElement('span');
            statusSpan.className = `ets-badge ${statusBadgeClass(v.status)}`;
            statusSpan.textContent = v.status;
            tdStatus.appendChild(statusSpan);

            const tdSubj = document.createElement('td');
            tdSubj.textContent = v.subjectTemplate || '';

            const tdVal = document.createElement('td');
            tdVal.textContent = v.validationPassed ? 'PASSED' : 'FAILED';

            const tdActor = document.createElement('td');
            tdActor.textContent = v.actorId || 'SYSTEM';

            const tdReason = document.createElement('td');
            tdReason.textContent = v.changeReason || '--';

            const tdTime = document.createElement('td');
            tdTime.textContent = v.createdAt ? String(v.createdAt).replace('T', ' ').substring(0, 19) : '--';

            const tdActions = document.createElement('td');
            const compareBtn = document.createElement('button');
            compareBtn.type = 'button';
            compareBtn.className = 'ets-btn';
            compareBtn.style.marginRight = '6px';
            compareBtn.textContent = 'Compare vs Active';
            compareBtn.addEventListener('click', () => handleCompareVersion(v.versionNumber));
            tdActions.appendChild(compareBtn);

            if (!v.active && v.validationPassed) {
                const rollbackBtn = document.createElement('button');
                rollbackBtn.type = 'button';
                rollbackBtn.className = 'ets-btn warn';
                rollbackBtn.textContent = `Rollback to v${v.versionNumber}`;
                rollbackBtn.addEventListener('click', () => openRollbackModal(v.versionNumber));
                tdActions.appendChild(rollbackBtn);
            }

            tr.appendChild(tdVer);
            tr.appendChild(tdStatus);
            tr.appendChild(tdSubj);
            tr.appendChild(tdVal);
            tr.appendChild(tdActor);
            tr.appendChild(tdReason);
            tr.appendChild(tdTime);
            tr.appendChild(tdActions);
            tbody.appendChild(tr);
        });
    }

    async function handleCompareVersion(targetVersionNumber) {
        if (!state.currentTemplate) return;
        const baseVer = state.currentTemplate.activeVersionNumber || 1;
        try {
            const diff = await window.EmailTemplateStudioApi.compareVersions(
                state.selectedTemplateKey,
                state.selectedLocale,
                baseVer,
                targetVersionNumber
            );
            const panel = document.getElementById('ets-diff-panel');
            const title = document.getElementById('ets-diff-title');
            const tbody = document.getElementById('ets-diff-tbody');
            tbody.textContent = '';
            panel.hidden = false;
            title.textContent = `Escaped Diff Comparison: Active v${baseVer} vs v${targetVersionNumber} (${diff.changedFieldCount} field(s) changed)`;

            if (!diff.fieldDiffs || diff.fieldDiffs.length === 0) {
                const tr = document.createElement('tr');
                const td = document.createElement('td');
                td.colSpan = 3;
                td.textContent = 'Both versions have identical template field content.';
                tr.appendChild(td);
                tbody.appendChild(tr);
                return;
            }

            diff.fieldDiffs.forEach(d => {
                const tr = document.createElement('tr');
                const tdField = document.createElement('td');
                tdField.textContent = d.field;
                const tdBase = document.createElement('td');
                tdBase.textContent = d.baseValue;
                const tdTarget = document.createElement('td');
                tdTarget.textContent = d.targetValue;
                tr.appendChild(tdField);
                tr.appendChild(tdBase);
                tr.appendChild(tdTarget);
                tbody.appendChild(tr);
            });
        } catch (err) {
            showBanner('error', 'Version Comparison Failed', err.message);
        }
    }

    function openPublishModal() {
        if (!state.currentTemplate) return;
        const targetVer = state.currentTemplate.draftVersionNumber || state.currentTemplate.latestVersionNumber;
        state.pendingModalAction = {
            type: 'PUBLISH',
            targetVersion: targetVer
        };
        document.getElementById('ets-modal-title').textContent = `Confirm Publication of Version v${targetVer}`;
        document.getElementById('ets-modal-description').textContent =
            `You are about to publish immutable version v${targetVer} for template '${state.selectedTemplateKey}' [${state.selectedLocale}]. This will replace active version v${state.currentTemplate.activeVersionNumber || 'none'}.`;
        document.getElementById('ets-modal-recipient-group').hidden = true;
        document.getElementById('ets-modal-reason').value = document.getElementById('ets-field-reason').value || '';
        document.getElementById('ets-confirm-modal').hidden = false;
    }

    function openRollbackModal(targetVersion) {
        if (!state.currentTemplate) return;
        state.pendingModalAction = {
            type: 'ROLLBACK',
            targetVersion
        };
        document.getElementById('ets-modal-title').textContent = `Confirm Auditable Rollback to Historical Version v${targetVersion}`;
        document.getElementById('ets-modal-description').textContent =
            `Rolling back to v${targetVersion} preserves all historical versions and creates a new immutable published version derived from v${targetVersion}.`;
        document.getElementById('ets-modal-recipient-group').hidden = true;
        document.getElementById('ets-modal-reason').value = '';
        document.getElementById('ets-confirm-modal').hidden = false;
    }

    function openTestSendModal() {
        if (!state.currentTemplate) return;
        const targetVer = state.currentTemplate.draftVersionNumber || state.currentTemplate.activeVersionNumber || 1;
        state.pendingModalAction = {
            type: 'TEST_SEND',
            targetVersion: targetVer
        };
        document.getElementById('ets-modal-title').textContent = `Confirm Controlled Test Send (v${targetVer})`;
        document.getElementById('ets-modal-description').textContent =
            `Test sending validates and renders v${targetVer} without publishing it. Only server-side allowlisted test recipients are permitted.`;
        document.getElementById('ets-modal-recipient-group').hidden = false;
        const allowed = (state.testSendPosture && state.testSendPosture.allowedTestRecipients)
            ? state.testSendPosture.allowedTestRecipients.join(', ')
            : 'superadmin@hyrrapp.com, qa-sandbox@hyrrapp.com';
        document.getElementById('ets-modal-allowlist-hint').textContent = `Approved allowlist: ${allowed}`;
        document.getElementById('ets-modal-reason').value = 'Super Admin Studio verification test send';
        document.getElementById('ets-confirm-modal').hidden = false;
    }

    function closeConfirmModal() {
        state.pendingModalAction = null;
        document.getElementById('ets-confirm-modal').hidden = true;
    }

    async function executeConfirmedModalAction() {
        if (!state.pendingModalAction || state.isSubmitting) return;
        const reason = document.getElementById('ets-modal-reason').value.trim();
        if (!reason) {
            showBanner('error', 'Audit Reason Required', 'Please provide a non-empty audit reason before confirming.');
            return;
        }

        const action = state.pendingModalAction;
        state.isSubmitting = true;
        try {
            if (action.type === 'PUBLISH') {
                const res = await window.EmailTemplateStudioApi.publishVersion(
                    state.selectedTemplateKey,
                    state.selectedLocale,
                    {
                        targetVersionNumber: action.targetVersion,
                        expectedLockVersion: state.currentTemplate.lockVersion,
                        changeReason: reason,
                        confirmed: true
                    }
                );
                closeConfirmModal();
                showBanner('success', 'Version Published', `Version v${res.newActiveVersionNumber} is now the active published version.`);
                await selectTemplate(state.selectedTemplateKey, state.selectedLocale);
                await loadTemplateCatalog();
            } else if (action.type === 'ROLLBACK') {
                const res = await window.EmailTemplateStudioApi.rollbackVersion(
                    state.selectedTemplateKey,
                    state.selectedLocale,
                    action.targetVersion,
                    {
                        expectedLockVersion: state.currentTemplate.lockVersion,
                        changeReason: reason,
                        confirmed: true
                    }
                );
                closeConfirmModal();
                showBanner('success', 'Rollback Activated', `Restored v${res.restoredFromVersionNumber} as new active version v${res.newActiveVersionNumber}.`);
                await selectTemplate(state.selectedTemplateKey, state.selectedLocale);
                await loadTemplateCatalog();
            } else if (action.type === 'TEST_SEND') {
                const recipientEmail = document.getElementById('ets-modal-recipient').value.trim();
                const res = await window.EmailTemplateStudioApi.sendTestEmail(
                    state.selectedTemplateKey,
                    state.selectedLocale,
                    {
                        versionNumber: action.targetVersion,
                        recipientEmail,
                        confirmed: true,
                        idempotencyKey: `ui-test-${state.selectedTemplateKey}-v${action.targetVersion}-${Date.now()}`,
                        reason
                    }
                );
                closeConfirmModal();
                if (res.sent) {
                    showBanner('success', 'Test Email Sent', res.message);
                } else {
                    showBanner('warning', `Test Send Blocked (${res.deliveryStatus})`, res.message);
                }
                await loadAuditTrail(state.selectedTemplateKey, state.selectedLocale);
            }
        } catch (err) {
            closeConfirmModal();
            showBanner('error', `${action.type} Failed`, err.message);
        } finally {
            state.isSubmitting = false;
        }
    }

    async function loadAuditTrail(templateKey = null, locale = null) {
        try {
            const events = await window.EmailTemplateStudioApi.getAuditEvents(templateKey, locale);
            const tbody = document.getElementById('ets-audit-tbody');
            tbody.textContent = '';

            if (!events || events.length === 0) {
                const tr = document.createElement('tr');
                const td = document.createElement('td');
                td.colSpan = 7;
                td.textContent = 'No studio audit events recorded yet.';
                tr.appendChild(td);
                tbody.appendChild(tr);
                return;
            }

            events.forEach(ev => {
                const tr = document.createElement('tr');
                const tdTime = document.createElement('td');
                tdTime.textContent = ev.createdAt ? String(ev.createdAt).replace('T', ' ').substring(0, 19) : '--';
                const tdOp = document.createElement('td');
                tdOp.textContent = ev.operation;
                const tdOut = document.createElement('td');
                tdOut.textContent = ev.outcome;
                const tdTpl = document.createElement('td');
                tdTpl.textContent = `${ev.templateKey} [${ev.locale}]`;
                const tdVer = document.createElement('td');
                tdVer.textContent = `v${ev.versionNumber || '-'} (active: v${ev.previousActiveVersion || '-'} -> v${ev.newActiveVersion || '-'})`;
                const tdActor = document.createElement('td');
                tdActor.textContent = `${ev.actorId} (${ev.actorRole || ''})`;
                const tdDetails = document.createElement('td');
                tdDetails.textContent = ev.details || ev.changeReason || '';

                tr.appendChild(tdTime);
                tr.appendChild(tdOp);
                tr.appendChild(tdOut);
                tr.appendChild(tdTpl);
                tr.appendChild(tdVer);
                tr.appendChild(tdActor);
                tr.appendChild(tdDetails);
                tbody.appendChild(tr);
            });
        } catch (err) {
            // Non-blocking audit table error
        }
    }

    function renderTestSendPosturePill(posture) {
        const pill = document.getElementById('ets-test-send-pill');
        if (!pill) return;
        if (posture.liveTestSendAvailable) {
            pill.className = 'ets-posture-pill';
            pill.textContent = 'Test Send: Allowlist Adapter Ready';
        } else {
            pill.className = 'ets-posture-pill blocked';
            pill.textContent = 'Test Send: Blocked (Safe Default / Module 21 Pending)';
        }
    }

    function switchPreviewTab(tab) {
        ['html', 'text', 'source'].forEach(t => {
            document.getElementById(`tab-preview-${t}`).classList.toggle('active', t === tab);
        });
        document.getElementById('ets-preview-html-wrapper').hidden = tab !== 'html';
        document.getElementById('ets-preview-plain').hidden = tab !== 'text';
        document.getElementById('ets-preview-source').hidden = tab !== 'source';
    }

    function setPreviewViewport(isMobile) {
        document.getElementById('btn-viewport-desktop').classList.toggle('active', !isMobile);
        document.getElementById('btn-viewport-mobile').classList.toggle('active', isMobile);
        document.getElementById('ets-preview-iframe').classList.toggle('mobile', isMobile);
    }

    function statusBadgeClass(status) {
        const s = String(status || '').toUpperCase();
        if (s === 'PUBLISHED') return 'published';
        if (s === 'VALIDATED') return 'validated';
        if (s === 'VALIDATION_FAILED') return 'failed';
        return 'draft';
    }

    function showBanner(tone, title, message) {
        const banner = document.getElementById('ets-alert-banner');
        banner.className = `ets-alert-banner ${tone === 'success' ? 'success' : (tone === 'warning' ? 'warning' : '')}`;
        document.getElementById('ets-alert-title').textContent = `${title}: `;
        document.getElementById('ets-alert-message').textContent = message;
        banner.hidden = false;
    }
})();

