const fs = require('fs');

function updateAdminIndex() {
    const p = 'frontend/app/admin/index.html';
    let c = fs.readFileSync(p, 'utf8');

    // 1. CSS
    const cssTarget = '/app/admin/support-architecture/style.css">';
    const cssIdx = c.indexOf(cssTarget);
    if (cssIdx !== -1 && !c.includes('service-matrix/style.css')) {
        const ins = cssIdx + cssTarget.length;
        c = c.slice(0, ins) + '\n    <link rel="stylesheet" href="/app/admin/service-matrix/style.css">' + c.slice(ins);
    }

    // 2. fnMap
    const fnTarget = "'support-architecture': function()";
    const fnIdx = c.indexOf(fnTarget);
    if (fnIdx !== -1 && !c.includes("'service-matrix':")) {
        const lineEnd = c.indexOf('\n', fnIdx);
        c = c.slice(0, lineEnd + 1) + "                'service-matrix': function() { if (typeof window.ensureServiceMatrixViewLoaded === 'function') window.ensureServiceMatrixViewLoaded(); else if (typeof window.loadServiceMatrixView === 'function') window.loadServiceMatrixView(); },\n" + c.slice(lineEnd + 1);
    }

    // 3. Navigation
    const navTarget = 'id="nav-support-architecture"';
    const navIdx = c.indexOf(navTarget);
    if (navIdx !== -1 && !c.includes('id="nav-service-matrix"')) {
        const aEnd = c.indexOf('</a>', navIdx) + 4;
        const navBlock = '\n                    <a class="admin-nav-item" data-view="service-matrix" id="nav-service-matrix" data-title="Service Matrix" data-route="/app/admin/service-matrix" href="javascript:void(0)">\n                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/></svg>\n                        Service Matrix & Ownership\n                    </a>';
        c = c.slice(0, aEnd) + navBlock + c.slice(aEnd);
    }

    // 4. View container
    const viewTarget = 'id="view-support-architecture"></div>';
    const viewIdx = c.indexOf(viewTarget);
    if (viewIdx !== -1 && !c.includes('id="view-service-matrix"')) {
        const vEnd = viewIdx + viewTarget.length;
        c = c.slice(0, vEnd) + '\n                <div class="admin-view" id="view-service-matrix"></div>' + c.slice(vEnd);
    }

    fs.writeFileSync(p, c, 'utf8');
    console.log('Successfully wired service-matrix in admin index.html');
}

function updateAdminScript() {
    const p = 'frontend/app/admin/script.js';
    let c = fs.readFileSync(p, 'utf8');
    if (!c.includes('ensureServiceMatrixViewLoaded')) {
        const addition = `
export async function ensureServiceMatrixViewLoaded() {
    const container = document.getElementById('view-service-matrix');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('service-matrix-root')) {
        try {
            let res = await fetch('service-matrix/index.html').then(r => r && r.ok ? r : fetch('admin/service-matrix/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/service-matrix/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-service-matrix') || doc.querySelector('#service-matrix-root');
                container.innerHTML = viewEl ? (viewEl.id === 'view-service-matrix' ? viewEl.innerHTML : viewEl.outerHTML) : text;
                if (window.ServiceMatrixDashboard && typeof window.ServiceMatrixDashboard.init === 'function') {
                    window.ServiceMatrixDashboard.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch service matrix template:', e);
        }
    }
}
window.ensureServiceMatrixViewLoaded = ensureServiceMatrixViewLoaded;
`;
        c += addition;
        fs.writeFileSync(p, c, 'utf8');
        console.log('Successfully wired service-matrix in admin script.js');
    }
}

updateAdminIndex();
updateAdminScript();

