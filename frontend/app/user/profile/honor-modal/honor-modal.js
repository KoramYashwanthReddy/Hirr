import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';

let isModalLoaded = false;
let hnrMediaFiles = [];
let pendingHnrFile = null;

export async function initHonorModal() {
    console.log('[Honor Modal] Initializing...');
    await ensureHonorHtmlLoaded();
    bindHonorEvents();
}

async function ensureHonorHtmlLoaded() {
    const container = document.getElementById('pf-honor-modal-container');
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch('/app/user/profile/honor-modal/honor-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindHonorEvents();
        }
    } catch (err) {
        console.error('[Honor Modal] Failed to load HTML:', err);
    }
}

export function openHonorModal() {
    ensureHonorHtmlLoaded().then(() => {
        const modal = document.getElementById('modal-honor');
        if (modal) modal.style.display = 'flex';
    });
}

export function closeHonorModal() {
    const modal = document.getElementById('modal-honor');
    if (modal) modal.style.display = 'none';
}

function bindHonorEvents() {
    const modal = document.getElementById('modal-honor');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-honor');
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = 'true';
        closeBtn.addEventListener('click', () => {
            closeHonorModal();
        });
    }

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            confirmDiscard(closeHonorModal);
        }
    });

    // Title Counter
    const titleInput = document.getElementById('hnr-title');
    const titleCounter = document.getElementById('hnr-title-counter');
    if (titleInput && titleCounter && !titleInput.dataset.bound) {
        titleInput.dataset.bound = 'true';
        titleInput.addEventListener('input', () => {
            titleCounter.textContent = `${titleInput.value.length}/255`;
        });
    }

    // Issuer Counter
    const issuerInput = document.getElementById('hnr-issuer');
    const issuerCounter = document.getElementById('hnr-issuer-counter');
    if (issuerInput && issuerCounter && !issuerInput.dataset.bound) {
        issuerInput.dataset.bound = 'true';
        issuerInput.addEventListener('input', () => {
            issuerCounter.textContent = `${issuerInput.value.length}/255`;
        });
    }

    // Description Counter
    const descTextarea = document.getElementById('hnr-desc');
    const descCounter = document.getElementById('hnr-desc-counter');
    if (descTextarea && descCounter && !descTextarea.dataset.bound) {
        descTextarea.dataset.bound = 'true';
        descTextarea.addEventListener('input', () => {
            descCounter.textContent = `${descTextarea.value.length.toLocaleString()}/2,000`;
        });
    }

    // Media Functionality
    const btnAddMedia = document.getElementById('btn-hnr-add-media');
    const customMediaRow = document.getElementById('hnr-custom-media-row');
    const fileInput = document.getElementById('hnr-media-file-input');
    const btnUploadFile = document.getElementById('btn-hnr-upload-file');
    const fileStatus = document.getElementById('hnr-media-file-status');
    const customTitleInput = document.getElementById('hnr-custom-media-title');
    const btnConfirmMedia = document.getElementById('btn-hnr-confirm-media');
    const btnCancelMedia = document.getElementById('btn-hnr-cancel-media');

    if (btnAddMedia && customMediaRow && !btnAddMedia.dataset.bound) {
        btnAddMedia.dataset.bound = 'true';
        btnAddMedia.addEventListener('click', () => {
            customMediaRow.style.display = 'flex';
            btnAddMedia.style.display = 'none';
        });
    }

    if (btnUploadFile && fileInput && !btnUploadFile.dataset.bound) {
        btnUploadFile.dataset.bound = 'true';
        btnUploadFile.addEventListener('click', () => {
            fileInput.click();
        });
    }

    if (fileInput && !fileInput.dataset.bound) {
        fileInput.dataset.bound = 'true';
        fileInput.addEventListener('change', (e) => {
            if (e.target.files && e.target.files[0]) {
                pendingHnrFile = e.target.files[0];
                if (fileStatus) fileStatus.textContent = pendingHnrFile.name;
                if (customTitleInput && !customTitleInput.value.trim()) {
                    customTitleInput.value = pendingHnrFile.name.replace(/\.[^/.]+$/, "");
                }
            }
        });
    }

    if (btnCancelMedia && !btnCancelMedia.dataset.bound) {
        btnCancelMedia.dataset.bound = 'true';
        btnCancelMedia.addEventListener('click', () => {
            resetHnrMediaForm();
        });
    }

    if (btnConfirmMedia && !btnConfirmMedia.dataset.bound) {
        btnConfirmMedia.dataset.bound = 'true';
        btnConfirmMedia.addEventListener('click', () => {
            const title = customTitleInput?.value.trim() || (pendingHnrFile ? pendingHnrFile.name : 'Untitled Media');
            
            if (pendingHnrFile) {
                const reader = new FileReader();
                reader.onload = (e) => {
                    hnrMediaFiles.push({
                        id: Date.now(),
                        title: title,
                        fileName: pendingHnrFile.name,
                        fileType: pendingHnrFile.type,
                        dataUrl: e.target.result
                    });
                    renderHnrMediaItems();
                    resetHnrMediaForm();
                };
                reader.readAsDataURL(pendingHnrFile);
            } else if (title) {
                hnrMediaFiles.push({
                    id: Date.now(),
                    title: title,
                    fileName: 'Link/Document',
                    fileType: 'document',
                    dataUrl: null
                });
                renderHnrMediaItems();
                resetHnrMediaForm();
            }
        });
    }

    const form = document.getElementById('form-honor');
    if (form && !form.dataset.bound) {
        form.dataset.bound = 'true';
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const title = document.getElementById('hnr-title')?.value.trim();
            const assoc = document.getElementById('hnr-associated')?.value;
            const issuer = document.getElementById('hnr-issuer')?.value.trim();
            const month = document.getElementById('hnr-month')?.value;
            const year = document.getElementById('hnr-year')?.value;
            const desc = document.getElementById('hnr-desc')?.value.trim();

            if (!title) {
                if (window.showProfileToast) {
                    window.showProfileToast('Honor title is required.', 'error');
                }
                return;
            }

            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Saving...';
            }

            try {
                const issueDate = month && year ? `${month} ${year}` : (year || month || null);
                await profileApi.saveHonor({
                    title: title,
                    associatedWith: assoc,
                    issuer: issuer,
                    issueDate: issueDate,
                    description: desc
                });

                if (window.refreshProfileData) {
                    await window.refreshProfileData();
                }
                if (window.showProfileToast) {
                    window.showProfileToast('Honor saved successfully!', 'success');
                }
                closeHonorModal();
            } catch (err) {
                console.error('[Honor Modal] Failed to save honor:', err);
                if (window.showProfileToast) {
                    window.showProfileToast(err.message || 'Failed to save honor.', 'error');
                }
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Save';
                }
            }
        });
    }
}

