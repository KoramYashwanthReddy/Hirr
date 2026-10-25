/**
 * Project Modal Controller
 * File: src/main/resources/static/app/user/profile/project-modal/project-modal.js
 */

import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';

let isModalLoaded = false;
let prjSkills = [];
let prjContributors = [];
let prjMediaFiles = [];
let selectedPrjFile = null;

export async function initProjectModal() {
    console.log("[Project Modal] Initializing...");
    await ensureProjectHtmlLoaded();
    bindProjectEvents();
}

async function ensureProjectHtmlLoaded() {
    const container = document.getElementById("pf-project-modal-container");
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch("/app/user/profile/project-modal/project-modal.html");
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindProjectEvents();
        }
    } catch (err) {
        console.error("[Project Modal] Failed to load HTML:", err);
    }
}

function bindProjectEvents() {
    const modal = document.getElementById("modal-project");
    if (!modal) return;

    const closeBtn = document.getElementById("btn-close-project");
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = "true";
        closeBtn.addEventListener("click", () => {
            closeProjectModal();
        });
    }

    modal.addEventListener("click", (e) => {
        if (e.target === modal) {
            confirmDiscard(closeProjectModal);
        }
    });

    // Counter handlers
    const nameInput = document.getElementById("prj-name");
    const nameCounter = document.getElementById("prj-name-counter");
    if (nameInput && nameCounter && !nameInput.dataset.bound) {
        nameInput.dataset.bound = "true";
        nameInput.addEventListener("input", () => {
            nameCounter.textContent = `${nameInput.value.length}/255`;
        });
    }

    const descInput = document.getElementById("prj-desc");
    const descCounter = document.getElementById("prj-desc-counter");
    if (descInput && descCounter && !descInput.dataset.bound) {
        descInput.dataset.bound = "true";
        descInput.addEventListener("input", () => {
            descCounter.textContent = `${descInput.value.length.toLocaleString()}/2,000`;
        });
    }

    // Checkbox toggle end date
    const currentCheck = document.getElementById("prj-current-check");
    const endDateGroup = document.getElementById("prj-end-date-group");
    if (currentCheck && endDateGroup && !currentCheck.dataset.bound) {
        currentCheck.dataset.bound = "true";
        currentCheck.addEventListener("change", () => {
            endDateGroup.style.opacity = currentCheck.checked ? "0.4" : "1";
            endDateGroup.style.pointerEvents = currentCheck.checked ? "none" : "auto";
        });
    }

    // Skill add handlers
    const addSkillBtn = document.getElementById("btn-prj-add-skill");
    const skillRow = document.getElementById("prj-custom-skill-row");
    const confirmSkillBtn = document.getElementById("btn-prj-confirm-skill");
    const cancelSkillBtn = document.getElementById("btn-prj-cancel-skill");
    const skillInput = document.getElementById("prj-custom-skill-input");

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
            if (val && !prjSkills.includes(val)) {
                prjSkills.push(val);
                renderPrjSkills();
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

    // Contributor add handlers
    const addContribBtn = document.getElementById("btn-prj-add-contributor");
    const contribRow = document.getElementById("prj-custom-contrib-row");
    const confirmContribBtn = document.getElementById("btn-prj-confirm-contrib");
    const cancelContribBtn = document.getElementById("btn-prj-cancel-contrib");
    const contribInput = document.getElementById("prj-custom-contrib-input");

    if (addContribBtn && contribRow && !addContribBtn.dataset.bound) {
        addContribBtn.dataset.bound = "true";
        addContribBtn.addEventListener("click", () => {
            contribRow.style.display = "flex";
            if (contribInput) contribInput.focus();
        });
    }

    if (confirmContribBtn && contribInput && !confirmContribBtn.dataset.bound) {
        confirmContribBtn.dataset.bound = "true";
        confirmContribBtn.addEventListener("click", () => {
            const val = contribInput.value.trim();
            if (val && !prjContributors.includes(val)) {
                prjContributors.push(val);
                renderPrjContributors();
                contribInput.value = "";
                contribRow.style.display = "none";
            }
        });
    }

    if (cancelContribBtn && contribRow && !cancelContribBtn.dataset.bound) {
        cancelContribBtn.dataset.bound = "true";
        cancelContribBtn.addEventListener("click", () => {
            contribRow.style.display = "none";
        });
    }

    // Media add handlers (inline row with title input + upload button)
    const addMediaBtn = document.getElementById("btn-prj-add-media");
    const mediaRow = document.getElementById("prj-custom-media-row");
    const uploadFileBtn = document.getElementById("btn-prj-upload-file");
    const mediaFileInput = document.getElementById("prj-media-file-input");
    const mediaStatus = document.getElementById("prj-media-file-status");
    const confirmMediaBtn = document.getElementById("btn-prj-confirm-media");
    const cancelMediaBtn = document.getElementById("btn-prj-cancel-media");
    const mediaTitleInput = document.getElementById("prj-custom-media-title");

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
            selectedPrjFile = file;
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
            if (!titleVal && !selectedPrjFile) return;

            const mediaItem = {
                id: Date.now() + Math.random().toString(36).substr(2, 9),
                title: titleVal || (selectedPrjFile ? selectedPrjFile.name : "Untitled Media"),
                name: selectedPrjFile ? selectedPrjFile.name : (titleVal || "Link"),
                sizeStr: selectedPrjFile ? formatBytes(selectedPrjFile.size) : 'Media Item',
                type: selectedPrjFile ? (selectedPrjFile.type || getExtension(selectedPrjFile.name)) : 'LINK',
                isImage: selectedPrjFile ? selectedPrjFile.type.startsWith("image/") : false,
                previewUrl: null
            };

            if (selectedPrjFile && mediaItem.isImage) {
                const reader = new FileReader();
                reader.onload = (evt) => {
                    mediaItem.previewUrl = evt.target.result;
                    renderPrjMedia();
                };
                reader.readAsDataURL(selectedPrjFile);
            }

            prjMediaFiles.push(mediaItem);
            renderPrjMedia();

            // Reset inline form
            if (mediaTitleInput) mediaTitleInput.value = "";
            if (mediaStatus) mediaStatus.textContent = "No file chosen";
            if (mediaFileInput) mediaFileInput.value = "";
            selectedPrjFile = null;
            if (mediaRow) mediaRow.style.display = "none";
        });
    }

    if (cancelMediaBtn && mediaRow && !cancelMediaBtn.dataset.bound) {
        cancelMediaBtn.dataset.bound = "true";
        cancelMediaBtn.addEventListener("click", () => {
            if (mediaTitleInput) mediaTitleInput.value = "";
            if (mediaStatus) mediaStatus.textContent = "No file chosen";
            if (mediaFileInput) mediaFileInput.value = "";
            selectedPrjFile = null;
            mediaRow.style.display = "none";
        });
    }

    // Form Submit
    const form = document.getElementById("form-edit-project");
    if (form && !form.dataset.bound) {
        form.dataset.bound = "true";
        form.addEventListener("submit", async (e) => {
            e.preventDefault();

            const nameInput = document.getElementById("prj-name");
            const nameErr = document.getElementById("prj-name-error");
            const nameVal = nameInput ? nameInput.value.trim() : "";

            if (!nameVal) {
                if (nameInput) nameInput.classList.add("is-error");
                if (nameErr) nameErr.style.display = "flex";
                return;
            } else {
                if (nameInput) nameInput.classList.remove("is-error");
                if (nameErr) nameErr.style.display = "none";
            }

            const currentlyWorking = document.getElementById("prj-current-check")?.checked ?? false;
            const startMonth = document.getElementById("prj-start-month")?.value || "";
            const startYear = document.getElementById("prj-start-year")?.value || "";
            const endMonth = document.getElementById("prj-end-month")?.value || "";
            const endYear = document.getElementById("prj-end-year")?.value || "";
            const associatedWith = document.getElementById("prj-associated")?.value || "";
            const projectUrl = document.getElementById("prj-url")?.value.trim() || "";
            const description = document.getElementById("prj-desc")?.value.trim() || "";

            if (!currentlyWorking && startYear && endYear && parseInt(endYear, 10) < parseInt(startYear, 10)) {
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
                await profileApi.saveProject({
                    name: nameVal,
                    currentlyWorking: currentlyWorking,
                    startMonth: startMonth,
                    startYear: startYear ? parseInt(startYear, 10) : null,
                    endMonth: currentlyWorking ? null : endMonth,
                    endYear: currentlyWorking ? null : (endYear ? parseInt(endYear, 10) : null),
                    associatedWith: associatedWith,
                    projectUrl: projectUrl,
                    description: description,
                    skills: prjSkills.join(', ')
                });

                if (window.refreshProfileData) {
                    await window.refreshProfileData();
                }
                if (window.showProfileToast) {
                    window.showProfileToast("Project saved successfully!", "success");
                }
                closeProjectModal();
            } catch (err) {
                console.error("[Project Modal] Failed to save project:", err);
                if (window.showProfileToast) {
                    window.showProfileToast(err.message || "Failed to save project. Please try again.", "error");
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

function renderPrjSkills() {
    const container = document.getElementById("prj-skills-container");
    if (!container) return;

    container.innerHTML = prjSkills.map((s, idx) => `
        <span class="prj-pill-item">
            ${escapeHtml(s)}
            <button type="button" class="prj-pill-remove" data-index="${idx}">&times;</button>
        </span>
    `).join('');

    const removeBtns = container.querySelectorAll(".prj-pill-remove");
    removeBtns.forEach(btn => {
        btn.addEventListener("click", () => {
            const idx = parseInt(btn.dataset.index, 10);
            if (!isNaN(idx)) {
                prjSkills.splice(idx, 1);
                renderPrjSkills();
            }
        });
    });
}

function renderPrjContributors() {
    const container = document.getElementById("prj-contributors-container");
    if (!container) return;

    container.innerHTML = prjContributors.map((c, idx) => `
        <span class="prj-pill-item">
            ${escapeHtml(c)}
            <button type="button" class="prj-pill-remove" data-index="${idx}">&times;</button>
        </span>
    `).join('');

    const removeBtns = container.querySelectorAll(".prj-pill-remove");
    removeBtns.forEach(btn => {
        btn.addEventListener("click", () => {
            const idx = parseInt(btn.dataset.index, 10);
            if (!isNaN(idx)) {
                prjContributors.splice(idx, 1);
                renderPrjContributors();
            }
        });
    });
}

function renderPrjMedia() {
    const container = document.getElementById("prj-media-container");
    if (!container) return;

    if (prjMediaFiles.length === 0) {
        container.innerHTML = "";
        return;
    }

    container.innerHTML = prjMediaFiles.map((m) => `
        <div class="prj-media-item">
            <div class="prj-media-left">
                ${m.isImage && m.previewUrl ? `
                    <img src="${m.previewUrl}" alt="${escapeHtml(m.title)}" class="prj-media-thumb" />
                ` : `
                    <div class="prj-media-icon-badge">
                        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                            <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                            <polyline points="14 2 14 8 20 8"></polyline>
                        </svg>
                    </div>
                `}
                <div class="prj-media-info">
                    <span class="prj-media-name" title="${escapeHtml(m.title)}">${escapeHtml(m.title)}</span>
                    <span class="prj-media-meta">${escapeHtml(m.sizeStr)} &bull; ${escapeHtml(m.type.toUpperCase())}</span>
                </div>
            </div>
            <button type="button" class="prj-media-remove" data-id="${m.id}" title="Remove file">&times;</button>
        </div>
    `).join('');

    const removeBtns = container.querySelectorAll(".prj-media-remove");
    removeBtns.forEach(btn => {
        btn.addEventListener("click", () => {
            const id = btn.dataset.id;
            prjMediaFiles = prjMediaFiles.filter(item => item.id !== id);
            renderPrjMedia();
        });
    });
}

export async function openProjectModal() {
    await ensureProjectHtmlLoaded();

    // Clear inputs
    const nameInput = document.getElementById("prj-name");
    const nameErr = document.getElementById("prj-name-error");
    const nameCounter = document.getElementById("prj-name-counter");
    if (nameInput) {
        nameInput.value = "";
        nameInput.classList.remove("is-error");
        if (nameCounter) nameCounter.textContent = "0/255";
    }
    if (nameErr) nameErr.style.display = "none";

    const descInput = document.getElementById("prj-desc");
    const descCounter = document.getElementById("prj-desc-counter");
    if (descInput) {
        descInput.value = "";
        if (descCounter) descCounter.textContent = "0/2,000";
    }

    const currentCheck = document.getElementById("prj-current-check");
    if (currentCheck) {
        currentCheck.checked = false;
        const endDateGroup = document.getElementById("prj-end-date-group");
        if (endDateGroup) {
            endDateGroup.style.opacity = "1";
            endDateGroup.style.pointerEvents = "auto";
        }
    }

    const mediaTitleInput = document.getElementById("prj-custom-media-title");
    const mediaStatus = document.getElementById("prj-media-file-status");
    const mediaFileInput = document.getElementById("prj-media-file-input");
    const mediaRow = document.getElementById("prj-custom-media-row");

    if (mediaTitleInput) mediaTitleInput.value = "";
    if (mediaStatus) mediaStatus.textContent = "No file chosen";
    if (mediaFileInput) mediaFileInput.value = "";
    if (mediaRow) mediaRow.style.display = "none";
    selectedPrjFile = null;

    prjSkills = [];
    prjContributors = [];
    prjMediaFiles = [];
    renderPrjSkills();
    renderPrjContributors();
    renderPrjMedia();

    const modal = document.getElementById("modal-project");
    if (modal) {
        modal.classList.add("active");
        modal.style.display = "flex";
    }
}

export function closeProjectModal() {
    const modal = document.getElementById("modal-project");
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
