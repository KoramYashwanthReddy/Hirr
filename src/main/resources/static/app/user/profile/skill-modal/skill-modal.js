/**
 * Skill Modal Controller
 * File: src/main/resources/static/app/user/profile/skill-modal/skill-modal.js
 */

import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';

let isModalLoaded = false;
let selectedSkills = [];

export async function initSkillModal() {
    console.log("[Skill Modal] Initializing...");
    await ensureSkillHtmlLoaded();
    bindSkillEvents();
}

async function ensureSkillHtmlLoaded() {
    const container = document.getElementById("pf-skill-modal-container");
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch("/app/user/profile/skill-modal/skill-modal.html");
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindSkillEvents();
        }
    } catch (err) {
        console.error("[Skill Modal] Failed to load HTML:", err);
    }
}

function bindSkillEvents() {
    const modal = document.getElementById("modal-skill");
    if (!modal) return;

    const closeBtn = document.getElementById("btn-close-skill");
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = "true";
        closeBtn.addEventListener("click", () => {
            closeSkillModal();
        });
    }

    modal.addEventListener("click", (e) => {
        if (e.target === modal) {
            confirmDiscard(closeSkillModal);
        }
    });

    const closeSuggestedBtn = document.getElementById("btn-close-sk-suggested");
    const suggestedBox = document.getElementById("sk-suggested-box");
    if (closeSuggestedBtn && suggestedBox && !closeSuggestedBtn.dataset.bound) {
        closeSuggestedBtn.dataset.bound = "true";
        closeSuggestedBtn.addEventListener("click", () => {
            suggestedBox.style.display = "none";
        });
    }

    // Suggested Chips Click Handler
    const suggestedChips = document.querySelectorAll("#sk-suggested-chips .sk-chip-btn");
    suggestedChips.forEach(chip => {
        if (!chip.dataset.bound) {
            chip.dataset.bound = "true";
            chip.addEventListener("click", () => {
                const skillName = chip.dataset.skill;
                if (skillName && !selectedSkills.includes(skillName)) {
                    selectedSkills.push(skillName);
                    renderSelectedSkills();
                    chip.style.opacity = "0.4";
                    chip.disabled = true;
                }
            });
        }
    });

    // Custom Input Enter Key Handler
    const input = document.getElementById("sk-name-input");
    if (input && !input.dataset.bound) {
        input.dataset.bound = "true";
        input.addEventListener("keydown", (e) => {
            if (e.key === "Enter") {
                e.preventDefault();
                const val = input.value.trim();
                if (val && !selectedSkills.includes(val)) {
                    selectedSkills.push(val);
                    renderSelectedSkills();
                    input.value = "";
                }
            }
        });
    }

    // Form Submit Handler
    const form = document.getElementById("form-edit-skill");
    if (form && !form.dataset.bound) {
        form.dataset.bound = "true";
        form.addEventListener("submit", async (e) => {
            e.preventDefault();

            const inputVal = document.getElementById("sk-name-input")?.value.trim() || "";
            if (inputVal && !selectedSkills.includes(inputVal)) {
                selectedSkills.push(inputVal);
            }

            const inputErr = document.getElementById("sk-name-error");
            if (selectedSkills.length === 0) {
                if (inputErr) inputErr.style.display = "flex";
                return;
            } else {
                if (inputErr) inputErr.style.display = "none";
            }

            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = "Saving...";
            }

            try {
                for (const sk of selectedSkills) {
                    await profileApi.saveSkill({ skillName: sk, category: 'Technical', proficiency: 5 }).catch(() => {});
                }
                if (typeof window.onSkillsSaved === 'function') {
                    window.onSkillsSaved(selectedSkills, editingSkillTarget);
                }
                if (window.refreshProfileData) {
                    await window.refreshProfileData();
                }
                if (window.showProfileToast) {
                    window.showProfileToast("Skills saved successfully!", "success");
                }
                closeSkillModal();
            } catch (err) {
                console.error("[Skill Modal] Failed to save skills:", err);
                if (window.showProfileToast) {
                    window.showProfileToast(err.message || "Failed to save skills. Please try again.", "error");
                }
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.textContent = "Save";
                }
            }
        });
    }

    // Show all skills button handler - Navigates to dedicated Skills Details page
    const showAllBtn = document.getElementById("btn-show-all-skills");
    if (showAllBtn && !showAllBtn.dataset.bound) {
        showAllBtn.dataset.bound = "true";
        showAllBtn.addEventListener("click", (e) => {
            e.preventDefault();
            window.location.href = "/app/user/profile/skills/skills.html";
        });
    }

    // Delegate click on btn-show-all-skills in case template renders dynamically later
    if (!document.body?.dataset?.skillDelegateBound) {
        if (document.body) document.body.dataset.skillDelegateBound = "true";
        document.addEventListener("click", (e) => {
            const target = e.target && (e.target.id === "btn-show-all-skills" ? e.target : e.target.closest("#btn-show-all-skills"));
            if (target) {
                e.preventDefault();
                window.location.href = "/app/user/profile/skills/skills.html";
            }
        });
    }
}

