/**
 * Edit Contact Info Modal Controller
 * File: src/main/resources/static/app/user/profile/edit-contact-info-modal/edit-contact-info-modal.js
 */

import {
    openContactInfoModal,
    updateContactInfoData,
    currentContactData,
    serializeWebsites,
    serializeInstantMessaging,
    syncContactInfoFromProfile
} from '../contact-info-modal/contact-info-modal.js';
import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';

let isModalLoaded = false;

export async function initEditContactInfoModal() {
    console.log("[Edit Contact Info Modal] Initializing...");
    await ensureEditContactInfoHtmlLoaded();
    bindEditContactInfoEvents();
}

async function ensureEditContactInfoHtmlLoaded() {
    const container = document.getElementById("pf-edit-contact-info-modal-container");
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) {
        bindEditContactInfoEvents();
        return;
    }

    try {
        const response = await fetch("/app/user/profile/edit-contact-info-modal/edit-contact-info-modal.html");
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindEditContactInfoEvents();
        }
    } catch (err) {
        console.error("[Edit Contact Info Modal] Failed to load HTML:", err);
    }
}

function bindEditContactInfoEvents() {
    const modal = document.getElementById("modal-edit-contact-info");
    if (!modal) return;

    const closeBtn = document.getElementById("btn-close-edit-contact-info");
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = "true";
        closeBtn.addEventListener("click", () => {
            closeEditContactInfoModal();
        });
    }

    if (!modal.dataset.bound) {
        modal.dataset.bound = "true";
        modal.addEventListener("click", (e) => {
            if (e.target === modal) {
                confirmDiscard(closeEditContactInfoModal);
            }
        });
    }

    const backBtn = document.getElementById("btn-back-edit-contact-info");
    if (backBtn && !backBtn.dataset.bound) {
        backBtn.dataset.bound = "true";
        backBtn.addEventListener("click", () => {
            closeEditContactInfoModal();
            openContactInfoModal();
        });
    }

    const addressInput = document.getElementById("eci-address");
    const addressCounter = document.getElementById("eci-address-counter");
    if (addressInput && addressCounter && !addressInput.dataset.bound) {
        addressInput.dataset.bound = "true";
        addressInput.addEventListener("input", () => {
            addressCounter.textContent = `${addressInput.value.length}/220`;
        });
    }

    const addWebsiteBtn = document.getElementById("btn-add-website");
    if (addWebsiteBtn && !addWebsiteBtn.dataset.bound) {
        addWebsiteBtn.dataset.bound = "true";
        addWebsiteBtn.addEventListener("click", () => {
            appendWebsiteCard("", "Personal");
        });
    }

    const addImBtn = document.getElementById("btn-add-im");
    if (addImBtn && !addImBtn.dataset.bound) {
        addImBtn.dataset.bound = "true";
        addImBtn.addEventListener("click", () => {
            appendImCard("Skype", "");
        });
    }

    const form = document.getElementById("form-edit-contact-info");
    if (form && !form.dataset.bound) {
        form.dataset.bound = "true";
        form.addEventListener("submit", async (e) => {
            e.preventDefault();
            
            const phone = (document.getElementById("eci-phone")?.value || "").trim();
            const phoneType = document.getElementById("eci-phone-type")?.value || "Mobile";
            const address = (document.getElementById("eci-address")?.value || "").trim();
            const bdayMonth = document.getElementById("eci-bday-month")?.value || "";
            const bdayDay = document.getElementById("eci-bday-day")?.value || "";

            // Collect websites
            const websiteCards = document.querySelectorAll("#eci-website-list .eci-website-card");
            const websites = [];
            websiteCards.forEach(card => {
                let url = (card.querySelector(".eci-website-url")?.value || "").trim();
                const typeVal = card.querySelector(".eci-website-type-select")?.value || "Personal";
                if (url) {
                    if (!url.startsWith('http://') && !url.startsWith('https://')) {
                        url = 'https://' + url;
                    }
                    websites.push({ url: url, name: typeVal });
                }
            });

            // Collect messaging options
            const imCards = document.querySelectorAll("#eci-im-list .eci-im-card");
            const instantMessaging = [];
            imCards.forEach(card => {
                const service = card.querySelector(".eci-im-service")?.value || "Skype";
                const handle = (card.querySelector(".eci-im-handle")?.value || "").trim();
                if (handle) {
                    instantMessaging.push({ service: service, handle: handle });
                }
            });

            const serializedWebsites = serializeWebsites(websites);
            const serializedIm = serializeInstantMessaging(instantMessaging);

            // Update client in-memory state
            updateContactInfoData({
                phone: phone,
                phoneType: phoneType,
                address: address,
                birthdayMonth: bdayMonth,
                birthdayDay: bdayDay,
                websites: websites,
                instantMessaging: instantMessaging
            });

            const saveBtn = document.getElementById("btn-save-contact-info");
            if (saveBtn) {
                saveBtn.disabled = true;
                saveBtn.textContent = "Saving...";
            }

            try {
                const updatePayload = {
                    phone: phone,
                    phoneType: phoneType,
                    address: address,
                    birthdayMonth: bdayMonth,
                    birthdayDay: bdayDay,
                    websiteUrl: serializedWebsites.websiteUrl,
                    websiteType: serializedWebsites.websiteType,
                    instantMessaging: serializedIm
                };

                const res = await profileApi.updateContactInfo(updatePayload);

                if (res && res.data) {
                    syncContactInfoFromProfile(res.data);
                }

                if (window.refreshProfileData) {
                    await window.refreshProfileData();
                }

                if (window.showProfileToast) {
                    window.showProfileToast("Contact information saved successfully!", "success");
                }

                closeEditContactInfoModal();
                openContactInfoModal();
            } catch (err) {
                console.error("[Edit Contact Info] Failed to save contact info:", err);
                const errMsg = err?.message || "Failed to save contact information.";
                if (window.showProfileToast) {
                    window.showProfileToast(errMsg, "error");
                }
            } finally {
                if (saveBtn) {
                    saveBtn.disabled = false;
                    saveBtn.textContent = "Save";
                }
            }
        });
    }
}

