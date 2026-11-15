const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/service-build-explorer/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/architecture-governance/style.css">',
        '<link rel="stylesheet" href="/app/admin/architecture-governance/style.css">\n    <link rel="stylesheet" href="/app/admin/service-build-explorer/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'service-build-explorer'")) {
    indexHtml = indexHtml.replace(
        "'architecture-governance': function() { if (typeof window.ensureArchitectureGovernanceViewLoaded === 'function') window.ensureArchitectureGovernanceViewLoaded(); else if (typeof window.loadArchitectureGovernanceView === 'function') window.loadArchitectureGovernanceView(); },",
        "'architecture-governance': function() { if (typeof window.ensureArchitectureGovernanceViewLoaded === 'function') window.ensureArchitectureGovernanceViewLoaded(); else if (typeof window.loadArchitectureGovernanceView === 'function') window.loadArchitectureGovernanceView(); },\n                'service-build-explorer': function() { if (typeof window.ensureServiceBuildExplorerViewLoaded === 'function') window.ensureServiceBuildExplorerViewLoaded(); else if (typeof window.loadServiceBuildExplorerView === 'function') window.loadServiceBuildExplorerView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-service-build-explorer"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="service-build-explorer" id="nav-service-build-explorer" data-title="Service Build Explorer" data-route="/app/admin/service-build-explorer" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z"/><polyline points="3.27 6.96 12 12.01 20.73 6.96"/><line x1="12" y1="22.08" x2="12" y2="12"/></svg>
                        <span>Build Explorer</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="architecture-governance" id="nav-architecture-governance"',
        navItem + '                    <a class="admin-nav-item" data-view="architecture-governance" id="nav-architecture-governance"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-service-build-explorer"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-architecture-governance"></div>',
        '<div class="admin-view" id="view-architecture-governance"></div>\n                <div class="admin-view" id="view-service-build-explorer"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureServiceBuildExplorerViewLoaded')) {
    const fnCode = `
export async function ensureServiceBuildExplorerViewLoaded() {
    const container = document.getElementById('view-service-build-explorer');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.sbe-container')) {
        try {
            let res = await fetch('service-build-explorer/index.html').then(r => r && r.ok ? r : fetch('admin/service-build-explorer/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/service-build-explorer/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                if (window.ServiceBuildExplorer && typeof window.ServiceBuildExplorer.init === 'function') {
                    window.ServiceBuildExplorer.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch service build explorer template:', e);
        }
    }
}
window.ensureServiceBuildExplorerViewLoaded = ensureServiceBuildExplorerViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

