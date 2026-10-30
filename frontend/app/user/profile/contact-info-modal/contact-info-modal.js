/**
 * Contact Info View Modal Controller
 * File: src/main/resources/static/app/user/profile/contact-info-modal/contact-info-modal.js
 */

import { openEditContactInfoModal } from '../edit-contact-info-modal/edit-contact-info-modal.js';

let isModalLoaded = false;

export let currentContactData = {
    profileUrl: "",
    email: "",
    phone: "",
    phoneType: "Mobile",
    address: "",
    birthdayMonth: "",
    birthdayDay: "",
    websites: [],
    instantMessaging: []
};

/**
 * Parse raw websiteUrl and websiteType strings into an array of { url, name } objects.
 */
export function parseWebsites(rawUrl, rawType) {
    if (!rawUrl || !String(rawUrl).trim()) return [];
    const trimmedUrl = String(rawUrl).trim();
    if (trimmedUrl.startsWith('[')) {
        try {
            const parsed = JSON.parse(trimmedUrl);
            if (Array.isArray(parsed)) {
                return parsed.map(item => {
                    if (typeof item === 'string') return { url: item, name: 'Personal' };
                    return { url: item.url || '', name: item.name || 'Personal' };
                }).filter(w => Boolean(w.url));
            }
        } catch (e) {}
    }
    const urls = trimmedUrl.split(/\s*\|\s*/);
    const types = rawType ? String(rawType).trim().split(/\s*\|\s*/) : [];
    return urls.map((url, idx) => {
        const u = url.trim();
        if (!u) return null;
        const name = (types[idx] || types[0] || 'Personal').trim();
        return { url: u, name: name };
    }).filter(Boolean);
}

/**
 * Parse raw instant messaging string into an array of { service, handle } objects.
 */
export function parseInstantMessaging(rawIm) {
    if (!rawIm || !String(rawIm).trim()) return [];
    const trimmed = String(rawIm).trim();
    if (trimmed.startsWith('[')) {
        try {
            const parsed = JSON.parse(trimmed);
            if (Array.isArray(parsed)) {
                return parsed.map(item => {
                    if (typeof item === 'string') return { service: 'Skype', handle: item };
                    return { service: item.service || 'Skype', handle: item.handle || '' };
                }).filter(m => Boolean(m.handle));
            }
        } catch (e) {}
    }
    const items = trimmed.split(/\s*\|\s*|\s*;\s*/);
    return items.map(item => {
        const str = item.trim();
        if (!str) return null;
        const colonIdx = str.indexOf(':');
        if (colonIdx > 0) {
            const svc = str.substring(0, colonIdx).trim();
            const hdl = str.substring(colonIdx + 1).trim();
            if (hdl) return { service: svc, handle: hdl };
        }
        const parenMatch = str.match(/^(.+?)\s*\((.+?)\)$/);
        if (parenMatch) {
            return { service: parenMatch[2].trim(), handle: parenMatch[1].trim() };
        }
        return { service: 'Skype', handle: str };
    }).filter(Boolean);
}

/**
 * Serialize an array of { url, name } into { websiteUrl, websiteType }
 */
export function serializeWebsites(websites) {
    if (!websites || websites.length === 0) {
        return { websiteUrl: '', websiteType: '' };
    }
    const valid = websites.filter(w => w && w.url && w.url.trim());
    if (valid.length === 0) {
        return { websiteUrl: '', websiteType: '' };
    }
    const urls = valid.map(w => w.url.trim());
    const types = valid.map(w => (w.name || 'Personal').trim());
    return {
        websiteUrl: urls.join(' | '),
        websiteType: types.join(' | ')
    };
}

/**
 * Serialize an array of { service, handle } into formatted string
 */
export function serializeInstantMessaging(imList) {
    if (!imList || imList.length === 0) return '';
    const valid = imList.filter(m => m && m.handle && m.handle.trim());
    if (valid.length === 0) return '';
    return valid.map(m => `${(m.service || 'Skype').trim()}: ${m.handle.trim()}`).join(' | ');
}

/**
 * Synchronize full profile data from API or cache into contact data state
 */
