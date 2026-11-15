const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/database-migrations/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/persistence-governance/style.css">',
        '<link rel="stylesheet" href="/app/admin/persistence-governance/style.css">\n    <link rel="stylesheet" href="/app/admin/database-migrations/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'database-migrations'")) {
    indexHtml = indexHtml.replace(
        "'persistence-governance': function() { if (typeof window.ensurePersistenceGovernanceViewLoaded === 'function') window.ensurePersistenceGovernanceViewLoaded(); else if (typeof window.loadPersistenceGovernanceView === 'function') window.loadPersistenceGovernanceView(); },",
        "'persistence-governance': function() { if (typeof window.ensurePersistenceGovernanceViewLoaded === 'function') window.ensurePersistenceGovernanceViewLoaded(); else if (typeof window.loadPersistenceGovernanceView === 'function') window.loadPersistenceGovernanceView(); },\n                'database-migrations': function() { if (typeof window.ensureDatabaseMigrationsViewLoaded === 'function') window.ensureDatabaseMigrationsViewLoaded(); else if (typeof window.loadDatabaseMigrationsView === 'function') window.loadDatabaseMigrationsView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-database-migrations"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="database-migrations" id="nav-database-migrations" data-title="Schema & Migrations" data-route="/app/admin/database-migrations" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 19.5v-15A2.5 2.5 0 0 1 6.5 2H20v20H6.5a2.5 2.5 0 0 1-2.5-2.5Z"/><path d="m9 9 3 3-3 3"/><path d="M13 15h4"/></svg>
                        <span>Schema & Migrations</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="persistence-governance" id="nav-persistence-governance"',
        navItem + '                    <a class="admin-nav-item" data-view="persistence-governance" id="nav-persistence-governance"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-database-migrations"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-persistence-governance"></div>',
        '<div class="admin-view" id="view-persistence-governance"></div>\n                <div class="admin-view" id="view-database-migrations"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureDatabaseMigrationsViewLoaded')) {
    const fnCode = `
export async function ensureDatabaseMigrationsViewLoaded() {
    const container = document.getElementById('view-database-migrations');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.migration-container')) {
        try {
            let res = await fetch('database-migrations/index.html').then(r => r && r.ok ? r : fetch('admin/database-migrations/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/database-migrations/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initMigrationGovernanceCenter } = await import('./database-migrations/script.js');
                if (typeof initMigrationGovernanceCenter === 'function') {
                    initMigrationGovernanceCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch database migrations template:', e);
        }
    }
}
window.ensureDatabaseMigrationsViewLoaded = ensureDatabaseMigrationsViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

