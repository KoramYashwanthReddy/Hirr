/* ==========================================================================
   Company Detailed About View Module JS
   File: /app/user/view-company/tabs/about/about.js
   ========================================================================== */

export function renderAboutTab(company) {
    if (!company) return;

    const missionBox = document.getElementById('co-about-mission-box');
    const missionEl = document.getElementById('co-about-mission');
    const descEl = document.getElementById('co-about-full-desc');
    const hqEl = document.getElementById('co-about-hq');
    const foundedEl = document.getElementById('co-about-founded');
    const sizeEl = document.getElementById('co-about-size');
    const typeEl = document.getElementById('co-about-type');
    const industryEl = document.getElementById('co-about-industry');
    const industryBadge = document.getElementById('co-about-industry-badge');
    const websiteVal = document.getElementById('co-about-website-val');

    if (company.tagline) {
        if (missionBox) missionBox.style.display = 'block';
        if (missionEl) missionEl.textContent = `\u201C${company.tagline}\u201D`;
    } else {
        if (missionBox) missionBox.style.display = 'none';
    }

    if (descEl) {
        descEl.textContent = company.description || 'No detailed organization description provided yet.';
    }

    if (hqEl) {
        hqEl.textContent = company.headquarters || [company.city, company.state, company.country].filter(Boolean).join(', ') || 'Global';
    }

    if (foundedEl) {
        foundedEl.textContent = company.foundedYear || company.foundedOnFormatted || '—';
    }

    if (sizeEl) {
        sizeEl.textContent = company.companySize || '—';
    }

    if (typeEl) {
        typeEl.textContent = company.companyType || 'Privately Held';
    }

    if (industryEl) {
        industryEl.textContent = company.industry || 'Technology & Services';
    }

    if (industryBadge) {
        industryBadge.textContent = company.industry || 'Organization Overview';
    }

    if (websiteVal) {
        if (company.website) {
            const url = company.website.startsWith('http') ? company.website : `https://${company.website}`;
            websiteVal.innerHTML = `<a href="${escapeHtml(url)}" target="_blank" rel="noopener noreferrer" style="color:var(--co-primary, #2563EB); font-weight:500;">${escapeHtml(company.website)} ↗</a>`;
        } else {
            websiteVal.textContent = '—';
        }
    }

    // Social Links
    renderSocialLinks(company);

    // Contact Info
    renderContactInfo(company);
}

