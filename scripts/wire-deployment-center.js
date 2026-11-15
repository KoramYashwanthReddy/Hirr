const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/deployment-center/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/gateway-control-center/style.css">',
        '<link rel="stylesheet" href="/app/admin/gateway-control-center/style.css">\n    <link rel="stylesheet" href="/app/admin/deployment-center/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'deployment-center'")) {
    indexHtml = indexHtml.replace(
        "'gateway-control-center': function() { if (typeof window.ensureGatewayControlCenterViewLoaded === 'function') window.ensureGatewayControlCenterViewLoaded(); else if (typeof window.loadGatewayControlCenterView === 'function') window.loadGatewayControlCenterView(); },",
        "'gateway-control-center': function() { if (typeof window.ensureGatewayControlCenterViewLoaded === 'function') window.ensureGatewayControlCenterViewLoaded(); else if (typeof window.loadGatewayControlCenterView === 'function') window.loadGatewayControlCenterView(); },\n                'deployment-center': function() { if (typeof window.ensureDeploymentCenterViewLoaded === 'function') window.ensureDeploymentCenterViewLoaded(); else if (typeof window.loadDeploymentCenterView === 'function') window.loadDeploymentCenterView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-deployment-center"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="deployment-center" id="nav-deployment-center" data-title="Deployment Center" data-route="/app/admin/deployment-center" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z"/><polyline points="3.27 6.96 12 12.01 20.73 6.96"/><line x1="12" y1="22.08" x2="12" y2="12"/></svg>
                        <span>Deployment Baseline</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="gateway-control-center" id="nav-gateway-control-center"',
        navItem + '                    <a class="admin-nav-item" data-view="gateway-control-center" id="nav-gateway-control-center"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-deployment-center"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-gateway-control-center"></div>',
        '<div class="admin-view" id="view-gateway-control-center"></div>\n                <div class="admin-view" id="view-deployment-center"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureDeploymentCenterViewLoaded')) {
    const fnCode = `
export async function ensureDeploymentCenterViewLoaded() {
    const container = document.getElementById('view-deployment-center');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.deployment-container')) {
        try {
            let res = await fetch('deployment-center/index.html').then(r => r && r.ok ? r : fetch('admin/deployment-center/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/deployment-center/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initDeploymentCenter } = await import('./deployment-center/script.js');
                if (typeof initDeploymentCenter === 'function') {
                    initDeploymentCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch deployment center template:', e);
        }
    }
}
window.ensureDeploymentCenterViewLoaded = ensureDeploymentCenterViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

