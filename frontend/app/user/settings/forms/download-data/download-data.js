import { settingsApi } from '../../settings.api.js';

export function initDownloadDataForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-download-data');
    const triggerExportBtn = document.getElementById('btn-trigger-export');
    const exportStatusBox = document.getElementById('latest-export-status-box');
    const exportStatusBadge = document.getElementById('export-status-badge');
    const exportSizeLabel = document.getElementById('export-size-label');
    const exportExpiryLabel = document.getElementById('export-expiry-label');
    const downloadExportLink = document.getElementById('btn-download-export-file');
    const inventoryContainer = document.getElementById('data-inventory-container');
    const feedbackMsg = document.getElementById('export-feedback-msg');

    // Correction Modal elements
    const openCorrectionBtn = document.getElementById('btn-open-correction-modal');
    const closeCorrectionBtn = document.getElementById('btn-close-correction-modal');
    const cancelCorrectionBtn = document.getElementById('btn-cancel-correction');
    const correctionModal = document.getElementById('correction-modal-overlay');
    const correctionForm = document.getElementById('correction-request-form');

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    async function loadInventory() {
        if (!inventoryContainer) return;
        try {
            const res = await settingsApi.getDataInventory();
            const data = res?.data || res;
            const categories = data?.categories || [];
            renderInventory(categories);
        } catch (err) {
            console.error('Failed to load data inventory:', err);
            inventoryContainer.innerHTML = '<div style="padding:12px; color:#EF4444;">Failed to load data inventory.</div>';
        }
    }

    function renderInventory(categories) {
        if (!inventoryContainer) return;
        if (categories.length === 0) {
            inventoryContainer.innerHTML = '<div style="padding:12px; color:#64748B;">No inventory categories found.</div>';
            return;
        }

        inventoryContainer.innerHTML = categories.map((cat, idx) => `
            <div style="border-bottom:${idx === categories.length - 1 ? 'none' : '1px solid #E2E8F0'}; padding:12px 16px;">
                <div style="display:flex; justify-content:space-between; align-items:center;">
                    <div style="font-weight:600; font-size:0.875rem; color:#1E293B;">${escapeHtml(cat.categoryName)}</div>
                    <div>
                        <span style="font-size:0.7rem; font-weight:700; padding:2px 6px; border-radius:4px; ${cat.includedInExport ? 'background:#DCFCE7; color:#15803D;' : 'background:#F1F5F9; color:#64748B;'}">
                            ${cat.includedInExport ? 'Exportable' : 'Excluded from Export'}
                        </span>
                    </div>
                </div>
                <div style="font-size:0.8rem; color:#475569; margin-top:2px;">${escapeHtml(cat.description)}</div>
                <div style="font-size:0.75rem; color:#64748B; margin-top:4px; display:flex; gap:16px; flex-wrap:wrap;">
                    <span><strong>Location:</strong> ${escapeHtml(cat.storageLocation)}</span>
                    <span><strong>Retention:</strong> ${escapeHtml(cat.retentionRule)}</span>
                    <span><strong>Correction:</strong> ${escapeHtml(cat.correctionMethod)}</span>
                </div>
            </div>
        `).join('');
    }

    async function loadLatestExport() {
        try {
            const res = await settingsApi.getDataExports();
            const exports = res?.data || res || [];
            if (exports.length > 0) {
                const latest = exports[0];
                renderExportStatus(latest);
            }
        } catch (err) {
            console.warn('No existing exports found:', err);
        }
    }

    function renderExportStatus(exportDto) {
        if (!exportStatusBox) return;
        if (exportDto.status === 'COMPLETED' && exportDto.downloadUrl) {
            exportStatusBadge.textContent = 'READY FOR DOWNLOAD';
            exportStatusBadge.style.background = '#DCFCE7';
            exportStatusBadge.style.color = '#15803D';
            exportSizeLabel.textContent = formatBytes(exportDto.fileSizeBytes);
            exportExpiryLabel.textContent = exportDto.expiresAt ? `Expires: ${new Date(exportDto.expiresAt).toLocaleString()}` : '';
            downloadExportLink.href = exportDto.downloadUrl;
            downloadExportLink.style.display = 'inline-block';
            exportStatusBox.style.display = 'block';
        } else if (exportDto.status === 'EXPIRED') {
            exportStatusBadge.textContent = 'EXPIRED';
            exportStatusBadge.style.background = '#FEE2E2';
            exportStatusBadge.style.color = '#991B1B';
            downloadExportLink.style.display = 'none';
            exportExpiryLabel.textContent = 'This archive has expired. Request a new export.';
            exportStatusBox.style.display = 'block';
        }
    }

    if (triggerExportBtn) {
        triggerExportBtn.addEventListener('click', async () => {
            triggerExportBtn.disabled = true;
            triggerExportBtn.textContent = 'Generating...';

            try {
                const res = await settingsApi.requestDataExport();
                const exportDto = res?.data || res;
                showFeedback('Export archive generated successfully!', '#10B981', '#ECFDF5');
                renderExportStatus(exportDto);
            } catch (err) {
                console.error('Export error:', err);
                showFeedback(err?.message || 'Error generating export', '#EF4444', '#FEF2F2');
            } finally {
                triggerExportBtn.disabled = false;
                triggerExportBtn.textContent = 'Request Export';
            }
        });
    }

    // Modal controls
    if (openCorrectionBtn && correctionModal) {
        openCorrectionBtn.addEventListener('click', () => {
            correctionModal.style.display = 'flex';
        });
    }

    const closeModals = () => {
        if (correctionModal) correctionModal.style.display = 'none';
    };

    if (closeCorrectionBtn) closeCorrectionBtn.addEventListener('click', closeModals);
    if (cancelCorrectionBtn) cancelCorrectionBtn.addEventListener('click', closeModals);

    if (correctionForm) {
        correctionForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const fieldName = document.getElementById('corr-field-name')?.value;
            const currentValue = document.getElementById('corr-current-value')?.value;
            const requestedValue = document.getElementById('corr-requested-value')?.value;
            const reason = document.getElementById('corr-reason')?.value;

            try {
                await settingsApi.submitCorrectionRequest({
                    fieldName,
                    currentValue,
                    requestedValue,
                    reason
                });
                closeModals();
                correctionForm.reset();
                showFeedback('Correction request submitted for administrative review.', '#10B981', '#ECFDF5');
            } catch (err) {
                console.error('Correction submission error:', err);
                showFeedback(err?.message || 'Error submitting correction', '#EF4444', '#FEF2F2');
            }
        });
    }

    function showFeedback(msg, textColor, bgColor) {
        if (!feedbackMsg) return;
        feedbackMsg.textContent = msg;
        feedbackMsg.style.color = textColor;
        feedbackMsg.style.backgroundColor = bgColor;
        feedbackMsg.style.display = 'block';
        setTimeout(() => {
            feedbackMsg.style.display = 'none';
        }, 5000);
    }

    function formatBytes(bytes) {
        if (!bytes || bytes === 0) return '0 Bytes';
        const k = 1024;
        const sizes = ['Bytes', 'KB', 'MB'];
        const i = Math.floor(Math.log(bytes) / Math.log(k));
        return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i];
    }

    function escapeHtml(text) {
        if (!text) return '';
        const div = document.createElement('div');
        div.textContent = text;
        return div.innerHTML;
    }

    loadInventory();
    loadLatestExport();
}
