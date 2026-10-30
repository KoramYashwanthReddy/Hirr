import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';

let isModalLoaded = false;
let certSkills = [];
let certMediaFiles = [];
let selectedCertFile = null;

export async function initCertificationModal() {
    console.log("[Certification Modal] Initializing...");
    await ensureCertificationHtmlLoaded();
    bindCertificationEvents();
}

async function ensureCertificationHtmlLoaded() {
    const container = document.getElementById("pf-certification-modal-container");
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch("/app/user/profile/certification-modal/certification-modal.html");
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindCertificationEvents();
        }
    } catch (err) {
        console.error("[Certification Modal] Failed to load HTML:", err);
    }
}

function bindCertificationEvents() {
    const modal = document.getElementById("modal-certification");
    if (!modal) return;

    const closeBtn = document.getElementById("btn-close-certification");
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = "true";
        closeBtn.addEventListener("click", () => {
            closeCertificationModal();
        });
    }

    modal.addEventListener("click", (e) => {
        if (e.target === modal) {
            confirmDiscard(closeCertificationModal);
        }
    });

    const credIdInput = document.getElementById("cert-cred-id");
    const credCounter = document.getElementById("cert-cred-counter");
    if (credIdInput && credCounter && !credIdInput.dataset.bound) {
        credIdInput.dataset.bound = "true";
        credIdInput.addEventListener("input", () => {
            credCounter.textContent = `${credIdInput.value.length}/50`;
        });
    }

    // Skill add handlers
    const addSkillBtn = document.getElementById("btn-cert-add-skill");
    const skillRow = document.getElementById("cert-custom-skill-row");
    const confirmSkillBtn = document.getElementById("btn-cert-confirm-skill");
    const cancelSkillBtn = document.getElementById("btn-cert-cancel-skill");
    const skillInput = document.getElementById("cert-custom-skill-input");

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
            const skillName = skillInput.value.trim();
            if (skillName && !certSkills.includes(skillName)) {
                certSkills.push(skillName);
                renderCertSkills();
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
    const addMediaBtn = document.getElementById("btn-cert-add-media");
    const mediaRow = document.getElementById("cert-custom-media-row");
    const uploadFileBtn = document.getElementById("btn-cert-upload-file");
    const mediaFileInput = document.getElementById("cert-media-file-input");
    const mediaStatus = document.getElementById("cert-media-file-status");
    const confirmMediaBtn = document.getElementById("btn-cert-confirm-media");
    const cancelMediaBtn = document.getElementById("btn-cert-cancel-media");
    const mediaTitleInput = document.getElementById("cert-custom-media-title");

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
            selectedCertFile = file;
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
            if (!titleVal && !selectedCertFile) return;

            const mediaItem = {
                id: Date.now() + Math.random().toString(36).substr(2, 9),
                title: titleVal || (selectedCertFile ? selectedCertFile.name : "Untitled Media"),
                name: selectedCertFile ? selectedCertFile.name : (titleVal || "Link"),
                sizeStr: selectedCertFile ? formatBytes(selectedCertFile.size) : 'Media Item',
                type: selectedCertFile ? (selectedCertFile.type || getExtension(selectedCertFile.name)) : 'LINK',
                isImage: selectedCertFile ? selectedCertFile.type.startsWith("image/") : false,
                previewUrl: null
            };

            if (selectedCertFile && mediaItem.isImage) {
                const reader = new FileReader();
                reader.onload = (evt) => {
                    mediaItem.previewUrl = evt.target.result;
                    renderCertMedia();
                };
                reader.readAsDataURL(selectedCertFile);
            }

            certMediaFiles.push(mediaItem);
            renderCertMedia();

            // Reset inline form
            if (mediaTitleInput) mediaTitleInput.value = "";
            if (mediaStatus) mediaStatus.textContent = "No file chosen";
            if (mediaFileInput) mediaFileInput.value = "";
            selectedCertFile = null;
            if (mediaRow) mediaRow.style.display = "none";
        });
    }

    if (cancelMediaBtn && mediaRow && !cancelMediaBtn.dataset.bound) {
        cancelMediaBtn.dataset.bound = "true";
        cancelMediaBtn.addEventListener("click", () => {
            if (mediaTitleInput) mediaTitleInput.value = "";
            if (mediaStatus) mediaStatus.textContent = "No file chosen";
            if (mediaFileInput) mediaFileInput.value = "";
            selectedCertFile = null;
            mediaRow.style.display = "none";
        });
    }

    // Form Submit
    const form = document.getElementById("form-edit-certification");
    if (form && !form.dataset.bound) {
        form.dataset.bound = "true";
        form.addEventListener("submit", async (e) => {
            e.preventDefault();

            const nameInput = document.getElementById("cert-name");
            const nameErr = document.getElementById("cert-name-error");
            const nameVal = nameInput ? nameInput.value.trim() : "";

            const orgInput = document.getElementById("cert-org");
            const orgErr = document.getElementById("cert-org-error");
            const orgVal = orgInput ? orgInput.value.trim() : "";

            let hasError = false;

            if (!nameVal) {
                if (nameInput) nameInput.classList.add("is-error");
                if (nameErr) nameErr.style.display = "flex";
                hasError = true;
            } else {
                if (nameInput) nameInput.classList.remove("is-error");
                if (nameErr) nameErr.style.display = "none";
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

            const issueMonth = document.getElementById("cert-issue-month")?.value || "";
            const issueYear = document.getElementById("cert-issue-year")?.value || "";
            const expMonth = document.getElementById("cert-exp-month")?.value || "";
            const expYear = document.getElementById("cert-exp-year")?.value || "";
            const credId = document.getElementById("cert-cred-id")?.value.trim() || "";
            const credUrl = document.getElementById("cert-cred-url")?.value.trim() || "";

            if (issueYear && expYear && parseInt(expYear, 10) < parseInt(issueYear, 10)) {
                if (window.showProfileToast) {
                    window.showProfileToast("Expiration year cannot be earlier than issue year.", "error");
                }
                return;
            }

            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = "Saving...";
            }

            try {
                await profileApi.saveCertification({
                    name: nameVal,
                    issuingOrganization: orgVal,
                    issueMonth: issueMonth,
                    issueYear: issueYear ? parseInt(issueYear, 10) : null,
                    expirationMonth: expMonth,
                    expirationYear: expYear ? parseInt(expYear, 10) : null,
                    credentialId: credId,
                    credentialUrl: credUrl
                });

                if (window.refreshProfileData) {
                    await window.refreshProfileData();
                }
                if (window.showProfileToast) {
                    window.showProfileToast("Certification saved successfully!", "success");
                }
                closeCertificationModal();
            } catch (err) {
                console.error("[Certification Modal] Failed to save certification:", err);
                if (window.showProfileToast) {
                    window.showProfileToast(err.message || "Failed to save certification. Please try again.", "error");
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

function renderCertSkills() {
    const container = document.getElementById("cert-skills-container");
    if (!container) return;

    container.innerHTML = certSkills.map((s, idx) => `
        <span class="cert-skill-pill">
            ${escapeHtml(s)}
            <button type="button" class="cert-skill-remove" data-index="${idx}">&times;</button>
        </span>
    `).join('');

    const removeBtns = container.querySelectorAll(".cert-skill-remove");
    removeBtns.forEach(btn => {
        btn.addEventListener("click", () => {
            const idx = parseInt(btn.dataset.index, 10);
            if (!isNaN(idx)) {
                certSkills.splice(idx, 1);
                renderCertSkills();
            }
        });
    });
}

function renderCertMedia() {
    const container = document.getElementById("cert-media-container");
    if (!container) return;

    if (certMediaFiles.length === 0) {
        container.innerHTML = "";
        return;
    }

    container.innerHTML = certMediaFiles.map((m) => `
        <div class="cert-media-item">
            <div class="cert-media-left">
                ${m.isImage && m.previewUrl ? `
                    <img src="${m.previewUrl}" alt="${escapeHtml(m.title)}" class="cert-media-thumb" />
                ` : `
                    <div class="cert-media-icon-badge">
                        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                            <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                            <polyline points="14 2 14 8 20 8"></polyline>
                        </svg>
                    </div>
                `}
                <div class="cert-media-info">
                    <span class="cert-media-name" title="${escapeHtml(m.title)}">${escapeHtml(m.title)}</span>
                    <span class="cert-media-meta">${escapeHtml(m.sizeStr)} &bull; ${escapeHtml(m.type.toUpperCase())}</span>
                </div>
            </div>
            <button type="button" class="cert-media-remove" data-id="${m.id}" title="Remove file">&times;</button>
        </div>
    `).join('');

    const removeBtns = container.querySelectorAll(".cert-media-remove");
    removeBtns.forEach(btn => {
        btn.addEventListener("click", () => {
            const id = btn.dataset.id;
            certMediaFiles = certMediaFiles.filter(item => item.id !== id);
            renderCertMedia();
        });
    });
}

function appendCertificationToProfile(data) {
    const container = document.getElementById("pf-certs-container");
    if (!container) return;

    const certItem = document.createElement("div");
    certItem.className = "pf-cert-item";
    certItem.innerHTML = `
        <div class="pf-cert-logo blue-bg">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
        </div>
        <div class="pf-cert-content">
            <h3 class="pf-cert-title">${escapeHtml(data.title)}</h3>
            <p class="pf-cert-issuer">${escapeHtml(data.issuer)}</p>
            ${data.credId ? `<p class="pf-cert-id">${escapeHtml(data.credId)}</p>` : ''}
            ${data.credUrl ? `<a href="${escapeHtml(data.credUrl)}" target="_blank" class="pf-cert-link">Show credential ↗</a>` : ''}
        </div>
    `;

    // Add divider if existing items exist
    if (container.children.length > 0) {
        const divider = document.createElement("div");
        divider.className = "pf-divider";
        container.appendChild(divider);
    }

    container.appendChild(certItem);
}

export async function openCertificationModal() {
    await ensureCertificationHtmlLoaded();

    // Clear inputs
    const nameInput = document.getElementById("cert-name");
    const nameErr = document.getElementById("cert-name-error");
    if (nameInput) {
        nameInput.value = "";
        nameInput.classList.remove("is-error");
    }
    if (nameErr) nameErr.style.display = "none";

    const orgInput = document.getElementById("cert-org");
    const orgErr = document.getElementById("cert-org-error");
    if (orgInput) {
        orgInput.value = "";
        orgInput.classList.remove("is-error");
    }
    if (orgErr) orgErr.style.display = "none";

    const credIdInput = document.getElementById("cert-cred-id");
    const credCounter = document.getElementById("cert-cred-counter");
    if (credIdInput) {
        credIdInput.value = "";
        if (credCounter) credCounter.textContent = "0/50";
    }

    const credUrlInput = document.getElementById("cert-cred-url");
    if (credUrlInput) credUrlInput.value = "";

    const mediaTitleInput = document.getElementById("cert-custom-media-title");
    const mediaStatus = document.getElementById("cert-media-file-status");
    const mediaFileInput = document.getElementById("cert-media-file-input");
    const mediaRow = document.getElementById("cert-custom-media-row");

    if (mediaTitleInput) mediaTitleInput.value = "";
    if (mediaStatus) mediaStatus.textContent = "No file chosen";
    if (mediaFileInput) mediaFileInput.value = "";
    if (mediaRow) mediaRow.style.display = "none";
    selectedCertFile = null;

    certSkills = [];
    renderCertSkills();

    certMediaFiles = [];
    renderCertMedia();

    const modal = document.getElementById("modal-certification");
    if (modal) {
        modal.classList.add("active");
        modal.style.display = "flex";
    }
}

export function closeCertificationModal() {
    const modal = document.getElementById("modal-certification");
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