export function populateFormFromState() {
    const phoneInput = document.getElementById("eci-phone");
    if (phoneInput) phoneInput.value = currentContactData.phone || "";

    const phoneTypeSelect = document.getElementById("eci-phone-type");
    if (phoneTypeSelect) phoneTypeSelect.value = currentContactData.phoneType || "Mobile";

    const addressInput = document.getElementById("eci-address");
    const addressCounter = document.getElementById("eci-address-counter");
    if (addressInput) {
        addressInput.value = currentContactData.address || "";
        if (addressCounter) addressCounter.textContent = `${addressInput.value.length}/220`;
    }

    const bdayMonthSelect = document.getElementById("eci-bday-month");
    if (bdayMonthSelect) bdayMonthSelect.value = currentContactData.birthdayMonth || "";

    const bdayDaySelect = document.getElementById("eci-bday-day");
    if (bdayDaySelect) bdayDaySelect.value = currentContactData.birthdayDay || "";

    // Profile URL & Email display in edit modal
    const profileUrlVal = document.getElementById("eci-profile-url-val");
    const profileUrlLink = document.getElementById("eci-profile-url-link");
    if (profileUrlVal && profileUrlLink) {
        const rawPUrl = currentContactData.profileUrl || 'hirrapp.com';
        const fullPUrl = rawPUrl.startsWith('http') ? rawPUrl : `https://${rawPUrl}`;
        profileUrlVal.textContent = fullPUrl;
        profileUrlLink.href = fullPUrl;
    }

    const emailVal = document.getElementById("eci-email-val");
    const emailLink = document.getElementById("eci-email-link");
    if (emailVal && emailLink) {
        emailVal.textContent = currentContactData.email || '';
        emailLink.href = currentContactData.email ? `mailto:${currentContactData.email}` : '#';
    }

    // Populate websites
    const websiteList = document.getElementById("eci-website-list");
    if (websiteList) {
        websiteList.innerHTML = "";
        if (currentContactData.websites && currentContactData.websites.length > 0) {
            currentContactData.websites.forEach(w => appendWebsiteCard(w.url, w.name));
        }
    }

    // Populate instant messaging
    const imList = document.getElementById("eci-im-list");
    if (imList) {
        imList.innerHTML = "";
        if (currentContactData.instantMessaging && currentContactData.instantMessaging.length > 0) {
            currentContactData.instantMessaging.forEach(m => appendImCard(m.service, m.handle));
        }
    }
}

