const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/persistence-governance/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/event-governance/style.css">',
        '<link rel="stylesheet" href="/app/admin/event-governance/style.css">\n    <link rel="stylesheet" href="/app/admin/persistence-governance/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'persistence-governance'")) {
    indexHtml = indexHtml.replace(
        "'event-governance': function() { if (typeof window.ensureEventGovernanceViewLoaded === 'function') window.ensureEventGovernanceViewLoaded(); else if (typeof window.loadEventGovernanceView === 'function') window.loadEventGovernanceView(); },",
        "'event-governance': function() { if (typeof window.ensureEventGovernanceViewLoaded === 'function') window.ensureEventGovernanceViewLoaded(); else if (typeof window.loadEventGovernanceView === 'function') window.loadEventGovernanceView(); },\n                'persistence-governance': function() { if (typeof window.ensurePersistenceGovernanceViewLoaded === 'function') window.ensurePersistenceGovernanceViewLoaded(); else if (typeof window.loadPersistenceGovernanceView === 'function') window.loadPersistenceGovernanceView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-persistence-governance"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="persistence-governance" id="nav-persistence-governance" data-title="Data Ownership" data-route="/app/admin/persistence-governance" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><ellipse cx="12" cy="5" rx="9" ry="3"/><path d="M21 12c0 1.66-4 3-9 3s-9-1.34-9-3"/><path d="M3 5v14c0 1.66 4 3 9 3s9-1.34 9-3V5"/></svg>
                        <span>Data Ownership</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="event-governance" id="nav-event-governance"',
        navItem + '                    <a class="admin-nav-item" data-view="event-governance" id="nav-event-governance"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-persistence-governance"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-event-governance"></div>',
        '<div class="admin-view" id="view-event-governance"></div>\n                <div class="admin-view" id="view-persistence-governance"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensurePersistenceGovernanceViewLoaded')) {
    const fnCode = `
export async function ensurePersistenceGovernanceViewLoaded() {
    const container = document.getElementById('view-persistence-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.persistence-container')) {
        try {
            let res = await fetch('persistence-governance/index.html').then(r => r && r.ok ? r : fetch('admin/persistence-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/persistence-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initPersistenceGovernanceCenter } = await import('./persistence-governance/script.js');
                if (typeof initPersistenceGovernanceCenter === 'function') {
                    initPersistenceGovernanceCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch persistence governance template:', e);
        }
    }
}
window.ensurePersistenceGovernanceViewLoaded = ensurePersistenceGovernanceViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

