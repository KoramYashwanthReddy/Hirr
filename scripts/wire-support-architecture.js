const fs = require('fs');

function updateAdminIndex() {
    const p = 'frontend/app/admin/index.html';
    let c = fs.readFileSync(p, 'utf8');

    // 1. CSS
    const cssTarget = '/app/admin/support-requirements/style.css">';
    const cssIdx = c.indexOf(cssTarget);
    if (cssIdx !== -1 && !c.includes('support-architecture/style.css')) {
        const ins = cssIdx + cssTarget.length;
        c = c.slice(0, ins) + '\n    <link rel="stylesheet" href="/app/admin/support-architecture/style.css">' + c.slice(ins);
    }

    // 2. fnMap
    const fnTarget = "'support-requirements': function()";
    const fnIdx = c.indexOf(fnTarget);
    if (fnIdx !== -1 && !c.includes("'support-architecture':")) {
        const lineEnd = c.indexOf('\n', fnIdx);
        c = c.slice(0, lineEnd + 1) + "                'support-architecture': function() { if (typeof window.ensureSupportArchitectureViewLoaded === 'function') window.ensureSupportArchitectureViewLoaded(); else if (typeof window.loadSupportArchitectureView === 'function') window.loadSupportArchitectureView(); },\n" + c.slice(lineEnd + 1);
    }

    // 3. Navigation
    const navTarget = 'id="nav-support-requirements"';
    const navIdx = c.indexOf(navTarget);
    if (navIdx !== -1 && !c.includes('id="nav-support-architecture"')) {
        const aEnd = c.indexOf('</a>', navIdx) + 4;
        const navBlock = '\n                    <a class="admin-nav-item" data-view="support-architecture" id="nav-support-architecture" data-title="Support Architecture" data-route="/app/admin/support-architecture" href="javascript:void(0)">\n                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polygon points="12 2 2 7 12 12 22 7 12 2"/><polyline points="2 17 12 22 22 17"/><polyline points="2 12 12 17 22 12"/></svg>\n                        Support Architecture\n                    </a>';
        c = c.slice(0, aEnd) + navBlock + c.slice(aEnd);
    }

    // 4. View container
    const viewTarget = 'id="view-support-requirements"></div>';
    const viewIdx = c.indexOf(viewTarget);
    if (viewIdx !== -1 && !c.includes('id="view-support-architecture"')) {
        const vEnd = viewIdx + viewTarget.length;
        c = c.slice(0, vEnd) + '\n                <div class="admin-view" id="view-support-architecture"></div>' + c.slice(vEnd);
    }

    fs.writeFileSync(p, c, 'utf8');
    console.log('Successfully updated admin index.html');
}

function updateAdminScript() {
    const p = 'frontend/app/admin/script.js';
    let c = fs.readFileSync(p, 'utf8');
    if (!c.includes('ensureSupportArchitectureViewLoaded')) {
        const addition = `
export async function ensureSupportArchitectureViewLoaded() {
    const container = document.getElementById('view-support-architecture');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('support-architecture-root')) {
        try {
            let res = await fetch('support-architecture/index.html').then(r => r && r.ok ? r : fetch('admin/support-architecture/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/support-architecture/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-support-architecture') || doc.querySelector('#support-architecture-root');
                container.innerHTML = viewEl ? (viewEl.id === 'view-support-architecture' ? viewEl.innerHTML : viewEl.outerHTML) : text;
                if (window.SupportArchitectureDashboard && typeof window.SupportArchitectureDashboard.init === 'function') {
                    window.SupportArchitectureDashboard.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch support architecture template:', e);
        }
    }
}
window.ensureSupportArchitectureViewLoaded = ensureSupportArchitectureViewLoaded;
`;
        c += addition;
        fs.writeFileSync(p, c, 'utf8');
        console.log('Successfully updated admin script.js');
    }
}

updateAdminIndex();
updateAdminScript();

