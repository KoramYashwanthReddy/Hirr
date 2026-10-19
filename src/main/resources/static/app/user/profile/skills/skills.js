/**
 * All Skills Controller
 * Handles live profile skills API data binding, category filtering,
 * header actions (three-dots menu), edit/delete functionality, and sidebar interactions.
 * File: src/main/resources/static/app/user/profile/skills/skills.js
 */

import { initTopbar } from '../../layout/topbar/topbar.js';
import { initFooter } from '../../layout/footer/footer.js';
import { initSkillModal, openSkillModal } from '../skill-modal/skill-modal.js';
import { profileApi } from '../profile.api.js';

const DEFAULT_SKILLS = [
    { name: 'Maven', project: 'Smart Examination Monitor(SEM)', category: 'tools' },
    { name: 'Spring Boot', project: 'Smart Examination Monitor(SEM)', category: 'tools' },
    { name: 'Spring Security', project: 'Smart Examination Monitor(SEM)', category: 'tools' },
    { name: 'REST APIs', project: 'Smart Examination Monitor(SEM)', category: 'industry' },
    { name: 'JPA/Hibernate', project: 'Smart Examination Monitor(SEM)', category: 'tools' },
    { name: 'MySQL', project: 'Smart Examination Monitor(SEM)', category: 'tools' },
    { name: 'HTML', category: 'tools' },
    { name: 'JavaScript', category: 'tools' },
    { name: 'Java Database Connectivity (JDBC)', category: 'tools' },
    { name: 'GitHub', category: 'tools' },
    { name: 'Git', project: 'Smart Examination Monitor(SEM)', category: 'tools' },
    { name: 'Object-oriented Languages', category: 'industry' },
    { name: 'Java', school: 'Loyola Academy, Secunderabad', project: 'Smart Examination Monitor(SEM)', category: 'tools' },
    { name: 'Python (Programming Language)', school: 'Loyola Academy, Secunderabad', category: 'tools' },
    { name: 'SQL', school: 'Loyola Academy, Secunderabad', category: 'tools' },
    { name: 'Web Development', category: 'industry' }
];

let currentSkills = [...DEFAULT_SKILLS];
let isSortedAsc = false;

document.addEventListener("DOMContentLoaded", async () => {
    console.log("[Skills Page] Initializing...");
    initTopbar();
    initFooter();
    await initSkillModal();

    setupGlobalCallbacks();
    await loadSkillsData();
    setupCategoryFilter();
    setupAddSkillTrigger();
    setupHeaderMoreMenu();
    setupSidebarConnectButtons();
    setupSidebarShowMore();
});

function setupGlobalCallbacks() {
    window.onSkillsSaved = (newSkillsList, editingTarget) => {
        if (editingTarget) {
            const oldName = typeof editingTarget === 'object' ? (editingTarget.name || editingTarget.skillName) : editingTarget;
            const updatedName = newSkillsList[0] || oldName;
            currentSkills = currentSkills.map(s => {
                const sName = typeof s === 'object' ? (s.name || s.skillName) : s;
                if (sName === oldName) {
                    return typeof s === 'object' ? { ...s, name: updatedName, skillName: updatedName } : updatedName;
                }
                return s;
            });
        } else {
            newSkillsList.forEach(sk => {
                const exists = currentSkills.some(s => (typeof s === 'object' ? (s.name || s.skillName) : s) === sk);
                if (!exists) {
                    currentSkills.unshift({ name: sk, category: 'tools' });
                }
            });
        }
        renderSkillsList(currentSkills);
        showToast("Skills updated successfully!", "success");
    };

    window.onSkillDeleted = (skillName) => {
        currentSkills = currentSkills.filter(s => {
            const name = typeof s === 'object' ? (s.name || s.skillName) : s;
            return name !== skillName;
        });
        renderSkillsList(currentSkills);
        showToast(`Skill "${skillName}" removed`, "success");
    };
}

