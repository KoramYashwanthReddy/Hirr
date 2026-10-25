import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';

let isModalLoaded = false;
let volMediaFiles = [];
let pendingVolFile = null;

export async function initVolunteerModal() {
    console.log('[Volunteer Modal] Initializing...');
    await ensureVolunteerHtmlLoaded();
    bindVolunteerEvents();
}

async function ensureVolunteerHtmlLoaded() {
    const container = document.getElementById('pf-volunteer-modal-container');
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch('/app/user/profile/volunteer-modal/volunteer-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindVolunteerEvents();
        }
    } catch (err) {
        console.error('[Volunteer Modal] Failed to load HTML:', err);
    }
}

export function openVolunteerModal() {
    ensureVolunteerHtmlLoaded().then(() => {
        const modal = document.getElementById('modal-volunteer');
        if (modal) modal.style.display = 'flex';
    });
}

export function closeVolunteerModal() {
    const modal = document.getElementById('modal-volunteer');
    if (modal) modal.style.display = 'none';
}

function bindVolunteerEvents() {
    const modal = document.getElementById('modal-volunteer');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-volunteer');
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = 'true';
        closeBtn.addEventListener('click', () => {
            closeVolunteerModal();
        });
    }

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            confirmDiscard(closeVolunteerModal);
        }
    });

    const currentCheck = document.getElementById('vol-current-check');
    const endGroup = document.getElementById('vol-end-group');
    if (currentCheck && endGroup && !currentCheck.dataset.bound) {
        currentCheck.dataset.bound = 'true';
        currentCheck.addEventListener('change', () => {
            endGroup.style.display = currentCheck.checked ? 'none' : 'block';
        });
    }

    // Description Counter
    const descTextarea = document.getElementById('vol-desc');
    const descCounter = document.getElementById('vol-desc-counter');
    if (descTextarea && descCounter && !descTextarea.dataset.bound) {
        descTextarea.dataset.bound = 'true';
        descTextarea.addEventListener('input', () => {
            const len = descTextarea.value.length;
            descCounter.textContent = `${len.toLocaleString()}/2,000`;
        });
    }

    // Media Functionality
    const btnAddMedia = document.getElementById('btn-vol-add-media');
    const customMediaRow = document.getElementById('vol-custom-media-row');
    const fileInput = document.getElementById('vol-media-file-input');
    const btnUploadFile = document.getElementById('btn-vol-upload-file');
    const fileStatus = document.getElementById('vol-media-file-status');
    const customTitleInput = document.getElementById('vol-custom-media-title');
    const btnConfirmMedia = document.getElementById('btn-vol-confirm-media');
    const btnCancelMedia = document.getElementById('btn-vol-cancel-media');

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
                pendingVolFile = e.target.files[0];
                if (fileStatus) fileStatus.textContent = pendingVolFile.name;
                if (customTitleInput && !customTitleInput.value.trim()) {
                    customTitleInput.value = pendingVolFile.name.replace(/\.[^/.]+$/, "");
                }
            }
        });
    }

    if (btnCancelMedia && !btnCancelMedia.dataset.bound) {
        btnCancelMedia.dataset.bound = 'true';
        btnCancelMedia.addEventListener('click', () => {
            resetVolMediaForm();
        });
    }

    if (btnConfirmMedia && !btnConfirmMedia.dataset.bound) {
        btnConfirmMedia.dataset.bound = 'true';
        btnConfirmMedia.addEventListener('click', () => {
            const title = customTitleInput?.value.trim() || (pendingVolFile ? pendingVolFile.name : 'Untitled Media');
            
            if (pendingVolFile) {
                const reader = new FileReader();
                reader.onload = (e) => {
                    volMediaFiles.push({
                        id: Date.now(),
                        title: title,
                        fileName: pendingVolFile.name,
                        fileType: pendingVolFile.type,
                        dataUrl: e.target.result
                    });
                    renderVolMediaItems();
                    resetVolMediaForm();
                };
                reader.readAsDataURL(pendingVolFile);
            } else if (title) {
                volMediaFiles.push({
                    id: Date.now(),
                    title: title,
                    fileName: 'Link/Document',
                    fileType: 'document',
                    dataUrl: null
                });
                renderVolMediaItems();
                resetVolMediaForm();
            }
        });
    }

    const form = document.getElementById('form-volunteer');
    if (form && !form.dataset.bound) {
        form.dataset.bound = 'true';
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const org = document.getElementById('vol-org')?.value.trim();
            const role = document.getElementById('vol-role')?.value.trim();
            const cause = document.getElementById('vol-cause')?.value;
            const desc = document.getElementById('vol-desc')?.value.trim();

            if (!org) {
                if (window.showProfileToast) {
                    window.showProfileToast("Organization is required.", "error");
                }
                return;
            }

            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Saving...';
            }

            try {
                await profileApi.saveVolunteer({
                    organization: org,
                    role: role,
                    cause: cause,
                    description: desc
                });

                if (window.refreshProfileData) {
                    await window.refreshProfileData();
                }
                if (window.showProfileToast) {
                    window.showProfileToast('Volunteer experience saved successfully!', 'success');
                }
                closeVolunteerModal();
            } catch (err) {
                console.error('[Volunteer Modal] Failed to save volunteer:', err);
                if (window.showProfileToast) {
                    window.showProfileToast(err.message || 'Failed to save volunteer experience.', 'error');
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

function resetVolMediaForm() {
    const customMediaRow = document.getElementById('vol-custom-media-row');
    const btnAddMedia = document.getElementById('btn-vol-add-media');
    const fileInput = document.getElementById('vol-media-file-input');
    const fileStatus = document.getElementById('vol-media-file-status');
    const customTitleInput = document.getElementById('vol-custom-media-title');

    pendingVolFile = null;
    if (fileInput) fileInput.value = '';
    if (fileStatus) fileStatus.textContent = 'No file chosen';
    if (customTitleInput) customTitleInput.value = '';
    if (customMediaRow) customMediaRow.style.display = 'none';
    if (btnAddMedia) btnAddMedia.style.display = 'inline-block';
}

function renderVolMediaItems() {
    const container = document.getElementById('vol-media-container');
    if (!container) return;

    container.innerHTML = '';
    volMediaFiles.forEach((item) => {
        const itemEl = document.createElement('div');
        itemEl.className = 'vol-media-item';

        let thumbHtml = '';
        if (item.dataUrl && item.fileType.startsWith('image/')) {
            thumbHtml = `<img src="${item.dataUrl}" class="vol-media-thumb" alt="media">`;
        } else {
            const ext = item.fileName.split('.').pop().toUpperCase() || 'FILE';
            thumbHtml = `<div class="vol-media-thumb">${ext.substring(0, 4)}</div>`;
        }

        itemEl.innerHTML = `
            ${thumbHtml}
            <div class="vol-media-info">
                <span class="vol-media-title-text" title="${item.title}">${item.title}</span>
                <span class="vol-media-sub-text">${item.fileName}</span>
            </div>
            <button type="button" class="vol-media-remove-btn" title="Remove">&times;</button>
        `;

        itemEl.querySelector('.vol-media-remove-btn').addEventListener('click', () => {
            volMediaFiles = volMediaFiles.filter(m => m.id !== item.id);
            renderVolMediaItems();
        });

        container.appendChild(itemEl);
    });
}

