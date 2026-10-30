import { TEMPLATE_DATA } from './template-view.data.js';

let activeTemplateKey = 'executive-modern';

export function openTemplateViewModal(templateKey = 'executive-modern') {
    let backdrop = document.getElementById('tv-modal-backdrop');
    if (!backdrop) {
        createModalDOM();
        backdrop = document.getElementById('tv-modal-backdrop');
    }
    
    activeTemplateKey = templateKey;
    populateTemplateData(templateKey);
    backdrop.classList.add('active');
    document.body.style.overflow = 'hidden';
}

export function closeTemplateViewModal() {
    const backdrop = document.getElementById('tv-modal-backdrop');
    if (backdrop) {
        backdrop.classList.remove('active');
        document.body.style.overflow = '';
    }
}

function populateTemplateData(key) {
    activeTemplateKey = key;
    const data = TEMPLATE_DATA[key] || TEMPLATE_DATA['executive-modern'];
    
    // Header & Title
    const nameEl = document.getElementById('tv-template-name');
    if (nameEl) nameEl.textContent = data.name;

    const scoreEl = document.getElementById('tv-ats-score-val');
    if (scoreEl) scoreEl.textContent = data.score;

    // Document Data
    const docName = document.getElementById('tv-doc-name');
    if (docName) docName.textContent = data.candidateName;

    const docRole = document.getElementById('tv-doc-role');
    if (docRole) docRole.textContent = data.roleTitle;
}