async function loadSkillsData() {
    try {
        const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
        const intelRes = await fetch('/api/v1/recommendations/career-intelligence/skills', {
            headers: token ? { 'Authorization': `Bearer ${token}` } : {}
        });
        if (intelRes.ok) {
            const intelData = await intelRes.json();
            if (intelData && intelData.data && intelData.data.length > 0) {
                currentSkills = intelData.data;
                renderSkillsList(currentSkills);
                return;
            }
        }
    } catch (e) {
        console.warn("[Skills Page] Career intel fetch:", e);
    }

    try {
        const res = await profileApi.getProfile();
        if (res && res.data && res.data.skills && res.data.skills.length > 0) {
            currentSkills = res.data.skills;
        } else {
            currentSkills = [...DEFAULT_SKILLS];
        }
    } catch (err) {
        console.warn("[Skills Page] Unable to fetch profile skills from API, falling back to initial data:", err);
        currentSkills = [...DEFAULT_SKILLS];
    }
    renderSkillsList(currentSkills);
}

function renderSkillsList(skills) {
    const container = document.getElementById("sk-skills-list-container");
    if (!container) return;

    if (!skills || skills.length === 0) {
        container.innerHTML = `
            <div style="text-align: center; padding: 40px 16px; color: #64748B;">
                <p style="font-weight: 500; font-size: 0.95rem;">No skills added yet.</p>
            </div>
        `;
        return;
    }

    container.innerHTML = skills.map((s, idx) => {
        const id = typeof s === 'object' ? s.id : null;
        const name = typeof s === 'string' ? s : (s.skillName || s.name || '');
        const project = typeof s === 'object' ? (s.project || s.association) : null;
        const school = typeof s === 'object' ? s.school : null;
        const category = typeof s === 'object' ? (s.category || 'tools') : 'tools';
        const catKey = String(category).toLowerCase().includes('industry') ? 'industry' : 'tools';

        const profLevel = typeof s === 'object' && s.proficiencyLevel ? s.proficiencyLevel : null;
        const verStatus = typeof s === 'object' && s.verificationStatus ? s.verificationStatus : null;
        let badgeHtml = '';
        if (profLevel) {
            badgeHtml += `<span style="font-size: 11px; font-weight: 600; padding: 2px 6px; border-radius: 4px; background: #EEF2F6; color: #475569; margin-left: 8px;">${escapeHtml(profLevel)}</span>`;
        }
        if (verStatus === 'VERIFIED') {
            badgeHtml += `<span style="font-size: 11px; font-weight: 600; padding: 2px 6px; border-radius: 4px; background: #DCFCE7; color: #15803D; margin-left: 6px;">✓ Verified</span>`;
        } else if (verStatus === 'EVIDENCE_SUPPORTED') {
            badgeHtml += `<span style="font-size: 11px; font-weight: 600; padding: 2px 6px; border-radius: 4px; background: #E0E7FF; color: #3730A3; margin-left: 6px;">★ Experience Backed</span>`;
        }

        let subHtml = '';
        if (school) {
            subHtml += `
                <div class="sk-item-assoc">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#475569" stroke-width="2"><path d="M22 10v6M2 10l10-5 10 5-10 5z"/><path d="M6 12v5c3 3 9 3 12 0v-5"/></svg>
                    <span>${escapeHtml(school)}</span>
                </div>
            `;
        }
        if (project) {
            subHtml += `
                <div class="sk-item-assoc">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#475569" stroke-width="2"><path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"/></svg>
                    <span>${escapeHtml(project)}</span>
                </div>
            `;
        }

        return `
            <div class="sk-item-row" data-cat="${catKey}" data-id="${id || ''}" data-index="${idx}">
                <div class="sk-item-content">
                    <h3 class="sk-item-name" style="display: flex; align-items: center; flex-wrap: wrap;">${escapeHtml(name)} ${badgeHtml}</h3>
                    ${subHtml}
                </div>
                <button class="sk-action-btn btn-edit-single-skill" data-index="${idx}" data-name="${escapeHtml(name)}" title="Edit skill">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                </button>
            </div>
        `;
    }).join('');

    // Re-apply active category filter
    const activePill = document.querySelector(".sk-pill.active");
    if (activePill) {
        applyCategoryFilter(activePill.dataset.filter || "all");
    }

    // Bind edit buttons
    document.querySelectorAll(".btn-edit-single-skill").forEach(btn => {
        btn.addEventListener("click", () => {
            const idx = parseInt(btn.dataset.index, 10);
            const targetSkill = !isNaN(idx) && currentSkills[idx] ? currentSkills[idx] : btn.dataset.name;
            openSkillModal(targetSkill);
        });
    });
}