function renderSocialLinks(company) {
    const socialSec = document.getElementById('about-sec-social');
    const socialGrid = document.getElementById('co-about-social-grid');
    if (!socialSec || !socialGrid) return;

    const channels = [
        { name: 'LinkedIn', url: company.linkedinUrl, icon: '<svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor"><path d="M19 3a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h14m-.5 15.5v-5.3a3.26 3.26 0 0 0-3.26-3.26c-.85 0-1.84.52-2.28 1.3v-1.11h-2.79v8.37h2.79v-4.93c0-.77.62-1.4 1.39-1.4a1.4 1.4 0 0 1 1.4 1.4v4.93h2.75M6.46 10.9v8.37H9.2V10.9H6.46M7.83 6.45a1.64 1.64 0 1 0 0 3.28 1.64 1.64 0 0 0 0-3.28Z"/></svg>' },
        { name: 'X / Twitter', url: company.twitterUrl, icon: '<svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor"><path d="M18.244 2.25h3.308l-7.227 8.26 8.502 11.24H16.17l-5.214-6.817L4.99 21.75H1.68l7.73-8.835L1.254 2.25H8.08l4.713 6.231zm-1.161 17.52h1.833L7.084 4.126H5.117z"/></svg>' },
        { name: 'GitHub', url: company.githubUrl, icon: '<svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor"><path d="M12 2A10 10 0 0 0 2 12c0 4.42 2.87 8.17 6.84 9.5.5.08.66-.23.66-.5v-1.69c-2.77.6-3.36-1.34-3.36-1.34-.46-1.16-1.11-1.47-1.11-1.47-.91-.62.07-.6.07-.6 1 .07 1.53 1.03 1.53 1.03.87 1.52 2.34 1.07 2.91.83.1-.65.35-1.09.63-1.34-2.22-.25-4.55-1.11-4.55-4.92 0-1.11.38-2 1.03-2.71-.1-.25-.45-1.29.1-2.64 0 0 .84-.27 2.75 1.02.79-.22 1.65-.33 2.5-.33.85 0 1.71.11 2.5.33 1.91-1.29 2.75-1.02 2.75-1.02.55 1.35.2 2.39.1 2.64.65.71 1.03 1.6 1.03 2.71 0 3.82-2.34 4.66-4.57 4.91.36.31.69.92.69 1.85V21c0 .27.16.59.67.5C19.14 20.16 22 16.42 22 12A10 10 0 0 0 12 2z"/></svg>' },
        { name: 'Instagram', url: company.instagramUrl, icon: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="2" width="20" height="20" rx="5" ry="5"/><path d="M16 11.37A4 4 0 1 1 12.63 8 4 4 0 0 1 16 11.37z"/><line x1="17.5" y1="6.5" x2="17.51" y2="6.5"/></svg>' },
        { name: 'YouTube', url: company.youtubeUrl, icon: '<svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor"><path d="M23.498 6.186a3.016 3.016 0 0 0-2.122-2.136C19.505 3.545 12 3.545 12 3.545s-7.505 0-9.377.505A3.017 3.017 0 0 0 .502 6.186C0 8.07 0 12 0 12s0 3.93.502 5.814a3.016 3.016 0 0 0 2.122 2.136c1.871.505 9.376.505 9.376.505s7.505 0 9.377-.505a3.015 3.015 0 0 0 2.122-2.136C24 15.93 24 12 24 12s0-3.93-.502-5.814zM9.545 15.568V8.432L15.818 12l-6.273 3.568z"/></svg>' },
        { name: 'Facebook', url: company.facebookUrl, icon: '<svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor"><path d="M18 2h-3a5 5 0 0 0-5 5v3H7v4h3v8h4v-8h3l1-4h-4V7a1 1 0 0 1 1-1h3z"/></svg>' }
    ].filter(c => c.url && c.url.trim().length > 0);

    if (channels.length === 0) {
        socialSec.style.display = 'none';
        socialGrid.innerHTML = '';
        return;
    }

    socialSec.style.display = 'block';
    socialGrid.innerHTML = channels.map(c => {
        const rawUrl = c.url.trim();
        const safeUrl = rawUrl.startsWith('http') ? rawUrl : `https://${rawUrl}`;
        return `
            <a href="${escapeHtml(safeUrl)}" target="_blank" rel="noopener noreferrer" class="co-social-btn" style="display:inline-flex; align-items:center; gap:8px; padding:8px 14px; border:1px solid #E2E8F0; border-radius:6px; font-size:0.84rem; color:#334155; text-decoration:none; background:#FFF; transition:all 0.15s ease;">
                <span style="color:var(--co-primary, #2563EB);">${c.icon}</span>
                <span>${escapeHtml(c.name)}</span>
            </a>
        `;
    }).join('');
}

function renderContactInfo(company) {
    const contactSec = document.getElementById('about-sec-contact');
    const emailBox = document.getElementById('co-box-email');
    const phoneBox = document.getElementById('co-box-phone');
    const emailVal = document.getElementById('co-about-email-val');
    const phoneVal = document.getElementById('co-about-phone-val');

    let hasContact = false;

    if (company.email && emailBox && emailVal) {
        emailBox.style.display = 'block';
        emailVal.innerHTML = `<a href="mailto:${escapeHtml(company.email)}" style="color:var(--co-primary, #2563EB);">${escapeHtml(company.email)}</a>`;
        hasContact = true;
    } else if (emailBox) {
        emailBox.style.display = 'none';
    }

    if (company.phone && phoneBox && phoneVal) {
        phoneBox.style.display = 'block';
        phoneVal.innerHTML = `<a href="tel:${escapeHtml(company.phone)}" style="color:var(--co-primary, #2563EB);">${escapeHtml(company.phone)}</a>`;
        hasContact = true;
    } else if (phoneBox) {
        phoneBox.style.display = 'none';
    }

    if (contactSec) {
        contactSec.style.display = hasContact ? 'block' : 'none';
    }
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
