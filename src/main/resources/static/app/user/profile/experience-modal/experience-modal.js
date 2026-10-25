/**
 * Experience Modal Controller
 * File: src/main/resources/static/app/user/profile/experience-modal/experience-modal.js
 */

import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';

let isModalLoaded = false;
let expSkills = [];
let expMediaFiles = [];
let selectedExpFile = null;

export async function initExperienceModal() {
    console.log("[Experience Modal] Initializing...");
    await ensureExperienceHtmlLoaded();
    bindExperienceEvents();
}

async function ensureExperienceHtmlLoaded() {
    const container = document.getElementById("pf-experience-modal-container");
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch("/app/user/profile/experience-modal/experience-modal.html");
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindExperienceEvents();
        }
    } catch (err) {
        console.error("[Experience Modal] Failed to load HTML:", err);
    }
}

function bindExperienceEvents() {
    const modal = document.getElementById("modal-experience");
    if (!modal) return;

    // Close button
    const closeBtn = document.getElementById("btn-close-experience");
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = "true";
        closeBtn.addEventListener("click", () => {
            closeExperienceModal();
        });
    }

    modal.addEventListener("click", (e) => {
        if (e.target === modal) {
            confirmDiscard(closeExperienceModal);
        }
    });

    // Checkbox toggle end date visibility
    const currentWorkCb = document.getElementById("exp-current-work");
    const endDateGroup = document.getElementById("exp-end-date-group");
    if (currentWorkCb && endDateGroup && !currentWorkCb.dataset.bound) {
        currentWorkCb.dataset.bound = "true";
        currentWorkCb.addEventListener("change", () => {
            endDateGroup.style.display = currentWorkCb.checked ? "none" : "grid";
        });
    }

    // Character counter for Highlights
    const highlightsInput = document.getElementById("exp-highlights-input");
    const counterText = document.getElementById("exp-counter");
    if (highlightsInput && counterText && !highlightsInput.dataset.bound) {
        highlightsInput.dataset.bound = "true";
        highlightsInput.addEventListener("input", () => {
            counterText.textContent = `${highlightsInput.value.length}/2,000`;
        });
    }

    // Skill add handlers
    const addSkillBtn = document.getElementById("btn-exp-add-skill");
    const skillRow = document.getElementById("exp-custom-skill-row");
    const confirmSkillBtn = document.getElementById("btn-exp-confirm-skill");
    const cancelSkillBtn = document.getElementById("btn-exp-cancel-skill");
    const skillInput = document.getElementById("exp-custom-skill-input");

    if (addSkillBtn && skillRow && !addSkillBtn.dataset.bound) {
        addSkillBtn.dataset.bound = "true";
        addSkillBtn.addEventListener("click", () => {
            skillRow.style.display = "flex";
            if (skillInput) skillInput.focus();
        });
    }

    if (confirmSkillBtn && skillInput && !confirmSkillBtn.dataset.bound) {
        confirmSkillBtn.dataset.bound = "true";
        confirmSkillBtn.addEventListener("click", () => {
            const val = skillInput.value.trim();
            if (val && !expSkills.includes(val)) {
                expSkills.push(val);
                renderExpSkills();
                skillInput.value = "";
                skillRow.style.display = "none";
            }
        });
    }

    if (cancelSkillBtn && skillRow && !cancelSkillBtn.dataset.bound) {
        cancelSkillBtn.dataset.bound = "true";
        cancelSkillBtn.addEventListener("click", () => {
            skillRow.style.display = "none";
        });
    }

    // Media add handlers (inline row with title input + upload button)
    const addMediaBtn = document.getElementById("btn-exp-add-media");
    const mediaRow = document.getElementById("exp-custom-media-row");
    const uploadFileBtn = document.getElementById("btn-exp-upload-file");
    const mediaFileInput = document.getElementById("exp-media-file-input");
    const mediaStatus = document.getElementById("exp-media-file-status");
    const confirmMediaBtn = document.getElementById("btn-exp-confirm-media");
    const cancelMediaBtn = document.getElementById("btn-exp-cancel-media");
    const mediaTitleInput = document.getElementById("exp-custom-media-title");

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
            selectedExpFile = file;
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
            if (!titleVal && !selectedExpFile) return;

            const mediaItem = {
                id: Date.now() + Math.random().toString(36).substr(2, 9),
                title: titleVal || (selectedExpFile ? selectedExpFile.name : "Untitled Media"),
                name: selectedExpFile ? selectedExpFile.name : (titleVal || "Link"),
                sizeStr: selectedExpFile ? formatBytes(selectedExpFile.size) : 'Media Item',
                type: selectedExpFile ? (selectedExpFile.type || getExtension(selectedExpFile.name)) : 'LINK',
                isImage: selectedExpFile ? selectedExpFile.type.startsWith("image/") : false,
                previewUrl: null
            };

            if (selectedExpFile && mediaItem.isImage) {
                const reader = new FileReader();
                reader.onload = (evt) => {
                    mediaItem.previewUrl = evt.target.result;
                    renderExpMedia();
                };
                reader.readAsDataURL(selectedExpFile);
            }

            expMediaFiles.push(mediaItem);
            renderExpMedia();

            // Reset inline form
            if (mediaTitleInput) mediaTitleInput.value = "";
            if (mediaStatus) mediaStatus.textContent = "No file chosen";
            if (mediaFileInput) mediaFileInput.value = "";
            selectedExpFile = null;
            if (mediaRow) mediaRow.style.display = "none";
        });
    }

    if (cancelMediaBtn && mediaRow && !cancelMediaBtn.dataset.bound) {
        cancelMediaBtn.dataset.bound = "true";
        cancelMediaBtn.addEventListener("click", () => {
            if (mediaTitleInput) mediaTitleInput.value = "";
            if (mediaStatus) mediaStatus.textContent = "No file chosen";
            if (mediaFileInput) mediaFileInput.value = "";
            selectedExpFile = null;
            mediaRow.style.display = "none";
        });
    }

    // Form Submit handler
    const form = document.getElementById("form-edit-experience");
    if (form && !form.dataset.bound) {
        form.dataset.bound = "true";
        form.addEventListener("submit", async (e) => {
            e.preventDefault();

            const titleInput = document.getElementById("exp-job-title");
            const titleErr = document.getElementById("exp-title-error");
            const titleVal = titleInput ? titleInput.value.trim() : "";

            const orgInput = document.getElementById("exp-organization");
            const orgErr = document.getElementById("exp-org-error");
            const orgVal = orgInput ? orgInput.value.trim() : "";

            let hasError = false;

            if (!titleVal) {
                if (titleInput) titleInput.classList.add("is-error");
                if (titleErr) titleErr.style.display = "flex";
                hasError = true;
            } else {
                if (titleInput) titleInput.classList.remove("is-error");
                if (titleErr) titleErr.style.display = "none";
            }

            if (!orgVal) {
                if (orgInput) orgInput.classList.add("is-error");
                if (orgErr) orgErr.style.display = "flex";
                hasError = true;
            } else {
                if (orgInput) orgInput.classList.remove("is-error");
                if (orgErr) orgErr.style.display = "none";
            }

            if (hasError) return;

            const location = document.getElementById("exp-location")?.value.trim() || "";
            const locationType = document.getElementById("exp-location-type")?.value || "";
            const empType = document.getElementById("exp-employment-type")?.value || "";
            const isCurrent = document.getElementById("exp-current-work")?.checked ?? true;
            const startMonth = document.getElementById("exp-start-month")?.value || "";
            const startYear = document.getElementById("exp-start-year")?.value || "";
            const endMonth = document.getElementById("exp-end-month")?.value || "";
            const endYear = document.getElementById("exp-end-year")?.value || "";
            const highlights = document.getElementById("exp-highlights-input")?.value.trim() || "";

            if (!isCurrent && startYear && endYear && parseInt(endYear, 10) < parseInt(startYear, 10)) {
                if (window.showProfileToast) {
                    window.showProfileToast("End year cannot be earlier than start year.", "error");
                }
                return;
            }

            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = "Saving...";
            }

            try {
                await profileApi.saveExperience({
                    title: titleVal,
                    companyName: orgVal,
                    employmentType: empType,
                    location: location,
                    locationType: locationType,
                    currentlyWorking: isCurrent,
                    startMonth: startMonth,
                    startYear: startYear ? parseInt(startYear, 10) : null,
                    endMonth: isCurrent ? null : endMonth,
                    endYear: isCurrent ? null : (endYear ? parseInt(endYear, 10) : null),
                    description: highlights,
                    skills: expSkills.join(', ')
                });

                if (window.refreshProfileData) {
                    await window.refreshProfileData();
                }
                if (window.showProfileToast) {
                    window.showProfileToast("Experience saved successfully!", "success");
                }
                closeExperienceModal();
            } catch (err) {
                console.error("[Experience Modal] Failed to save experience:", err);
                if (window.showProfileToast) {
                    window.showProfileToast(err.message || "Failed to save experience. Please try again.", "error");
                }
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.textContent = "Save";
                }
            }
        });
    }
}

