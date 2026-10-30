import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';

let isModalLoaded = false;
let cbMediaFiles = [];
let selectedCbFile = null;

export async function initCareerBreakModal() {
    console.log('[CareerBreak Modal] Initializing...');
    await ensureCareerBreakHtmlLoaded();
    bindCareerBreakEvents();
}

async function ensureCareerBreakHtmlLoaded() {
    const container = document.getElementById('pf-career-break-modal-container');
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch('/app/user/profile/career-break-modal/career-break-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindCareerBreakEvents();
        }
    } catch (err) {
        console.error('[CareerBreak Modal] Failed to load HTML:', err);
    }
}

export async function openCareerBreakModal() {
    await ensureCareerBreakHtmlLoaded();
    
    // Clear inputs
    const typeSelect = document.getElementById("cb-type");
    if (typeSelect) typeSelect.value = "";
    
    const locInput = document.getElementById("cb-location");
    if (locInput) locInput.value = "";

    const startMonth = document.getElementById("cb-start-month");
    if (startMonth) startMonth.value = "";

    const startYear = document.getElementById("cb-start-year");
    if (startYear) startYear.value = "";

    const endMonth = document.getElementById("cb-end-month");
    if (endMonth) endMonth.value = "";

    const endYear = document.getElementById("cb-end-year");
    if (endYear) endYear.value = "";

    const highlights = document.getElementById("cb-highlights");
    const counter = document.getElementById("cb-counter");
    if (highlights) {
        highlights.value = "";
        if (counter) counter.textContent = "0/2,000";
    }

    const headline = document.getElementById("cb-headline");
    if (headline) headline.value = "";

    const currentCheck = document.getElementById('cb-current-check');
    const endGroup = document.getElementById('cb-end-group');
    if (currentCheck) {
        currentCheck.checked = true;
        if (endGroup) endGroup.style.display = 'none';
    }

    const mediaTitleInput = document.getElementById("cb-custom-media-title");
    const mediaStatus = document.getElementById("cb-media-file-status");
    const mediaFileInput = document.getElementById("cb-media-file-input");
    const mediaRow = document.getElementById("cb-custom-media-row");

    if (mediaTitleInput) mediaTitleInput.value = "";
    if (mediaStatus) mediaStatus.textContent = "No file chosen";
    if (mediaFileInput) mediaFileInput.value = "";
    if (mediaRow) mediaRow.style.display = "none";
    selectedCbFile = null;

    cbMediaFiles = [];
    renderCbMedia();

    const modal = document.getElementById('modal-career-break');
    if (modal) {
        modal.classList.add('active');
        modal.style.display = 'flex';
    }
}

export function closeCareerBreakModal() {
    const modal = document.getElementById('modal-career-break');
    if (modal) {
        modal.classList.remove('active');
        modal.style.display = 'none';
    }
}

