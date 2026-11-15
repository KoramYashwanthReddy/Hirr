const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/configuration-governance/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/service-build-explorer/style.css">',
        '<link rel="stylesheet" href="/app/admin/service-build-explorer/style.css">\n    <link rel="stylesheet" href="/app/admin/configuration-governance/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'configuration-governance'")) {
    indexHtml = indexHtml.replace(
        "'service-build-explorer': function() { if (typeof window.ensureServiceBuildExplorerViewLoaded === 'function') window.ensureServiceBuildExplorerViewLoaded(); else if (typeof window.loadServiceBuildExplorerView === 'function') window.loadServiceBuildExplorerView(); },",
        "'service-build-explorer': function() { if (typeof window.ensureServiceBuildExplorerViewLoaded === 'function') window.ensureServiceBuildExplorerViewLoaded(); else if (typeof window.loadServiceBuildExplorerView === 'function') window.loadServiceBuildExplorerView(); },\n                'configuration-governance': function() { if (typeof window.ensureConfigurationGovernanceViewLoaded === 'function') window.ensureConfigurationGovernanceViewLoaded(); else if (typeof window.loadConfigurationGovernanceView === 'function') window.loadConfigurationGovernanceView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-configuration-governance"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="configuration-governance" id="nav-configuration-governance" data-title="Configuration Governance" data-route="/app/admin/configuration-governance" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                        <span>Config Governance</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="service-build-explorer" id="nav-service-build-explorer"',
        navItem + '                    <a class="admin-nav-item" data-view="service-build-explorer" id="nav-service-build-explorer"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-configuration-governance"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-service-build-explorer"></div>',
        '<div class="admin-view" id="view-service-build-explorer"></div>\n                <div class="admin-view" id="view-configuration-governance"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureConfigurationGovernanceViewLoaded')) {
    const fnCode = `
export async function ensureConfigurationGovernanceViewLoaded() {
    const container = document.getElementById('view-configuration-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.cgc-container')) {
        try {
            let res = await fetch('configuration-governance/index.html').then(r => r && r.ok ? r : fetch('admin/configuration-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/configuration-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                if (window.ConfigurationGovernanceCenter && typeof window.ConfigurationGovernanceCenter.init === 'function') {
                    window.ConfigurationGovernanceCenter.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch configuration governance template:', e);
        }
    }
}
window.ensureConfigurationGovernanceViewLoaded = ensureConfigurationGovernanceViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

