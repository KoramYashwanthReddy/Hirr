const fs = require('fs');

function updateAdminIndex() {
    const p = 'frontend/app/admin/index.html';
    let c = fs.readFileSync(p, 'utf8');

    // 1. CSS
    const cssTarget = '/app/admin/service-matrix/style.css">';
    const cssIdx = c.indexOf(cssTarget);
    if (cssIdx !== -1 && !c.includes('architecture-governance/style.css')) {
        const ins = cssIdx + cssTarget.length;
        c = c.slice(0, ins) + '\n    <link rel="stylesheet" href="/app/admin/architecture-governance/style.css">' + c.slice(ins);
    }

    // 2. fnMap
    const fnTarget = "'service-matrix': function()";
    const fnIdx = c.indexOf(fnTarget);
    if (fnIdx !== -1 && !c.includes("'architecture-governance':")) {
        const lineEnd = c.indexOf('\n', fnIdx);
        c = c.slice(0, lineEnd + 1) + "                'architecture-governance': function() { if (typeof window.ensureArchitectureGovernanceViewLoaded === 'function') window.ensureArchitectureGovernanceViewLoaded(); else if (typeof window.loadArchitectureGovernanceView === 'function') window.loadArchitectureGovernanceView(); },\n" + c.slice(lineEnd + 1);
    }

    // 3. Navigation
    const navTarget = 'id="nav-service-matrix"';
    const navIdx = c.indexOf(navTarget);
    if (navIdx !== -1 && !c.includes('id="nav-architecture-governance"')) {
        const aEnd = c.indexOf('</a>', navIdx) + 4;
        const navBlock = '\n                    <a class="admin-nav-item" data-view="architecture-governance" id="nav-architecture-governance" data-title="Architecture Governance" data-route="/app/admin/architecture-governance" href="javascript:void(0)">\n                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><polyline points="9 11 12 14 22 4"/></svg>\n                        Governance & Readiness\n                    </a>';
        c = c.slice(0, aEnd) + navBlock + c.slice(aEnd);
    }

    // 4. View container
    const viewTarget = 'id="view-service-matrix"></div>';
    const viewIdx = c.indexOf(viewTarget);
    if (viewIdx !== -1 && !c.includes('id="view-architecture-governance"')) {
        const vEnd = viewIdx + viewTarget.length;
        c = c.slice(0, vEnd) + '\n                <div class="admin-view" id="view-architecture-governance"></div>' + c.slice(vEnd);
    }

    fs.writeFileSync(p, c, 'utf8');
    console.log('Successfully wired architecture-governance in admin index.html');
}

function updateAdminScript() {
    const p = 'frontend/app/admin/script.js';
    let c = fs.readFileSync(p, 'utf8');
    if (!c.includes('ensureArchitectureGovernanceViewLoaded')) {
        const addition = `
export async function ensureArchitectureGovernanceViewLoaded() {
    const container = document.getElementById('view-architecture-governance');
    if (!container) return;
    if (container.children.length === 0 || !document.getElementById('architecture-governance-root')) {
        try {
            let res = await fetch('architecture-governance/index.html').then(r => r && r.ok ? r : fetch('admin/architecture-governance/index.html')).catch(() => null);
            if (!res || !res.ok) res = await fetch('/app/admin/architecture-governance/index.html').catch(() => null);
            if (res && res.ok) {
                const text = await res.text();
                const parser = new DOMParser();
                const doc = parser.parseFromString(text, 'text/html');
                const viewEl = doc.querySelector('#view-architecture-governance') || doc.querySelector('#architecture-governance-root');
                container.innerHTML = viewEl ? (viewEl.id === 'view-architecture-governance' ? viewEl.innerHTML : viewEl.outerHTML) : text;
                if (window.ArchitectureGovernanceDashboard && typeof window.ArchitectureGovernanceDashboard.init === 'function') {
                    window.ArchitectureGovernanceDashboard.init();
                }
            }
        } catch (e) {
            console.warn('Could not fetch architecture governance template:', e);
        }
    }
}
window.ensureArchitectureGovernanceViewLoaded = ensureArchitectureGovernanceViewLoaded;
`;
        c += addition;
        fs.writeFileSync(p, c, 'utf8');
        console.log('Successfully wired architecture-governance in admin script.js');
    }
}

updateAdminIndex();
updateAdminScript();