function bindCareerBreakEvents() {
    const modal = document.getElementById('modal-career-break');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-career-break');
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = 'true';
        closeBtn.addEventListener('click', () => {
            closeCareerBreakModal();
        });
    }

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            confirmDiscard(closeCareerBreakModal);
        }
    });

    const currentCheck = document.getElementById('cb-current-check');
    const endGroup = document.getElementById('cb-end-group');
    if (currentCheck && endGroup && !currentCheck.dataset.bound) {
        currentCheck.dataset.bound = 'true';
        currentCheck.addEventListener('change', () => {
            endGroup.style.display = currentCheck.checked ? 'none' : 'grid';
        });
    }

    const highlights = document.getElementById("cb-highlights");
    const counter = document.getElementById("cb-counter");
    if (highlights && counter && !highlights.dataset.bound) {
        highlights.dataset.bound = "true";
        highlights.addEventListener("input", () => {
            counter.textContent = `${highlights.value.length.toLocaleString()}/2,000`;
        });
    }

    // Media add handlers
    const addMediaBtn = document.getElementById("btn-cb-add-media");
    const mediaRow = document.getElementById("cb-custom-media-row");
    const uploadFileBtn = document.getElementById("btn-cb-upload-file");
    const mediaFileInput = document.getElementById("cb-media-file-input");
    const mediaStatus = document.getElementById("cb-media-file-status");
    const confirmMediaBtn = document.getElementById("btn-cb-confirm-media");
    const cancelMediaBtn = document.getElementById("btn-cb-cancel-media");
    const mediaTitleInput = document.getElementById("cb-custom-media-title");

    if (addMediaBtn && mediaRow && !addMediaBtn.dataset.bound) {
        addMediaBtn.dataset.bound = "true";
        addMediaBtn.addEventListener("click", () => {
            mediaRow.style.display = "flex";
            if (mediaTitleInput) mediaTitleInput.focus();
        });
    }

    if (uploadFileBtn && mediaFileInput && !uploadFileBtn.dataset.bound) {
        uploadFileBtn.dataset.bound = "true";
        uploadFileBtn.addEventListener("click", () => {
            mediaFileInput.click();
        });
    }

    if (mediaFileInput && !mediaFileInput.dataset.bound) {
        mediaFileInput.dataset.bound = "true";
        mediaFileInput.addEventListener("change", (e) => {
            const file = e.target.files[0];
            if (!file) return;
            selectedCbFile = file;
            if (mediaStatus) mediaStatus.textContent = file.name;
            if (mediaTitleInput && !mediaTitleInput.value.trim()) {
                mediaTitleInput.value = file.name.split('.')[0];
            }
        });
    }

    if (confirmMediaBtn && !confirmMediaBtn.dataset.bound) {
        confirmMediaBtn.dataset.bound = "true";
        confirmMediaBtn.addEventListener("click", () => {
            const titleVal = mediaTitleInput ? mediaTitleInput.value.trim() : "";
            if (!titleVal && !selectedCbFile) return;

            const mediaItem = {
                id: Date.now() + Math.random().toString(36).substr(2, 9),
                title: titleVal || (selectedCbFile ? selectedCbFile.name : "Untitled Media"),
                name: selectedCbFile ? selectedCbFile.name : (titleVal || "Link"),
                sizeStr: selectedCbFile ? formatBytes(selectedCbFile.size) : 'Media Item',
                type: selectedCbFile ? (selectedCbFile.type || getExtension(selectedCbFile.name)) : 'LINK',
                isImage: selectedCbFile ? selectedCbFile.type.startsWith("image/") : false,
                previewUrl: null
            };

            if (selectedCbFile && mediaItem.isImage) {
                const reader = new FileReader();
                reader.onload = (evt) => {
                    mediaItem.previewUrl = evt.target.result;
                    renderCbMedia();
                };
                reader.readAsDataURL(selectedCbFile);
            }

            cbMediaFiles.push(mediaItem);
            renderCbMedia();

            // Reset inline form
            if (mediaTitleInput) mediaTitleInput.value = "";
            if (mediaStatus) mediaStatus.textContent = "No file chosen";
            if (mediaFileInput) mediaFileInput.value = "";
            selectedCbFile = null;
            if (mediaRow) mediaRow.style.display = "none";
        });
    }

    if (cancelMediaBtn && mediaRow && !cancelMediaBtn.dataset.bound) {
        cancelMediaBtn.dataset.bound = "true";
        cancelMediaBtn.addEventListener("click", () => {
            if (mediaTitleInput) mediaTitleInput.value = "";
            if (mediaStatus) mediaStatus.textContent = "No file chosen";
            if (mediaFileInput) mediaFileInput.value = "";
            selectedCbFile = null;
            mediaRow.style.display = "none";
        });
    }

    const form = document.getElementById('form-career-break');
    if (form && !form.dataset.bound) {
        form.dataset.bound = 'true';
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const breakType = document.getElementById('cb-type')?.value;
            const location = document.getElementById('cb-location')?.value.trim();
            const isCurrent = document.getElementById('cb-current-check')?.checked ?? false;
            const startMonth = document.getElementById('cb-start-month')?.value || '';
            const startYear = document.getElementById('cb-start-year')?.value || '';
            const endMonth = isCurrent ? '' : (document.getElementById('cb-end-month')?.value || '');
            const endYear = isCurrent ? '' : (document.getElementById('cb-end-year')?.value || '');
            const highlights = document.getElementById('cb-highlights')?.value.trim();

            if (!breakType) {
                if (window.showProfileToast) {
                    window.showProfileToast('Please select a type of break.', 'error');
                }
                return;
            }

            if (!startYear) {
                if (window.showProfileToast) {
                    window.showProfileToast('Start year is required.', 'error');
                }
                return;
            }

            if (!isCurrent && startYear && endYear && parseInt(endYear, 10) < parseInt(startYear, 10)) {
                if (window.showProfileToast) {
                    window.showProfileToast('End year cannot be earlier than start year.', 'error');
                }
                return;
            }

            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Saving...';
            }

            try {
                const startDate = startMonth && startYear ? `${startMonth} ${startYear}` : startYear;
                const endDate = isCurrent ? null : (endMonth && endYear ? `${endMonth} ${endYear}` : (endYear || endMonth || null));
                await profileApi.saveCareerBreak({
                    breakType: breakType,
                    location: location,
                    startDate: startDate,
                    endDate: endDate,
                    description: highlights
                });

                if (window.refreshProfileData) {
                    await window.refreshProfileData();
                }
                if (window.showProfileToast) {
                    window.showProfileToast('Career break saved successfully!', 'success');
                }
                closeCareerBreakModal();
            } catch (err) {
                console.error('[CareerBreak Modal] Failed to save career break:', err);
                if (window.showProfileToast) {
                    window.showProfileToast(err.message || 'Failed to save career break.', 'error');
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

function renderCbMedia() {
    const container = document.getElementById("cb-media-container");
    if (!container) return;

    if (cbMediaFiles.length === 0) {
        container.innerHTML = "";
        return;
    }

    container.innerHTML = cbMediaFiles.map((m) => `
        <div class="cb-media-item">
            <div class="cb-media-left">
                ${m.isImage && m.previewUrl ? `
                    <img src="${m.previewUrl}" alt="${escapeHtml(m.title)}" class="cb-media-thumb" />
                ` : `
                    <div class="cb-media-icon-badge">
                        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                            <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                            <polyline points="14 2 14 8 20 8"></polyline>
                        </svg>
                    </div>
                `}
                <div class="cb-media-info">
                    <span class="cb-media-name" title="${escapeHtml(m.title)}">${escapeHtml(m.title)}</span>
                    <span class="cb-media-meta">${escapeHtml(m.sizeStr)} &bull; ${escapeHtml(m.type.toUpperCase())}</span>
                </div>
            </div>
            <button type="button" class="cb-media-remove" data-id="${m.id}" title="Remove file">&times;</button>
        </div>
    `).join('');

    const removeBtns = container.querySelectorAll(".cb-media-remove");
    removeBtns.forEach(btn => {
        btn.addEventListener("click", () => {
            const id = btn.dataset.id;
            cbMediaFiles = cbMediaFiles.filter(item => item.id !== id);
            renderCbMedia();
        });
    });
}

function formatBytes(bytes) {
    if (!bytes || bytes === 0) return '0 Bytes';
    const k = 1024;
    const sizes = ['Bytes', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(1)) + ' ' + sizes[i];
}

function getExtension(filename) {
    if (!filename) return 'FILE';
    const parts = filename.split('.');
    return parts.length > 1 ? parts.pop() : 'FILE';
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}