export function syncContactInfoFromProfile(profileData) {
    if (!profileData) return;

    const email = profileData.email || profileData.username || '';
    const customUrl = profileData.customUrl || '';
    const nameSlug = profileData.fullName
        ? profileData.fullName.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/(^-|-$)/g, '')
        : (profileData.firstName ? profileData.firstName.toLowerCase() : 'user');
    const profileSlug = customUrl || nameSlug;
    const fullProfileUrl = `hirrapp.com/in/${profileSlug}`;

    const locParts = [profileData.city, profileData.state, profileData.country]
        .map(s => (s ? s.trim() : ''))
        .filter(Boolean);
    const address = profileData.address || locParts.join(', ');

    const websites = parseWebsites(profileData.websiteUrl, profileData.websiteType);
    const instantMessaging = parseInstantMessaging(profileData.instantMessaging);

    currentContactData = {
        profileUrl: fullProfileUrl,
        email: email,
        phone: profileData.phone || '',
        phoneType: profileData.phoneType || 'Mobile',
        address: address,
        birthdayMonth: profileData.birthdayMonth || '',
        birthdayDay: profileData.birthdayDay || '',
        websites: websites,
        instantMessaging: instantMessaging
    };

    renderContactInfoData();
}

export async function initContactInfoModal() {
    console.log("[Contact Info Modal] Initializing...");
    await ensureContactInfoHtmlLoaded();
    bindContactInfoEvents();
}

async function ensureContactInfoHtmlLoaded() {
    const container = document.getElementById("pf-contact-info-modal-container");
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) {
        bindContactInfoEvents();
        return;
    }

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

    if (!modal.dataset.bound) {
        modal.dataset.bound = "true";
        modal.addEventListener("click", (e) => {
            if (e.target === modal) {
                closeContactInfoModal();
            }
        });
    }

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
    bindContactInfoEvents();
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
    // 1. Profile Link
    const profileItem = document.getElementById("ci-profile-item");
    const profileVal = document.getElementById("ci-profile-url-val");
    if (profileItem && profileVal) {
        const rawPUrl = currentContactData.profileUrl || 'hirrapp.com';
        const fullPUrl = rawPUrl.startsWith('http') ? rawPUrl : `https://${rawPUrl}`;
        profileVal.textContent = rawPUrl.replace(/^https?:\/\//i, '');
        profileVal.href = fullPUrl;
    }

    // 2. Email
    const emailItem = document.getElementById("ci-email-item");
    const emailVal = document.getElementById("ci-email-val");
    if (emailItem && emailVal) {
        if (currentContactData.email && currentContactData.email.trim()) {
            emailItem.style.display = "flex";
            emailVal.textContent = currentContactData.email.trim();
            emailVal.href = `mailto:${currentContactData.email.trim()}`;
        } else {
            emailItem.style.display = "none";
        }
    }

    // 3. Phone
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

    // 4. Address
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

    // 5. Birthday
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

    // 6. Websites
    const websitesItem = document.getElementById("ci-websites-item");
    const websitesList = document.getElementById("ci-websites-list");
    if (websitesItem && websitesList) {
        const validWebsites = (currentContactData.websites || []).filter(w => w && w.url && w.url.trim());
        if (validWebsites.length > 0) {
            websitesItem.style.display = "flex";
            websitesList.innerHTML = validWebsites.map(w => {
                const rawUrl = w.url.trim();
                const fullUrl = rawUrl.startsWith('http') ? rawUrl : `https://${rawUrl}`;
                const displayUrl = rawUrl.replace(/^https?:\/\//i, '');
                const typeText = w.name && w.name.trim() ? `<span class="ci-type-text">(${escapeHtml(w.name.trim())})</span>` : '';
                return `<div class="ci-sub-entry"><a href="${fullUrl}" target="_blank" rel="noopener noreferrer" class="ci-link" title="${escapeHtml(fullUrl)}">${escapeHtml(displayUrl)}</a>${typeText}</div>`;
            }).join('');
        } else {
            websitesItem.style.display = "none";
        }
    }

    // 7. Instant Messaging
    const imItem = document.getElementById("ci-im-item");
    const imList = document.getElementById("ci-im-list");
    if (imItem && imList) {
        const validIm = (currentContactData.instantMessaging || []).filter(m => m && m.handle && m.handle.trim());
        if (validIm.length > 0) {
            imItem.style.display = "flex";
            imList.innerHTML = validIm.map(m => {
                const handle = escapeHtml(m.handle.trim());
                const service = escapeHtml((m.service || 'Skype').trim());
                return `<div class="ci-sub-entry"><span class="ci-text"><strong>${service}:</strong> ${handle}</span></div>`;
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
