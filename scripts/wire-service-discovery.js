const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/service-discovery/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/configuration-governance/style.css">',
        '<link rel="stylesheet" href="/app/admin/configuration-governance/style.css">\n    <link rel="stylesheet" href="/app/admin/service-discovery/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'service-discovery'")) {
    indexHtml = indexHtml.replace(
        "'configuration-governance': function() { if (typeof window.ensureConfigurationGovernanceViewLoaded === 'function') window.ensureConfigurationGovernanceViewLoaded(); else if (typeof window.loadConfigurationGovernanceView === 'function') window.loadConfigurationGovernanceView(); },",
        "'configuration-governance': function() { if (typeof window.ensureConfigurationGovernanceViewLoaded === 'function') window.ensureConfigurationGovernanceViewLoaded(); else if (typeof window.loadConfigurationGovernanceView === 'function') window.loadConfigurationGovernanceView(); },\n                'service-discovery': function() { if (typeof window.ensureServiceDiscoveryViewLoaded === 'function') window.ensureServiceDiscoveryViewLoaded(); else if (typeof window.loadServiceDiscoveryView === 'function') window.loadServiceDiscoveryView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-service-discovery"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="service-discovery" id="nav-service-discovery" data-title="Service Discovery" data-route="/app/admin/service-discovery" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="2" y1="12" x2="22" y2="12"/><path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"/></svg>
                        <span>Discovery &amp; Comms</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="configuration-governance" id="nav-configuration-governance"',
        navItem + '                    <a class="admin-nav-item" data-view="configuration-governance" id="nav-configuration-governance"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-service-discovery"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-configuration-governance"></div>',
        '<div class="admin-view" id="view-configuration-governance"></div>\n                <div class="admin-view" id="view-service-discovery"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureServiceDiscoveryViewLoaded')) {
    const fnCode = `
export async function ensureServiceDiscoveryViewLoaded() {
    const container = document.getElementById('view-service-discovery');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.sdc-container')) {
        try {
            let res = await fetch('service-discovery/index.html').then(r => r && r.ok ? r : fetch('admin/service-discovery/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/service-discovery/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                if (window.ServiceDiscoveryCenter && typeof window.ServiceDiscoveryCenter.init === 'function') {
                    window.ServiceDiscoveryCenter.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch service discovery template:', e);
        }
    }
}
window.ensureServiceDiscoveryViewLoaded = ensureServiceDiscoveryViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