function resetHnrMediaForm() {
    const customMediaRow = document.getElementById('hnr-custom-media-row');
    const btnAddMedia = document.getElementById('btn-hnr-add-media');
    const fileInput = document.getElementById('hnr-media-file-input');
    const fileStatus = document.getElementById('hnr-media-file-status');
    const customTitleInput = document.getElementById('hnr-custom-media-title');

    pendingHnrFile = null;
    if (fileInput) fileInput.value = '';
    if (fileStatus) fileStatus.textContent = 'No file chosen';
    if (customTitleInput) customTitleInput.value = '';
    if (customMediaRow) customMediaRow.style.display = 'none';
    if (btnAddMedia) btnAddMedia.style.display = 'inline-block';
}

function renderHnrMediaItems() {
    const container = document.getElementById('hnr-media-container');
    if (!container) return;

    container.innerHTML = '';
    hnrMediaFiles.forEach((item) => {
        const itemEl = document.createElement('div');
        itemEl.className = 'hnr-media-item';

        let thumbHtml = '';
        if (item.dataUrl && item.fileType.startsWith('image/')) {
            thumbHtml = `<img src="${item.dataUrl}" class="hnr-media-thumb" alt="media">`;
        } else {
            const ext = item.fileName.split('.').pop().toUpperCase() || 'FILE';
            thumbHtml = `<div class="hnr-media-thumb">${ext.substring(0, 4)}</div>`;
        }

        itemEl.innerHTML = `
            ${thumbHtml}
            <div class="hnr-media-info">
                <span class="hnr-media-title-text" title="${item.title}">${item.title}</span>
                <span class="hnr-media-sub-text">${item.fileName}</span>
            </div>
            <button type="button" class="hnr-media-remove-btn" title="Remove">&times;</button>
        `;

        itemEl.querySelector('.hnr-media-remove-btn').addEventListener('click', () => {
            hnrMediaFiles = hnrMediaFiles.filter(m => m.id !== item.id);
            renderHnrMediaItems();
        });

        container.appendChild(itemEl);
    });
}