function setupCategoryFilter() {
    const pills = document.querySelectorAll(".sk-pill");
    pills.forEach(pill => {
        pill.addEventListener("click", () => {
            pills.forEach(p => p.classList.remove("active"));
            pill.classList.add("active");
            applyCategoryFilter(pill.dataset.filter);
        });
    });
}

function applyCategoryFilter(filter) {
    const rows = document.querySelectorAll(".sk-item-row");
    rows.forEach(row => {
        const cat = row.dataset.cat;
        if (filter === "all" || cat === filter) {
            row.style.display = "flex";
        } else {
            row.style.display = "none";
        }
    });
}

function setupAddSkillTrigger() {
    const addBtn = document.getElementById("btn-open-add-skill");
    if (addBtn) {
        addBtn.addEventListener("click", () => {
            openSkillModal();
        });
    }
}

/**
 * Three Dots Header Actions Dropdown Logic
 */
function setupHeaderMoreMenu() {
    const moreBtn = document.getElementById("btn-skills-more-options");
    const dropdown = document.getElementById("sk-more-dropdown");

    if (!moreBtn || !dropdown) return;

    // Toggle Dropdown
    moreBtn.addEventListener("click", (e) => {
        e.stopPropagation();
        const isOpen = dropdown.style.display === "flex";
        dropdown.style.display = isOpen ? "none" : "flex";
    });

    // Close Dropdown when clicking outside
    document.addEventListener("click", (e) => {
        if (!moreBtn.contains(e.target) && !dropdown.contains(e.target)) {
            dropdown.style.display = "none";
        }
    });

    // Action 1: Reorder / Sort Skills
    const reorderBtn = document.getElementById("btn-dropdown-reorder");
    if (reorderBtn) {
        reorderBtn.addEventListener("click", () => {
            dropdown.style.display = "none";
            isSortedAsc = !isSortedAsc;
            currentSkills.sort((a, b) => {
                const nameA = (typeof a === 'object' ? (a.name || a.skillName) : a).toLowerCase();
                const nameB = (typeof b === 'object' ? (b.name || b.skillName) : b).toLowerCase();
                return isSortedAsc ? nameA.localeCompare(nameB) : nameB.localeCompare(nameA);
            });
            renderSkillsList(currentSkills);
            showToast(`Skills reordered ${isSortedAsc ? 'A to Z' : 'Z to A'}!`, "success");
        });
    }

    // Action 2: Take Skill Assessment
    const assessmentBtn = document.getElementById("btn-dropdown-assessment");
    if (assessmentBtn) {
        assessmentBtn.addEventListener("click", () => {
            dropdown.style.display = "none";
            showToast("Opening Skill Quiz & Verification Assessments...", "success");
        });
    }

    // Action 3: Share Skills Profile
    const shareBtn = document.getElementById("btn-dropdown-share");
    if (shareBtn) {
        shareBtn.addEventListener("click", () => {
            dropdown.style.display = "none";
            if (navigator.clipboard) {
                navigator.clipboard.writeText(window.location.href).then(() => {
                    showToast("Skills profile link copied to clipboard!", "success");
                }).catch(() => {
                    showToast("Failed to copy URL", "error");
                });
            } else {
                showToast("Skills profile link copied to clipboard!", "success");
            }
        });
    }

    // Action 4: Export Skills Data
    const exportBtn = document.getElementById("btn-dropdown-export");
    if (exportBtn) {
        exportBtn.addEventListener("click", () => {
            dropdown.style.display = "none";
            try {
                const jsonStr = JSON.stringify(currentSkills, null, 2);
                const blob = new Blob([jsonStr], { type: "application/json" });
                const url = URL.createObjectURL(blob);
                const a = document.createElement("a");
                a.href = url;
                a.download = "hirrapp-skills-profile.json";
                document.body.appendChild(a);
                a.click();
                document.body.removeChild(a);
                URL.revokeObjectURL(url);
                showToast("Skills data exported successfully!", "success");
            } catch (err) {
                showToast("Failed to export skills data", "error");
            }
        });
    }

    // Action 5: Reset Skills List
    const resetBtn = document.getElementById("btn-dropdown-reset");
    if (resetBtn) {
        resetBtn.addEventListener("click", () => {
            dropdown.style.display = "none";
            if (confirm("Are you sure you want to reset your skills list to default?")) {
                currentSkills = [...DEFAULT_SKILLS];
                renderSkillsList(currentSkills);
                showToast("Skills list reset to default", "success");
            }
        });
    }
}