function renderSelectedSkills() {
    const container = document.getElementById("sk-selected-container");
    if (!container) return;

    container.innerHTML = selectedSkills.map((s, idx) => `
        <span class="sk-selected-pill">
            ${escapeHtml(s)}
            <button type="button" class="sk-selected-pill-remove" data-index="${idx}">&times;</button>
        </span>
    `).join('');

    const removeBtns = container.querySelectorAll(".sk-selected-pill-remove");
    removeBtns.forEach(btn => {
        btn.addEventListener("click", () => {
            const idx = parseInt(btn.dataset.index, 10);
            if (!isNaN(idx)) {
                selectedSkills.splice(idx, 1);
                renderSelectedSkills();
            }
        });
    });
}

function appendSkillsToProfile(skills) {
    const container = document.getElementById("pf-skills-container");
    if (!container) return;

    skills.forEach(skillName => {
        const box = document.createElement("div");
        box.className = "pf-skill-box";
        box.innerHTML = `
            <div class="pf-skill-info">
                <h3 class="pf-skill-name">${escapeHtml(skillName)}</h3>
                <div class="pf-skill-tags">
                    <span class="pf-badge-pill green">✓ Verified Skill</span>
                </div>
            </div>
        `;
        container.appendChild(box);
    });
}

let editingSkillTarget = null;

function bindDeleteSkillEvent() {
    const deleteBtn = document.getElementById("btn-delete-skill");
    if (deleteBtn && !deleteBtn.dataset.bound) {
        deleteBtn.dataset.bound = "true";
        deleteBtn.addEventListener("click", async () => {
            if (!editingSkillTarget) return;
            const skillName = typeof editingSkillTarget === 'object' ? (editingSkillTarget.name || editingSkillTarget.skillName) : editingSkillTarget;
            
            try {
                if (editingSkillTarget.id) {
                    await profileApi.deleteSkill(editingSkillTarget.id).catch(() => {});
                }
            } catch (e) {}

            if (typeof window.onSkillDeleted === 'function') {
                window.onSkillDeleted(skillName, editingSkillTarget);
            }

            if (window.showProfileToast) {
                window.showProfileToast(`Skill "${skillName}" deleted`, "success");
            }
            closeSkillModal();
        });
    }
}

export async function openSkillModal(editingSkill = null) {
    await ensureSkillHtmlLoaded();

    editingSkillTarget = editingSkill;

    const modalTitle = document.querySelector("#modal-skill .sk-modal-title");
    const input = document.getElementById("sk-name-input");
    const inputErr = document.getElementById("sk-name-error");
    const deleteBtn = document.getElementById("btn-delete-skill");

    bindDeleteSkillEvent();

    if (input) {
        input.value = "";
        input.classList.remove("is-error");
    }
    if (inputErr) inputErr.style.display = "none";

    selectedSkills = [];

    if (editingSkill) {
        if (modalTitle) modalTitle.textContent = "Edit skill";
        if (deleteBtn) deleteBtn.style.display = "block";
        const initialVal = typeof editingSkill === 'object' ? (editingSkill.skillName || editingSkill.name || '') : editingSkill;
        if (initialVal) {
            selectedSkills.push(initialVal);
        }
    } else {
        if (modalTitle) modalTitle.textContent = "Add skill";
        if (deleteBtn) deleteBtn.style.display = "none";
    }

    renderSelectedSkills();

    const modal = document.getElementById("modal-skill");
    if (modal) {
        modal.classList.add("active");
        modal.style.display = "flex";
    }
}

export function closeSkillModal() {
    const modal = document.getElementById("modal-skill");
    editingSkillTarget = null;
    if (modal) {
        modal.classList.remove("active");
        modal.style.display = "none";
    }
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
