const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/support-identity/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/event-delivery/style.css">',
        '<link rel="stylesheet" href="/app/admin/event-delivery/style.css">\n    <link rel="stylesheet" href="/app/admin/support-identity/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'support-identity'")) {
    indexHtml = indexHtml.replace(
        "'event-delivery': function() { if (typeof window.ensureEventDeliveryViewLoaded === 'function') window.ensureEventDeliveryViewLoaded(); else if (typeof window.loadEventDeliveryView === 'function') window.loadEventDeliveryView(); },",
        "'event-delivery': function() { if (typeof window.ensureEventDeliveryViewLoaded === 'function') window.ensureEventDeliveryViewLoaded(); else if (typeof window.loadEventDeliveryView === 'function') window.loadEventDeliveryView(); },\n                'support-identity': function() { if (typeof window.ensureSupportIdentityViewLoaded === 'function') window.ensureSupportIdentityViewLoaded(); else if (typeof window.loadSupportIdentityView === 'function') window.loadSupportIdentityView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-support-identity"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="support-identity" id="nav-support-identity" data-title="Support Identity" data-route="/app/admin/support-identity" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                        <span>Support Identity</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="event-delivery" id="nav-event-delivery"',
        navItem + '                    <a class="admin-nav-item" data-view="event-delivery" id="nav-event-delivery"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-support-identity"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-event-delivery"></div>',
        '<div class="admin-view" id="view-event-delivery"></div>\n                <div class="admin-view" id="view-support-identity"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureSupportIdentityViewLoaded')) {
    const fnCode = `
export async function ensureSupportIdentityViewLoaded() {
    const container = document.getElementById('view-support-identity');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.identity-container')) {
        try {
            let res = await fetch('support-identity/index.html').then(r => r && r.ok ? r : fetch('admin/support-identity/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/support-identity/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initSupportIdentityCenter } = await import('./support-identity/script.js');
                if (typeof initSupportIdentityCenter === 'function') {
                    initSupportIdentityCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch support identity template:', e);
        }
    }
}
window.ensureSupportIdentityViewLoaded = ensureSupportIdentityViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

