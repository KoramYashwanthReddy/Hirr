const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/event-delivery/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/database-migrations/style.css">',
        '<link rel="stylesheet" href="/app/admin/database-migrations/style.css">\n    <link rel="stylesheet" href="/app/admin/event-delivery/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'event-delivery'")) {
    indexHtml = indexHtml.replace(
        "'database-migrations': function() { if (typeof window.ensureDatabaseMigrationsViewLoaded === 'function') window.ensureDatabaseMigrationsViewLoaded(); else if (typeof window.loadDatabaseMigrationsView === 'function') window.loadDatabaseMigrationsView(); },",
        "'database-migrations': function() { if (typeof window.ensureDatabaseMigrationsViewLoaded === 'function') window.ensureDatabaseMigrationsViewLoaded(); else if (typeof window.loadDatabaseMigrationsView === 'function') window.loadDatabaseMigrationsView(); },\n                'event-delivery': function() { if (typeof window.ensureEventDeliveryViewLoaded === 'function') window.ensureEventDeliveryViewLoaded(); else if (typeof window.loadEventDeliveryView === 'function') window.loadEventDeliveryView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-event-delivery"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="event-delivery" id="nav-event-delivery" data-title="Event Delivery" data-route="/app/admin/event-delivery" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 12h-6l-2 3h-4l-2-3H2"/><path d="M5.45 5.11 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z"/></svg>
                        <span>Event Delivery</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="database-migrations" id="nav-database-migrations"',
        navItem + '                    <a class="admin-nav-item" data-view="database-migrations" id="nav-database-migrations"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-event-delivery"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-database-migrations"></div>',
        '<div class="admin-view" id="view-database-migrations"></div>\n                <div class="admin-view" id="view-event-delivery"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureEventDeliveryViewLoaded')) {
    const fnCode = `
export async function ensureEventDeliveryViewLoaded() {
    const container = document.getElementById('view-event-delivery');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.delivery-container')) {
        try {
            let res = await fetch('event-delivery/index.html').then(r => r && r.ok ? r : fetch('admin/event-delivery/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/event-delivery/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initReliableDeliveryCenter } = await import('./event-delivery/script.js');
                if (typeof initReliableDeliveryCenter === 'function') {
                    initReliableDeliveryCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch event delivery template:', e);
        }
    }
}
window.ensureEventDeliveryViewLoaded = ensureEventDeliveryViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

