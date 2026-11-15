const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/contract-governance/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/deployment-center/style.css">',
        '<link rel="stylesheet" href="/app/admin/deployment-center/style.css">\n    <link rel="stylesheet" href="/app/admin/contract-governance/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'contract-governance'")) {
    indexHtml = indexHtml.replace(
        "'deployment-center': function() { if (typeof window.ensureDeploymentCenterViewLoaded === 'function') window.ensureDeploymentCenterViewLoaded(); else if (typeof window.loadDeploymentCenterView === 'function') window.loadDeploymentCenterView(); },",
        "'deployment-center': function() { if (typeof window.ensureDeploymentCenterViewLoaded === 'function') window.ensureDeploymentCenterViewLoaded(); else if (typeof window.loadDeploymentCenterView === 'function') window.loadDeploymentCenterView(); },\n                'contract-governance': function() { if (typeof window.ensureContractGovernanceViewLoaded === 'function') window.ensureContractGovernanceViewLoaded(); else if (typeof window.loadContractGovernanceView === 'function') window.loadContractGovernanceView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-contract-governance"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="contract-governance" id="nav-contract-governance" data-title="API Contracts" data-route="/app/admin/contract-governance" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                        <span>API Contracts</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="deployment-center" id="nav-deployment-center"',
        navItem + '                    <a class="admin-nav-item" data-view="deployment-center" id="nav-deployment-center"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-contract-governance"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-deployment-center"></div>',
        '<div class="admin-view" id="view-deployment-center"></div>\n                <div class="admin-view" id="view-contract-governance"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureContractGovernanceViewLoaded')) {
    const fnCode = `
export async function ensureContractGovernanceViewLoaded() {
    const container = document.getElementById('view-contract-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.contracts-container')) {
        try {
            let res = await fetch('contract-governance/index.html').then(r => r && r.ok ? r : fetch('admin/contract-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/contract-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initContractGovernanceCenter } = await import('./contract-governance/script.js');
                if (typeof initContractGovernanceCenter === 'function') {
                    initContractGovernanceCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch contract governance template:', e);
        }
    }
}
window.ensureContractGovernanceViewLoaded = ensureContractGovernanceViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

