const fs = require('fs');
const path = require('path');

const indexHtmlPath = path.resolve('frontend/app/admin/index.html');
let indexHtml = fs.readFileSync(indexHtmlPath, 'utf8');

// 1. Add CSS stylesheet link if missing
if (!indexHtml.includes('/app/admin/gateway-control-center/style.css')) {
    indexHtml = indexHtml.replace(
        '<link rel="stylesheet" href="/app/admin/service-discovery/style.css">',
        '<link rel="stylesheet" href="/app/admin/service-discovery/style.css">\n    <link rel="stylesheet" href="/app/admin/gateway-control-center/style.css">'
    );
}

// 2. Add route function map entry if missing
if (!indexHtml.includes("'gateway-control-center'")) {
    indexHtml = indexHtml.replace(
        "'service-discovery': function() { if (typeof window.ensureServiceDiscoveryViewLoaded === 'function') window.ensureServiceDiscoveryViewLoaded(); else if (typeof window.loadServiceDiscoveryView === 'function') window.loadServiceDiscoveryView(); },",
        "'service-discovery': function() { if (typeof window.ensureServiceDiscoveryViewLoaded === 'function') window.ensureServiceDiscoveryViewLoaded(); else if (typeof window.loadServiceDiscoveryView === 'function') window.loadServiceDiscoveryView(); },\n                'gateway-control-center': function() { if (typeof window.ensureGatewayControlCenterViewLoaded === 'function') window.ensureGatewayControlCenterViewLoaded(); else if (typeof window.loadGatewayControlCenterView === 'function') window.loadGatewayControlCenterView(); },"
    );
}

// 3. Add sidebar navigation link if missing
if (!indexHtml.includes('id="nav-gateway-control-center"')) {
    const navItem = `                    <a class="admin-nav-item" data-view="gateway-control-center" id="nav-gateway-control-center" data-title="Gateway Control Center" data-route="/app/admin/gateway-control-center" href="javascript:void(0)">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"/><line x1="4" y1="22" x2="4" y2="15"/></svg>
                        <span>API Gateway</span>
                    </a>\n`;

    indexHtml = indexHtml.replace(
        '                    <a class="admin-nav-item" data-view="service-discovery" id="nav-service-discovery"',
        navItem + '                    <a class="admin-nav-item" data-view="service-discovery" id="nav-service-discovery"'
    );
}

// 4. Add view container if missing
if (!indexHtml.includes('id="view-gateway-control-center"')) {
    indexHtml = indexHtml.replace(
        '<div class="admin-view" id="view-service-discovery"></div>',
        '<div class="admin-view" id="view-service-discovery"></div>\n                <div class="admin-view" id="view-gateway-control-center"></div>'
    );
}

fs.writeFileSync(indexHtmlPath, indexHtml, 'utf8');
console.log('Successfully updated frontend/app/admin/index.html');

// 5. Update frontend/app/admin/script.js
const scriptJsPath = path.resolve('frontend/app/admin/script.js');
let scriptJs = fs.readFileSync(scriptJsPath, 'utf8');

if (!scriptJs.includes('ensureGatewayControlCenterViewLoaded')) {
    const fnCode = `
export async function ensureGatewayControlCenterViewLoaded() {
    const container = document.getElementById('view-gateway-control-center');
    if (!container) return;
    if (container.children.length === 0 || !document.querySelector('.gateway-dashboard-container')) {
        try {
            let res = await fetch('gateway-control-center/index.html').then(r => r && r.ok ? r : fetch('admin/gateway-control-center/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/gateway-control-center/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                container.innerHTML = text;
                const { initGatewayControlCenter } = await import('./gateway-control-center/script.js');
                if (typeof initGatewayControlCenter === 'function') {
                    initGatewayControlCenter();
                }
            }
        } catch (e) {
            console.warn('Could not fetch gateway control center template:', e);
        }
    }
}
window.ensureGatewayControlCenterViewLoaded = ensureGatewayControlCenterViewLoaded;
`;
    scriptJs += fnCode;
    fs.writeFileSync(scriptJsPath, scriptJs, 'utf8');
    console.log('Successfully updated frontend/app/admin/script.js');
}

