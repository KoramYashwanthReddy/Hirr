const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/event-governance/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/contract-governance/style.css">',
        '<link rel="stylesheet" href="/app/admin/contract-governance/style.css">\n    <link rel="stylesheet" href="/app/admin/event-governance/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'event-governance'")) {
    indexHtml = indexHtml.replace(
        "'contract-governance': function() { if (typeof window.ensureContractGovernanceViewLoaded === 'function') window.ensureContractGovernanceViewLoaded(); else if (typeof window.loadContractGovernanceView === 'function') window.loadContractGovernanceView(); },",
        "'contract-governance': function() { if (typeof window.ensureContractGovernanceViewLoaded === 'function') window.ensureContractGovernanceViewLoaded(); else if (typeof window.loadContractGovernanceView === 'function') window.loadContractGovernanceView(); },\n                'event-governance': function() { if (typeof window.ensureEventGovernanceViewLoaded === 'function') window.ensureEventGovernanceViewLoaded(); else if (typeof window.loadEventGovernanceView === 'function') window.loadEventGovernanceView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-event-governance"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="event-governance" id="nav-event-governance" data-title="Event Contracts" data-route="/app/admin/event-governance" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>
                        <span>Event Governance</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="contract-governance" id="nav-contract-governance"',
        navItem + '                    <a class="admin-nav-item" data-view="contract-governance" id="nav-contract-governance"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-event-governance"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-contract-governance"></div>',
        '<div class="admin-view" id="view-contract-governance"></div>\n                <div class="admin-view" id="view-event-governance"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureEventGovernanceViewLoaded')) {
    const fnCode = `
export async function ensureEventGovernanceViewLoaded() {
    const container = document.getElementById('view-event-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.events-container')) {
        try {
            let res = await fetch('event-governance/index.html').then(r => r && r.ok ? r : fetch('admin/event-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/event-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initEventGovernanceCenter } = await import('./event-governance/script.js');
                if (typeof initEventGovernanceCenter === 'function') {
                    initEventGovernanceCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch event governance template:', e);
        }
    }
}
window.ensureEventGovernanceViewLoaded = ensureEventGovernanceViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

