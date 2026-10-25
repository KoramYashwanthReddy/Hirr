/**
 * About Modal Controller
 * File: src/main/resources/static/app/user/profile/about-modal/about-modal.js
 */

import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';

let isModalLoaded = false;
let selectedSkills = ["System Design", "Distributed Systems", "Cloud Native Architecture", "React", "Go", "Micro-frontends"];

export async function initAboutModal() {
    console.log("[About Modal] Initializing...");
    await ensureAboutHtmlLoaded();
    bindAboutEvents();
}

async function ensureAboutHtmlLoaded() {
    const container = document.getElementById("pf-about-modal-container");
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch("/app/user/profile/about-modal/about-modal.html");
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindAboutEvents();
        }
    } catch (err) {
        console.error("[About Modal] Failed to load HTML:", err);
    }
}

function bindAboutEvents() {
    const modal = document.getElementById("modal-about");
    if (!modal) return;

    const closeBtn = document.getElementById("btn-close-about");
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = "true";
        closeBtn.addEventListener("click", () => {
            closeAboutModal();
        });
    }

    modal.addEventListener("click", (e) => {
        if (e.target === modal) {
            confirmDiscard(closeAboutModal);
        }
    });

    const summaryInput = document.getElementById("ab-summary-input");
    const counter = document.getElementById("ab-counter");
    if (summaryInput && counter && !summaryInput.dataset.bound) {
        summaryInput.dataset.bound = "true";
        summaryInput.addEventListener("input", () => {
            const count = summaryInput.value.length;
            counter.textContent = `${count.toLocaleString()}/2,600`;
        });
    }

    const closeSuggestedBtn = document.getElementById("btn-close-suggested");
    const suggestedBox = document.getElementById("ab-suggested-box");
    if (closeSuggestedBtn && suggestedBox && !closeSuggestedBtn.dataset.bound) {
        closeSuggestedBtn.dataset.bound = "true";
        closeSuggestedBtn.addEventListener("click", () => {
            suggestedBox.style.display = "none";
        });
    }

    // Suggested Chips click listener
    const suggestedChips = document.querySelectorAll("#ab-suggested-chips .ab-chip-btn");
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

    // Custom Add Skill toggle
    const addSkillBtn = document.getElementById("btn-ab-add-skill");
    const customRow = document.getElementById("ab-custom-skill-row");
    const confirmAddBtn = document.getElementById("btn-ab-confirm-add-skill");
    const cancelAddBtn = document.getElementById("btn-ab-cancel-add-skill");
    const customInput = document.getElementById("ab-custom-skill-input");

    if (addSkillBtn && customRow && !addSkillBtn.dataset.bound) {
        addSkillBtn.dataset.bound = "true";
        addSkillBtn.addEventListener("click", () => {
            customRow.style.display = "flex";
            if (customInput) customInput.focus();
        });
    }

    if (confirmAddBtn && customInput && !confirmAddBtn.dataset.bound) {
        confirmAddBtn.dataset.bound = "true";
        confirmAddBtn.addEventListener("click", () => {
            const skillName = customInput.value.trim();
            if (skillName && !selectedSkills.includes(skillName)) {
                selectedSkills.push(skillName);
                renderSelectedSkills();
                customInput.value = "";
                customRow.style.display = "none";
            }
        });
    }

    if (cancelAddBtn && customRow && !cancelAddBtn.dataset.bound) {
        cancelAddBtn.dataset.bound = "true";
        cancelAddBtn.addEventListener("click", () => {
            customRow.style.display = "none";
        });
    }

    // Form Submit
    const form = document.getElementById("form-edit-about");
    if (form && !form.dataset.bound) {
        form.dataset.bound = "true";
        form.addEventListener("submit", async (e) => {
            e.preventDefault();
            const summaryText = document.getElementById("ab-summary-input")?.value || "";
            const submitBtn = form.querySelector('button[type="submit"]');

            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = "Saving...";
            }

            try {
                await profileApi.updateAbout({ aboutSummary: summaryText });
                if (window.refreshProfileData) {
                    await window.refreshProfileData();
                }
                if (window.showProfileToast) {
                    window.showProfileToast("About summary saved successfully!", "success");
                }
                closeAboutModal();
            } catch (err) {
                console.error("[About Modal] Failed to save about:", err);
                if (window.showProfileToast) {
                    window.showProfileToast(err.message || "Failed to save about summary.", "error");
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

function renderSelectedSkills() {
    const container = document.getElementById("ab-selected-skills-container");
    if (!container) return;

    container.innerHTML = selectedSkills.map((skill, index) => `
        <span class="ab-selected-pill">
            ${escapeHtml(skill)}
            <button type="button" class="ab-selected-pill-remove" data-index="${index}">&times;</button>
        </span>
    `).join('');

    const removeBtns = container.querySelectorAll(".ab-selected-pill-remove");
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

export async function openAboutModal() {
    await ensureAboutHtmlLoaded();
    
    // Sync current values from profile page
    const mainAboutEl = document.getElementById("pf-about-text-el");
    const summaryInput = document.getElementById("ab-summary-input");
    const counter = document.getElementById("ab-counter");

    if (mainAboutEl && summaryInput) {
        summaryInput.value = mainAboutEl.textContent.trim();
        if (counter) counter.textContent = `${summaryInput.value.length.toLocaleString()}/2,600`;
    }

    renderSelectedSkills();

    const modal = document.getElementById("modal-about");
    if (modal) {
        modal.classList.add("active");
        modal.style.display = "flex";
    }
}

export function closeAboutModal() {
    const modal = document.getElementById("modal-about");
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
