/* ==========================================================================
   Company Life Tab Module JS
   File: /app/user/view-company/tabs/life/life.js
   ========================================================================== */

export function renderLifeTab(company) {
    if (!company) return;

    const name = company.name || 'Google';
    const titleEl = document.getElementById('co-life-tab-title');
    const subtitleEl = document.getElementById('co-life-tab-subtitle');
    const quoteText = document.getElementById('co-life-quote-text');
    const quoteAuthor = document.getElementById('co-life-quote-author');

    if (titleEl) {
        titleEl.textContent = `Life at ${name}: Innovation, Inclusion & Workplace`;
    }

    if (subtitleEl) {
        subtitleEl.textContent = `Explore how engineers, designers, researchers, and project leads collaborate globally at ${name} to solve complex software challenges while thriving in an empowering environment.`;
    }

    if (quoteText) {
        quoteText.textContent = `“At ${name}, we believe innovation flourishes when diverse perspectives come together to tackle world-scale engineering challenges with autonomy, psychological safety, and creative freedom.”`;
    }

    if (quoteAuthor) {
        quoteAuthor.innerHTML = `&mdash; Executive Leadership &bull; ${name}`;
    }
}
