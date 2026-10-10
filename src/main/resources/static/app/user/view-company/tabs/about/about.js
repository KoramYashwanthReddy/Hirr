/* ==========================================================================
   Company Detailed About View Module JS
   File: /app/user/view-company/tabs/about/about.js
   ========================================================================== */

export function renderAboutTab(company) {
    if (!company) return;

    const missionEl = document.getElementById('co-about-mission');
    const descEl = document.getElementById('co-about-full-desc');
    const hqEl = document.getElementById('co-about-hq');
    const foundedEl = document.getElementById('co-about-founded');
    const sizeEl = document.getElementById('co-about-size');
    const specEl = document.getElementById('co-about-specialties');

    if (missionEl && company.tagline) {
        missionEl.textContent = `\u201C${company.tagline}\u201D`;
    }

    if (descEl && company.description) {
        descEl.textContent = company.description;
    }

    if (hqEl && company.headquarters) {
        hqEl.textContent = company.headquarters;
    }

    if (foundedEl && company.foundedOnFormatted) {
        foundedEl.textContent = company.foundedOnFormatted;
    }

    if (sizeEl && company.companySize) {
        sizeEl.textContent = company.companySize;
    }

    if (specEl && company.specialties) {
        specEl.textContent = company.specialties;
    }
}
