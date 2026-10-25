/**
 * Education Modal Controller
 * File: src/main/resources/static/app/user/profile/education-modal/education-modal.js
 */

import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';

let isModalLoaded = false;

export async function initEducationModal() {
    console.log("[Education Modal] Initializing...");
    await ensureEducationHtmlLoaded();
    bindEducationEvents();
}

async function ensureEducationHtmlLoaded() {
    const container = document.getElementById("pf-education-modal-container");
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch("/app/user/profile/education-modal/education-modal.html");
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindEducationEvents();
        }
    } catch (err) {
        console.error("[Education Modal] Failed to load HTML:", err);
    }
}

function bindEducationEvents() {
    const modal = document.getElementById("modal-education");
    if (!modal) return;

    const closeBtn = document.getElementById("btn-close-education");
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = "true";
        closeBtn.addEventListener("click", () => {
            closeEducationModal();
        });
    }

    modal.addEventListener("click", (e) => {
        if (e.target === modal) {
            confirmDiscard(closeEducationModal);
        }
    });

    const form = document.getElementById("form-edit-education");
    if (form && !form.dataset.bound) {
        form.dataset.bound = "true";
        form.addEventListener("submit", async (e) => {
            e.preventDefault();
            
            const schoolInput = document.getElementById("edu-school");
            const schoolErr = document.getElementById("edu-school-error");
            const schoolVal = schoolInput ? schoolInput.value.trim() : "";

            if (!schoolVal) {
                if (schoolInput) schoolInput.classList.add("is-error");
                if (schoolErr) schoolErr.style.display = "flex";
                return;
            } else {
                if (schoolInput) schoolInput.classList.remove("is-error");
                if (schoolErr) schoolErr.style.display = "none";
            }

            const degreeVal = document.getElementById("edu-degree")?.value.trim() || "";
            const fieldVal = document.getElementById("edu-field")?.value.trim() || "";
            const startYearVal = document.getElementById("edu-start-year")?.value || "";
            const endYearVal = document.getElementById("edu-end-year")?.value || "";
            const gradeVal = document.getElementById("edu-grade")?.value.trim() || "";
            const activitiesVal = document.getElementById("edu-activities")?.value.trim() || "";
            const descVal = document.getElementById("edu-description")?.value.trim() || "";

            if (startYearVal && endYearVal && parseInt(endYearVal, 10) < parseInt(startYearVal, 10)) {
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
                await profileApi.saveEducation({
                    school: schoolVal,
                    degree: degreeVal,
                    fieldOfStudy: fieldVal,
                    startYear: startYearVal ? parseInt(startYearVal, 10) : null,
                    endYear: endYearVal ? parseInt(endYearVal, 10) : null,
                    grade: gradeVal,
                    activities: activitiesVal,
                    description: descVal
                });

                if (window.refreshProfileData) {
                    await window.refreshProfileData();
                }
                if (window.showProfileToast) {
                    window.showProfileToast("Education saved successfully!", "success");
                }
                closeEducationModal();
            } catch (err) {
                console.error("[Education Modal] Failed to save education:", err);
                if (window.showProfileToast) {
                    window.showProfileToast(err.message || "Failed to save education. Please try again.", "error");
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

function appendEducationToProfile(data) {
    const container = document.getElementById("pf-education-container");
    if (!container) return;

    const eduItem = document.createElement("div");
    eduItem.className = "pf-edu-item";
    eduItem.innerHTML = `
        <div class="pf-edu-logo amber-bg">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 10v6M2 10l10-5 10 5-10 5z"/><path d="M6 12v5c3 3 9 3 12 0v-5"/></svg>
        </div>
        <div class="pf-edu-content">
            <h3 class="pf-edu-school">${escapeHtml(data.school)}</h3>
            ${data.degree ? `<p class="pf-edu-degree">${escapeHtml(data.degree)}</p>` : ''}
            ${data.dates ? `<p class="pf-edu-dates">${escapeHtml(data.dates)}</p>` : ''}
            ${data.activities ? `<p class="pf-edu-activities">Activities: ${escapeHtml(data.activities)}</p>` : ''}
        </div>
    `;

    container.appendChild(eduItem);
}

export async function openEducationModal() {
    await ensureEducationHtmlLoaded();
    
    // Clear inputs
    const schoolInput = document.getElementById("edu-school");
    const schoolErr = document.getElementById("edu-school-error");
    if (schoolInput) {
        schoolInput.value = "";
        schoolInput.classList.remove("is-error");
    }
    if (schoolErr) schoolErr.style.display = "none";

    const degreeInput = document.getElementById("edu-degree");
    if (degreeInput) degreeInput.value = "";

    const fieldInput = document.getElementById("edu-field");
    if (fieldInput) fieldInput.value = "";

    const gradeInput = document.getElementById("edu-grade");
    if (gradeInput) gradeInput.value = "";

    const actInput = document.getElementById("edu-activities");
    if (actInput) actInput.value = "";

    const modal = document.getElementById("modal-education");
    if (modal) {
        modal.classList.add("active");
        modal.style.display = "flex";
    }
}

export function closeEducationModal() {
    const modal = document.getElementById("modal-education");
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