function renderExpSkills() {
    const container = document.getElementById("exp-skills-container");
    if (!container) return;

    container.innerHTML = expSkills.map((s, idx) => `
        <span class="exp-pill">
            ${escapeHtml(s)}
            <button type="button" class="exp-pill-remove" data-index="${idx}">&times;</button>
        </span>
    `).join('');

    container.querySelectorAll(".exp-pill-remove").forEach(btn => {
        btn.addEventListener("click", () => {
            const idx = parseInt(btn.dataset.index, 10);
            if (!isNaN(idx)) {
                expSkills.splice(idx, 1);
                renderExpSkills();
            }
        });
    });
}

function renderExpMedia() {
    const container = document.getElementById("exp-media-container");
    if (!container) return;

    if (expMediaFiles.length === 0) {
        container.innerHTML = "";
        return;
    }

    container.innerHTML = expMediaFiles.map((m) => `
        <div class="exp-media-item">
            <div class="exp-media-left">
                ${m.isImage && m.previewUrl ? `
                    <img src="${m.previewUrl}" alt="${escapeHtml(m.title)}" class="exp-media-thumb" />
                ` : `
                    <div class="exp-media-icon-badge">
                        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                            <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                            <polyline points="14 2 14 8 20 8"></polyline>
                        </svg>
                    </div>
                `}
                <div class="exp-media-info">
                    <span class="exp-media-name" title="${escapeHtml(m.title)}">${escapeHtml(m.title)}</span>
                    <span class="exp-media-meta">${escapeHtml(m.sizeStr)} &bull; ${escapeHtml(m.type.toUpperCase())}</span>
                </div>
            </div>
            <button type="button" class="exp-media-remove" data-id="${m.id}" title="Remove file">&times;</button>
        </div>
    `).join('');

    const removeBtns = container.querySelectorAll(".exp-media-remove");
    removeBtns.forEach(btn => {
        btn.addEventListener("click", () => {
            const id = btn.dataset.id;
            expMediaFiles = expMediaFiles.filter(item => item.id !== id);
            renderExpMedia();
        });
    });
}