function appendWebsiteCard(url = "", name = "Personal") {
    const list = document.getElementById("eci-website-list");
    if (!list) return;

    const standardTypes = ["Personal", "Company", "Blog", "Portfolio", "RSS Feed", "Other"];
    const isCustom = name && !standardTypes.includes(name);
    const selectedType = isCustom ? "Other" : (name || "Personal");

    const card = document.createElement("div");
    card.className = "eci-dynamic-card eci-website-card";
    card.innerHTML = `
        <div class="eci-card-header">
            <span class="eci-card-title">Website</span>
            <button type="button" class="eci-btn-remove-card" title="Remove website" aria-label="Remove website">&times;</button>
        </div>
        <div class="eci-field-row-2">
            <div class="eci-field-col">
                <label class="eci-label">Website URL</label>
                <input type="text" inputmode="url" class="eci-input eci-website-url" placeholder="e.g. https://example.com or github.com/user" value="${escapeAttribute(url)}">
            </div>
            <div class="eci-field-col">
                <label class="eci-label">Website type</label>
                <div class="eci-select-wrap">
                    <select class="eci-select eci-website-type-select">
                        <option value="Personal" ${selectedType === 'Personal' ? 'selected' : ''}>Personal</option>
                        <option value="Company" ${selectedType === 'Company' ? 'selected' : ''}>Company</option>
                        <option value="Blog" ${selectedType === 'Blog' ? 'selected' : ''}>Blog</option>
                        <option value="Portfolio" ${selectedType === 'Portfolio' ? 'selected' : ''}>Portfolio</option>
                        <option value="RSS Feed" ${selectedType === 'RSS Feed' ? 'selected' : ''}>RSS Feed</option>
                        <option value="Other" ${selectedType === 'Other' ? 'selected' : ''}>Other</option>
                    </select>
                    <svg class="eci-select-arrow" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="6 9 12 15 18 9"/></svg>
                </div>
            </div>
        </div>
    `;

    const removeBtn = card.querySelector(".eci-btn-remove-card");
    if (removeBtn) {
        removeBtn.addEventListener("click", () => card.remove());
    }

    list.appendChild(card);
}

function appendImCard(service = "Skype", handle = "") {
    const list = document.getElementById("eci-im-list");
    if (!list) return;

    const services = ["Skype", "WhatsApp", "Telegram", "Discord", "WeChat", "Signal", "Slack", "Other"];
    const optionsHtml = services.map(s => `<option value="${s}" ${s === service ? 'selected' : ''}>${s}</option>`).join('');

    const card = document.createElement("div");
    card.className = "eci-dynamic-card eci-im-card";
    card.innerHTML = `
        <div class="eci-card-header">
            <span class="eci-card-title">Instant Messaging</span>
            <button type="button" class="eci-btn-remove-card" title="Remove messaging option" aria-label="Remove messaging option">&times;</button>
        </div>
        <div class="eci-field-row-2">
            <div class="eci-field-col">
                <label class="eci-label">Messaging App / Service</label>
                <div class="eci-select-wrap">
                    <select class="eci-select eci-im-service">
                        ${optionsHtml}
                    </select>
                    <svg class="eci-select-arrow" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="6 9 12 15 18 9"/></svg>
                </div>
            </div>
            <div class="eci-field-col">
                <label class="eci-label">Username / Handle</label>
                <input type="text" class="eci-input eci-im-handle" placeholder="Username, phone or ID" value="${escapeAttribute(handle)}">
            </div>
        </div>
    `;

    const removeBtn = card.querySelector(".eci-btn-remove-card");
    if (removeBtn) {
        removeBtn.addEventListener("click", () => card.remove());
    }

    list.appendChild(card);
}

function escapeAttribute(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, "&amp;")
        .replace(/"/g, "&quot;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;");
}

export async function openEditContactInfoModal() {
    await ensureEditContactInfoHtmlLoaded();
    bindEditContactInfoEvents();
    populateFormFromState();
    const modal = document.getElementById("modal-edit-contact-info");
    if (modal) {
        modal.classList.add("active");
        modal.style.display = "flex";
    }
}

export function closeEditContactInfoModal() {
    const modal = document.getElementById("modal-edit-contact-info");
    if (modal) {
        modal.classList.remove("active");
        modal.style.display = "none";
    }
}
