const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/authorization-governance/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/support-identity/style.css">',
        '<link rel="stylesheet" href="/app/admin/support-identity/style.css">\n    <link rel="stylesheet" href="/app/admin/authorization-governance/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'authorization-governance'")) {
    indexHtml = indexHtml.replace(
        "'support-identity': function() { if (typeof window.ensureSupportIdentityViewLoaded === 'function') window.ensureSupportIdentityViewLoaded(); else if (typeof window.loadSupportIdentityView === 'function') window.loadSupportIdentityView(); },",
        "'support-identity': function() { if (typeof window.ensureSupportIdentityViewLoaded === 'function') window.ensureSupportIdentityViewLoaded(); else if (typeof window.loadSupportIdentityView === 'function') window.loadSupportIdentityView(); },\n                'authorization-governance': function() { if (typeof window.ensureAuthorizationGovernanceViewLoaded === 'function') window.ensureAuthorizationGovernanceViewLoaded(); else if (typeof window.loadAuthorizationGovernanceView === 'function') window.loadAuthorizationGovernanceView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-authorization-governance"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="authorization-governance" id="nav-authorization-governance" data-title="Authorization Policies" data-route="/app/admin/authorization-governance" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="m9 12 2 2 4-4"/></svg>
                        <span>Authorization Policies</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="event-delivery" id="nav-event-delivery"',
        navItem + '                    <a class="admin-nav-item" data-view="event-delivery" id="nav-event-delivery"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-authorization-governance"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-support-identity"></div>',
        '<div class="admin-view" id="view-support-identity"></div>\n                <div class="admin-view" id="view-authorization-governance"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureAuthorizationGovernanceViewLoaded')) {
    const fnCode = `
export async function ensureAuthorizationGovernanceViewLoaded() {
    const container = document.getElementById('view-authorization-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.auth-gov-container')) {
        try {
            let res = await fetch('authorization-governance/index.html').then(r => r && r.ok ? r : fetch('admin/authorization-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/authorization-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                await import('./authorization-governance/script.js');
            }
        } catch (e) {
            console.warn('Could not fetch authorization governance template:', e);
        }
    }
}
window.ensureAuthorizationGovernanceViewLoaded = ensureAuthorizationGovernanceViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