function appendExperienceToProfile(data) {
    const container = document.getElementById("pf-experience-container");
    if (!container) return;

    const expItem = document.createElement("div");
    expItem.className = "pf-exp-item";
    
    let subTitle = data.company;
    if (data.employmentType) {
        subTitle += ` · ${data.employmentType}`;
    }

    expItem.innerHTML = `
        <div class="pf-exp-logo blue-bg">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="7" width="20" height="14" rx="2" ry="2"/><path d="M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16"/></svg>
        </div>
        <div class="pf-exp-content">
            <h3 class="pf-exp-role">${escapeHtml(data.title)}</h3>
            <p class="pf-exp-company">${escapeHtml(subTitle)}</p>
            <p class="pf-exp-dates">${escapeHtml(data.dateRange)}</p>
            ${data.location ? `<p class="pf-exp-location">${escapeHtml(data.location)}</p>` : ''}
            ${data.highlights ? `<p class="pf-exp-desc" style="margin-top:6px;">${escapeHtml(data.highlights)}</p>` : ''}
            ${data.skills && data.skills.length > 0 ? `
                <div class="pf-exp-skills" style="margin-top:8px; display:flex; gap:6px; flex-wrap:wrap;">
                    ${data.skills.map(s => `<span class="pf-skill-tag" style="background:#F3F4F6; color:#374151; padding:2px 8px; border-radius:12px; font-size:12px;">${escapeHtml(s)}</span>`).join('')}
                </div>
            ` : ''}
        </div>
    `;

    // Add divider if items exist
    if (container.children.length > 0) {
        const divider = document.createElement("div");
        divider.className = "pf-divider";
        container.appendChild(divider);
    }

    container.appendChild(expItem);
}