function createModalDOM() {
    const div = document.createElement('div');
    div.innerHTML = `
    <div class="tv-modal-backdrop" id="tv-modal-backdrop">
        <div class="tv-modal-container">
            <header class="tv-modal-header">
                <div class="tv-modal-header-left">
                    <h2 class="tv-modal-title" id="tv-template-name">Executive Modern</h2>
                    <span class="tv-modal-badge">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><polyline points="9 12 11 14 15 10"/></svg>
                        <span>99.4% Parse Verified</span>
                    </span>
                </div>
                <div class="tv-modal-header-actions">
                    <button class="tv-btn-use-template" id="tv-use-template-btn">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 11 12 14 22 4"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11"/></svg>
                        <span>Use This Template</span>
                    </button>
                    <button class="tv-btn-close" id="tv-close-btn" title="Close Preview">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
                    </button>
                </div>
            </header>

            <div class="tv-modal-body">
                <div class="tv-preview-col">
                    <article class="tv-resume-sheet" id="tv-resume-sheet">
                        <div class="tv-doc-header">
                            <div>
                                <h1 class="tv-doc-name" id="tv-doc-name">Yashwanth R.</h1>
                                <p class="tv-doc-role" id="tv-doc-role">Staff Distributed Systems &amp; Platform Architect</p>
                            </div>
                            <div class="tv-doc-contacts">
                                <div>San Francisco, CA • US Citizen</div>
                                <div>+1 (415) 892-4190</div>
                                <div><a href="mailto:yashwanth.r@example.com">yashwanth.r@example.com</a></div>
                            </div>
                        </div>

                        <div class="tv-doc-links-bar">
                            <span>linkedin.com/in/yashwanth-r</span>
                            <span>•</span>
                            <span>github.com/yashwanth-sys</span>
                            <span>•</span>
                            <span>yashwanth.dev</span>
                        </div>

                        <section class="tv-doc-sec">
                            <h2 class="tv-doc-sec-title">EXECUTIVE SUMMARY</h2>
                            <p class="tv-doc-summary">
                                Staff Platform Architect with <strong>9+ years</strong> architecting fault-tolerant cloud-native distributed backends and high-throughput microservices. Proven engineering track record delivering <strong>99.999% uptime SLAs</strong> across multi-region infrastructure handling <strong>450k+ requests/sec</strong>. Deep expertise in event streaming topologies, gRPC contracts, Kubernetes platform orchestration, and cutting multi-million cloud egress footprints.
                            </p>
                        </section>

                        <section class="tv-doc-sec">
                            <h2 class="tv-doc-sec-title">CORE TECHNICAL COMPETENCIES</h2>
                            <div class="tv-doc-skills-grid">
                                <span class="tv-doc-skill-chip">Distributed Systems (Raft, Paxos)</span>
                                <span class="tv-doc-skill-chip">High-Throughput Go &amp; Rust</span>
                                <span class="tv-doc-skill-chip">Kubernetes &amp; Envoy Service Mesh</span>
                                <span class="tv-doc-skill-chip">Apache Kafka &amp; Flink Streaming</span>
                                <span class="tv-doc-skill-chip">AWS / GCP Cloud Topologies</span>
                                <span class="tv-doc-skill-chip">gRPC, Protobuf &amp; Wire Protocols</span>
                                <span class="tv-doc-skill-chip">Distributed Database Sharding</span>
                                <span class="tv-doc-skill-chip">OpenTelemetry &amp; Chaos Engineering</span>
                            </div>
                        </section>

                        <section class="tv-doc-sec">
                            <h2 class="tv-doc-sec-title">LEADERSHIP &amp; PROFESSIONAL EXPERIENCE</h2>
                            <div class="tv-doc-exp-item">
                                <div class="tv-doc-exp-header">
                                    <span class="tv-doc-exp-title">Staff Distributed Systems Architect</span>
                                    <span class="tv-doc-exp-date">2022 &ndash; Present</span>
                                </div>
                                <div class="tv-doc-exp-sub">
                                    <span>Apex Cloud Platform Infrastructure</span>
                                    <span>San Francisco, CA</span>
                                </div>
                                <ul class="tv-doc-bullets">
                                    <li>Architected next-generation global streaming mesh processing <strong>450k+ req/sec</strong> with p99 latency contained below 18ms across 4 AWS geographic regions.</li>
                                    <li>Restructured inter-pod networking and serialized protobuf streaming, yielding <strong>$420,000 annual cloud bandwidth savings</strong>.</li>
                                    <li>Mentored a core organization of 28 backend engineers, establishing cross-region disaster recovery protocols and automated chaos testing pipelines.</li>
                                </ul>
                            </div>

                            <div class="tv-doc-exp-item">
                                <div class="tv-doc-exp-header">
                                    <span class="tv-doc-exp-title">Senior Distributed Systems Engineer</span>
                                    <span class="tv-doc-exp-date">2019 &ndash; 2022</span>
                                </div>
                                <div class="tv-doc-exp-sub">
                                    <span>ScaleNet Global Networks</span>
                                    <span>San Jose, CA</span>
                                </div>
                                <ul class="tv-doc-bullets">
                                    <li>Designed high-concurrency event ingestion platform handling 2.4 billion daily telemetry datapoints.</li>
                                    <li>Optimized JVM garbage collection and Go runtime locks to reduce tail latency by 42%.</li>
                                </ul>
                            </div>
                        </section>
                    </article>
                </div>

                <aside class="tv-sidebar-col">
                    <div class="tv-card-ats">
                        <div class="tv-ats-header-row">
                            <h3 class="tv-card-label">ATS COMPATIBILITY</h3>
                            <div class="tv-ats-check-circle">
                                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                            </div>
                        </div>
                        <div class="tv-ats-score-row">
                            <span class="tv-ats-big-score" id="tv-ats-score-val">99.4%</span>
                            <span class="tv-ats-match-badge">High Match</span>
                        </div>
                        <div class="tv-progress-list">
                            <div>
                                <div class="tv-progress-item-label">
                                    <span>Oracle Taleo Enterprise</span>
                                    <span>99.8%</span>
                                </div>
                                <div class="tv-progress-track">
                                    <div class="tv-progress-fill" style="width: 99.8%;"></div>
                                </div>
                            </div>
                            <div>
                                <div class="tv-progress-item-label">
                                    <span>Workday Recruiting</span>
                                    <span>99.2%</span>
                                </div>
                                <div class="tv-progress-track">
                                    <div class="tv-progress-fill" style="width: 99.2%;"></div>
                                </div>
                            </div>
                            <div>
                                <div class="tv-progress-item-label">
                                    <span>Greenhouse &amp; Lever</span>
                                    <span>100%</span>
                                </div>
                                <div class="tv-progress-track">
                                    <div class="tv-progress-fill green" style="width: 100%;"></div>
                                </div>
                            </div>
                        </div>
                    </div>

                    <div class="tv-card-why">
                        <h3 class="tv-card-why-title">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/></svg>
                            <span>WHY RECRUITERS LOVE IT</span>
                        </h3>
                        <div class="tv-reasons-list">
                            <div class="tv-reason-item">
                                <div class="tv-reason-icon">
                                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                                </div>
                                <div><strong>High-density single page layout:</strong> Zero whitespace wastage; ensures complete recruiter review within 6.2s.</div>
                            </div>
                            <div class="tv-reason-item">
                                <div class="tv-reason-icon">
                                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                                </div>
                                <div><strong>Optimized for OCR &amp; parsing engines:</strong> Clean linear AST tags bypass table parsing corruptions.</div>
                            </div>
                            <div class="tv-reason-item">
                                <div class="tv-reason-icon">
                                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                                </div>
                                <div><strong>Clean typographic rhythm:</strong> Engineered with Inter font glyphs tested for perfect kerning and legibility.</div>
                            </div>
                        </div>
                    </div>

                    <div class="tv-card-role">
                        <div class="tv-role-header">
                            <div class="tv-role-title-wrap">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="#0A66C2" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><circle cx="12" cy="12" r="6"/><circle cx="12" cy="12" r="2"/></svg>
                                <span>Target Role Match</span>
                            </div>
                            <span class="tv-role-badge">5 of 5 Matched</span>
                        </div>
                        <p class="tv-benchmark-text">Benchmark Profile: <strong>Lead Distributed Systems Engineer</strong></p>
                        <div class="tv-matched-skills">
                            <span class="tv-matched-chip">
                                <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                                <span>Golang / Rust</span>
                            </span>
                            <span class="tv-matched-chip">
                                <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                                <span>Kubernetes</span>
                            </span>
                            <span class="tv-matched-chip">
                                <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                                <span>Distributed Systems</span>
                            </span>
                            <span class="tv-matched-chip">
                                <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                                <span>Microservices</span>
                            </span>
                            <span class="tv-matched-chip">
                                <svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                                <span>Cloud Native</span>
                            </span>
                        </div>
                    </div>
                </aside>
            </div>
        </div>
    </div>
    `;

    document.body.appendChild(div.firstElementChild);

    // Wire Close & Action Events
    const backdrop = document.getElementById('tv-modal-backdrop');
    const closeBtn = document.getElementById('tv-close-btn');
    const useBtn = document.getElementById('tv-use-template-btn');

    if (useBtn) {
        useBtn.addEventListener('click', () => {
            closeTemplateViewModal();
            window.location.href = `/app/user/template-edit/template-edit.html?template=${activeTemplateKey}`;
        });
    }

    if (closeBtn) {
        closeBtn.addEventListener('click', closeTemplateViewModal);
    }

    if (backdrop) {
        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) closeTemplateViewModal();
        });
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') closeTemplateViewModal();
    });
}

function initTemplateView() {
    const backdrop = document.getElementById('tv-modal-backdrop');
    const closeBtn = document.getElementById('tv-close-btn');

    if (closeBtn) {
        closeBtn.addEventListener('click', closeTemplateViewModal);
    }
    if (backdrop) {
        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) closeTemplateViewModal();
        });
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') closeTemplateViewModal();
    });

    const params = new URLSearchParams(window.location.search);
    const tplKey = params.get('template') || 'executive-modern';
    populateTemplateData(tplKey);
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initTemplateView);
} else {
    initTemplateView();
}
