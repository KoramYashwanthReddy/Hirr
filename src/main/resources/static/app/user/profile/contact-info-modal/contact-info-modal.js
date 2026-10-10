/**
 * Contact Info View Modal Controller
 * File: src/main/resources/static/app/user/profile/contact-info-modal/contact-info-modal.js
 */

import { openEditContactInfoModal } from '../edit-contact-info-modal/edit-contact-info-modal.js';

let isModalLoaded = false;

export let currentContactData = {
    profileUrl: "hirrapp.com/in/koram-yashwanth-reddy",
    email: "koramyashwanthr@gmail.com",
    phone: "9876543210",
    phoneType: "Mobile",
    address: "",
    birthdayMonth: "August",
    birthdayDay: "3",
    websites: [],
    instantMessaging: []
};

export async function initContactInfoModal() {
    console.log("[Contact Info Modal] Initializing...");
    await ensureContactInfoHtmlLoaded();
    bindContactInfoEvents();
}

async function ensureContactInfoHtmlLoaded() {
    const container = document.getElementById("pf-contact-info-modal-container");
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch("/app/user/profile/contact-info-modal/contact-info-modal.html");
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindContactInfoEvents();
            renderContactInfoData();
        }
    } catch (err) {
        console.error("[Contact Info Modal] Failed to load HTML:", err);
    }
}

function bindContactInfoEvents() {
    const modal = document.getElementById("modal-contact-info");
    if (!modal) return;

    const closeBtn = document.getElementById("btn-close-contact-info");
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = "true";
        closeBtn.addEventListener("click", () => {
            closeContactInfoModal();
        });
    }

    modal.addEventListener("click", (e) => {
        if (e.target === modal) {
            closeContactInfoModal();
        }
    });

    const editBtn = document.getElementById("btn-open-edit-contact-info");
    if (editBtn && !editBtn.dataset.bound) {
        editBtn.dataset.bound = "true";
        editBtn.addEventListener("click", () => {
            closeContactInfoModal();
            openEditContactInfoModal();
        });
    }
}

export async function openContactInfoModal() {
    await ensureContactInfoHtmlLoaded();
    renderContactInfoData();
    const modal = document.getElementById("modal-contact-info");
    if (modal) {
        modal.classList.add("active");
        modal.style.display = "flex";
    }
}

export function closeContactInfoModal() {
    const modal = document.getElementById("modal-contact-info");
    if (modal) {
        modal.classList.remove("active");
        modal.style.display = "none";
    }
}

export function updateContactInfoData(data) {
    if (!data) return;
    currentContactData = { ...currentContactData, ...data };
    renderContactInfoData();
}

export function renderContactInfoData() {
    const phoneItem = document.getElementById("ci-phone-item");
    const phoneVal = document.getElementById("ci-phone-val");
    if (phoneItem && phoneVal) {
        if (currentContactData.phone && currentContactData.phone.trim()) {
            phoneItem.style.display = "flex";
            phoneVal.textContent = `${currentContactData.phone} (${currentContactData.phoneType || 'Mobile'})`;
        } else {
            phoneItem.style.display = "none";
        }
    }

    const addressItem = document.getElementById("ci-address-item");
    const addressVal = document.getElementById("ci-address-val");
    if (addressItem && addressVal) {
        if (currentContactData.address && currentContactData.address.trim()) {
            addressItem.style.display = "flex";
            addressVal.textContent = currentContactData.address;
        } else {
            addressItem.style.display = "none";
        }
    }

    const birthdayItem = document.getElementById("ci-birthday-item");
    const birthdayVal = document.getElementById("ci-birthday-val");
    if (birthdayItem && birthdayVal) {
        if (currentContactData.birthdayMonth && currentContactData.birthdayDay) {
            birthdayItem.style.display = "flex";
            birthdayVal.textContent = `${currentContactData.birthdayMonth} ${currentContactData.birthdayDay}`;
        } else {
            birthdayItem.style.display = "none";
        }
    }

    const websitesItem = document.getElementById("ci-websites-item");
    const websitesList = document.getElementById("ci-websites-list");
    if (websitesItem && websitesList) {
        const validWebsites = (currentContactData.websites || []).filter(w => w.url && w.url.trim());
        if (validWebsites.length > 0) {
            websitesItem.style.display = "flex";
            websitesList.innerHTML = validWebsites.map(w => {
                const rawUrl = w.url.trim();
                const fullUrl = rawUrl.startsWith('http') ? rawUrl : `https://${rawUrl}`;
                const displayText = w.name && w.name.trim() ? escapeHtml(w.name.trim()) : escapeHtml(rawUrl);
                return `<div class="ci-sub-entry"><a href="${fullUrl}" target="_blank" class="ci-link" title="${escapeHtml(fullUrl)}">${displayText}</a></div>`;
            }).join('');
        } else {
            websitesItem.style.display = "none";
        }
    }

    const imItem = document.getElementById("ci-im-item");
    const imList = document.getElementById("ci-im-list");
    if (imItem && imList) {
        const validIm = (currentContactData.instantMessaging || []).filter(m => m.handle && m.handle.trim());
        if (validIm.length > 0) {
            imItem.style.display = "flex";
            imList.innerHTML = validIm.map(m => {
                const handle = escapeHtml(m.handle.trim());
                const service = escapeHtml(m.service.trim());
                return `<div class="ci-sub-entry"><span class="ci-text">${handle} (${service})</span></div>`;
            }).join('');
        } else {
            imItem.style.display = "none";
        }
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