export async function openExperienceModal() {
    await ensureExperienceHtmlLoaded();

    // Reset inputs
    const titleInput = document.getElementById("exp-job-title");
    const titleErr = document.getElementById("exp-title-error");
    if (titleInput) {
        titleInput.value = "";
        titleInput.classList.remove("is-error");
    }
    if (titleErr) titleErr.style.display = "none";

    const orgInput = document.getElementById("exp-organization");
    const orgErr = document.getElementById("exp-org-error");
    if (orgInput) {
        orgInput.value = "";
        orgInput.classList.remove("is-error");
    }
    if (orgErr) orgErr.style.display = "none";

    const locInput = document.getElementById("exp-location");
    if (locInput) locInput.value = "";

    const locTypeSelect = document.getElementById("exp-location-type");
    if (locTypeSelect) locTypeSelect.value = "";

    const empTypeSelect = document.getElementById("exp-employment-type");
    if (empTypeSelect) empTypeSelect.value = "";

    const sourceSelect = document.getElementById("exp-source");
    if (sourceSelect) sourceSelect.value = "";

    const currentCb = document.getElementById("exp-current-work");
    const endDateGroup = document.getElementById("exp-end-date-group");
    if (currentCb) {
        currentCb.checked = true;
        if (endDateGroup) endDateGroup.style.display = "none";
    }

    const highlightsInput = document.getElementById("exp-highlights-input");
    const counterText = document.getElementById("exp-counter");
    if (highlightsInput) {
        highlightsInput.value = "";
        if (counterText) counterText.textContent = "0/2,000";
    }

    const mediaTitleInput = document.getElementById("exp-custom-media-title");
    const mediaStatus = document.getElementById("exp-media-file-status");
    const mediaFileInput = document.getElementById("exp-media-file-input");
    const mediaRow = document.getElementById("exp-custom-media-row");

    if (mediaTitleInput) mediaTitleInput.value = "";
    if (mediaStatus) mediaStatus.textContent = "No file chosen";
    if (mediaFileInput) mediaFileInput.value = "";
    if (mediaRow) mediaRow.style.display = "none";
    selectedExpFile = null;

    expSkills = [];
    renderExpSkills();

    expMediaFiles = [];
    renderExpMedia();

    const modal = document.getElementById("modal-experience");
    if (modal) {
        modal.classList.add("active");
        modal.style.display = "flex";
    }
}

export function closeExperienceModal() {
    const modal = document.getElementById("modal-experience");
    if (modal) {
        modal.classList.remove("active");
        modal.style.display = "none";
    }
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
