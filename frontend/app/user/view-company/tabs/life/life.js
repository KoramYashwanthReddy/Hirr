/* ==========================================================================
   Company Life Tab Module JS
   File: /app/user/view-company/tabs/life/life.js
   ========================================================================== */

import { viewCompanyApi } from '../../view-company.api.js';

export async function renderLifeTab(company) {
    if (!company) return;

    const name = company.name || 'Company';
    const titleEl = document.getElementById('co-life-tab-title');
    const subtitleEl = document.getElementById('co-life-tab-subtitle');
    const overviewEl = document.getElementById('co-life-company-overview');
    const galleryEl = document.getElementById('co-life-photo-gallery');
    const emptyEl = document.getElementById('co-life-media-empty');

    if (titleEl) {
        titleEl.textContent = `Life at ${name}: Workplace & Culture`;
    }

    if (subtitleEl) {
        if (company.tagline) {
            subtitleEl.textContent = `“${company.tagline}” — Discover our workplace environment and employer community.`;
        } else {
            subtitleEl.textContent = `Discover how teams collaborate, innovate, and thrive at ${name}.`;
        }
    }

    if (overviewEl) {
        if (company.description) {
            overviewEl.textContent = company.description;
        } else {
            overviewEl.textContent = `${name} is an active employer committed to building a diverse and collaborative workplace.`;
        }
    }

    // Fetch and render real company media gallery
    const companyId = company.companyId || company.id;
    if (companyId && galleryEl) {
        const mediaList = await viewCompanyApi.getCompanyMedia(companyId);
        if (mediaList && mediaList.length > 0) {
            if (emptyEl) emptyEl.style.display = 'none';
            galleryEl.style.display = 'flex';
            galleryEl.innerHTML = mediaList.map((item, idx) => {
                const title = escapeHtml(item.title || `${name} Workplace`);
                const desc = escapeHtml(item.description || '');
                const url = escapeHtml(item.mediaUrl);
                const isLarge = idx === 0;
                const itemClass = isLarge ? 'co-gallery-item-large' : 'co-gallery-item-small';

                return `
                    <div class="${itemClass}" style="flex:${isLarge ? '1 1 100%' : '1 1 calc(50% - 10px)'}; min-width:240px; border-radius:8px; overflow:hidden; position:relative; box-shadow:0 1px 3px rgba(0,0,0,0.08);">
                        <img src="${url}" class="co-gallery-img" alt="${title}" style="width:100%; height:220px; object-fit:cover; display:block;" onerror="this.parentElement.style.display='none'">
                        ${title ? `<div class="co-gallery-caption" style="position:absolute; bottom:0; left:0; right:0; background:linear-gradient(transparent, rgba(0,0,0,0.75)); color:#FFF; padding:8px 12px; font-size:0.82rem;">${title}</div>` : ''}
                    </div>
                `;
            }).join('');
        } else {
            galleryEl.innerHTML = '';
            galleryEl.style.display = 'none';
            if (emptyEl) emptyEl.style.display = 'block';
        }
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
