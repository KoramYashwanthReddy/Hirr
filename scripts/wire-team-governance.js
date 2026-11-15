const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/team-governance/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/authorization-governance/style.css">',
        '<link rel="stylesheet" href="/app/admin/authorization-governance/style.css">\n    <link rel="stylesheet" href="/app/admin/team-governance/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'team-governance'")) {
    indexHtml = indexHtml.replace(
        "'authorization-governance': function() { if (typeof window.ensureAuthorizationGovernanceViewLoaded === 'function') window.ensureAuthorizationGovernanceViewLoaded(); else if (typeof window.loadAuthorizationGovernanceView === 'function') window.loadAuthorizationGovernanceView(); },",
        "'authorization-governance': function() { if (typeof window.ensureAuthorizationGovernanceViewLoaded === 'function') window.ensureAuthorizationGovernanceViewLoaded(); else if (typeof window.loadAuthorizationGovernanceView === 'function') window.loadAuthorizationGovernanceView(); },\n                'team-governance': function() { if (typeof window.ensureTeamGovernanceViewLoaded === 'function') window.ensureTeamGovernanceViewLoaded(); else if (typeof window.loadTeamGovernanceView === 'function') window.loadTeamGovernanceView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-team-governance"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="team-governance" id="nav-team-governance" data-title="Support Teams" data-route="/app/admin/team-governance" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                        <span>Support Teams</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="event-delivery" id="nav-event-delivery"',
        navItem + '                    <a class="admin-nav-item" data-view="event-delivery" id="nav-event-delivery"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-team-governance"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-authorization-governance"></div>',
        '<div class="admin-view" id="view-authorization-governance"></div>\n                <div class="admin-view" id="view-team-governance"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureTeamGovernanceViewLoaded')) {
    const fnCode = `
export async function ensureTeamGovernanceViewLoaded() {
    const container = document.getElementById('view-team-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.team-gov-container')) {
        try {
            let res = await fetch('team-governance/index.html').then(r => r && r.ok ? r : fetch('admin/team-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/team-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                await import('./team-governance/script.js');
            }
        } catch (e) {
            console.warn('Could not fetch team governance template:', e);
        }
    }
}
window.ensureTeamGovernanceViewLoaded = ensureTeamGovernanceViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