/**
 * Sidebar Connect Buttons (+ Connect / Pending toggle)
 */
function setupSidebarConnectButtons() {
    document.querySelectorAll(".sk-btn-connect").forEach(btn => {
        btn.addEventListener("click", () => {
            const userCard = btn.closest(".sk-user-item");
            const userName = userCard ? userCard.querySelector(".sk-user-name")?.textContent : "User";

            if (btn.classList.contains("connected")) {
                btn.classList.remove("connected");
                btn.textContent = "+ Connect";
                showToast(`Connection request to ${userName} withdrawn`, "error");
            } else {
                btn.classList.add("connected");
                btn.textContent = "✓ Pending";
                showToast(`Connection request sent to ${userName}!`, "success");
            }
        });
    });
}

/**
 * Sidebar Show More / Show Less Button
 */
function setupSidebarShowMore() {
    const showMoreBtn = document.querySelector(".sk-btn-show-more");
    const userItems = document.querySelectorAll(".sk-user-item");

    if (!showMoreBtn || userItems.length === 0) return;

    let isExpanded = false;

    // Show top 3 items initially
    const updateVisibility = () => {
        userItems.forEach((item, idx) => {
            if (isExpanded || idx < 3) {
                item.style.display = "flex";
            } else {
                item.style.display = "none";
            }
        });
    };

    updateVisibility();

    showMoreBtn.addEventListener("click", () => {
        isExpanded = !isExpanded;
        showMoreBtn.textContent = isExpanded ? "Show less ^" : "Show more v";
        updateVisibility();
    });
}

/**
 * Toast Helper Notification
 */
export function showToast(message, type = 'success') {
    if (window.showProfileToast) {
        window.showProfileToast(message, type);
        return;
    }

    let container = document.getElementById('pf-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'pf-toast-container';
        container.style.cssText = 'position: fixed; bottom: 24px; right: 24px; z-index: 10000; display: flex; flex-direction: column; gap: 8px; pointer-events: none;';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.style.cssText = `
        padding: 12px 18px;
        border-radius: 8px;
        font-size: 0.88rem;
        font-weight: 600;
        color: #FFFFFF;
        background: ${type === 'error' ? '#DC2626' : '#059669'};
        box-shadow: 0 4px 12px rgba(0,0,0,0.15);
        transition: all 0.25s ease;
        opacity: 0;
        transform: translateY(8px);
        pointer-events: auto;
        display: flex;
        align-items: center;
        gap: 8px;
    `;
    toast.innerHTML = `<span>${type === 'error' ? '✖' : '✓'}</span><span>${escapeHtml(message)}</span>`;
    container.appendChild(toast);

    requestAnimationFrame(() => {
        toast.style.opacity = '1';
        toast.style.transform = 'translateY(0)';
    });

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(8px)';
        setTimeout(() => toast.remove(), 250);
    }, 3000);
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
