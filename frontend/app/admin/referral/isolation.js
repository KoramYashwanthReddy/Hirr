/**
 * HirrApp Multi-Tenant Referral Isolation & Database Security Enforcement UI Controller (Module 06)
 * Renders the 8-table ownership & RLS classification matrix, PostgreSQL composite FK & RLS telemetry,
 * tenant context verification, company switcher cache invalidation guard, and boundary simulator.
 */

import { referralIsolationApi } from './isolation.api.js';
import { referralTenantGuard } from './referral-client.js';

export const FALLBACK_ISOLATION_OVERVIEW = {
    isolationStatus: 'ENFORCED',
    totalReferralTables: 8,
    tenantOwnedTablesCount: 5,
    platformScopedTablesCount: 3,
    compositeForeignKeyCount: 4,
    rlsEnabledTablesCount: 5,
    rlsPolicyCount: 8,
    applicationLayerGuardActive: true,
    repositoryCompanyScopedQueriesActive: true,
    databaseRlsConfigured: true,
    backgroundTaskTenantPropagationActive: true,
    tenantResolutionHierarchy: [
        '1. Validated Path Variable (/api/v1/referrals/company/{companyId}/... or /companies/{companyId}/...)',
        '2. Validated X-Company-ID Request Header (verified against active CompanyMember record)',
        '3. Explicit Service Method Tenant Parameter (validated via ReferralTenantIsolationService)',
        '4. Background Event / Job Payload Tenant Context (re-validated against DB state before execution)'
    ],
    enforcementLayers: [
        'Layer 1 — HTTP Filter & Path Guard: TenantContextFilter + TenantAuthorizationServiceImpl verify active CompanyMember and CompanyStatus == ACTIVE',
        'Layer 2 — Service Boundary & Fail-Closed Guard: ReferralTenantIsolationService + TenantDataIsolationGuard.assertStrictBelongsToTenant',
        'Layer 3 — Repository Query Layer: All tenant-owned queries require both (id, companyId) via findByIdAndCompanyId / findByCompanyId',
        'Layer 4 — Relational Composite Foreign Keys: Child tables enforce (parent_id, company_id) FKs preventing cross-tenant parent-child linking',
        'Layer 5 — PostgreSQL Row-Level Security (RLS): 8 RLS policies bound to hyrrapp.current_tenant_id, current_user_id, and current_is_platform_admin'
    ]
};

export const FALLBACK_OWNERSHIP_MATRIX = [
    {
        tableName: 'company_referral_policies',
        entityClassName: 'CompanyReferralPolicy',
        ownershipCategory: 'TENANT_OWNED',
        tenantKeyColumn: 'company_id (NOT NULL, UNIQUE)',
        personalOwnerColumn: null,
        compositeUniqueKeys: ['uk_company_referral_policies_company (company_id)'],
        compositeForeignKeys: ['fk_ref_policy_company (company_id -> companies.id)'],
        tenantScopedIndexes: ['idx_ref_policy_company_enabled (company_id, referral_program_enabled)'],
        rlsEnabled: true,
        rlsPolicyName: 'rls_company_referral_policies_tenant_isolation',
        repositoryIsolationPattern: 'findByCompanyId(companyId), findByIdAndCompanyId(id, companyId)',
        isolationGuarantee: 'Strictly 1 policy row per company; cross-tenant read/update blocked at service, repository, and RLS layers.'
    },
    {
        tableName: 'referral_campaigns',
        entityClassName: 'ReferralCampaign',
        ownershipCategory: 'TENANT_OWNED',
        tenantKeyColumn: 'company_id (NOT NULL)',
        personalOwnerColumn: null,
        compositeUniqueKeys: ['uk_ref_camp_id_company (id, company_id)', 'uk_ref_camp_company_code (company_id, campaign_code)'],
        compositeForeignKeys: ['fk_ref_campaign_company (company_id -> companies.id)', 'fk_ref_campaign_policy (policy_id -> company_referral_policies.id)'],
        tenantScopedIndexes: ['idx_ref_camp_company_status (company_id, status)', 'idx_ref_camp_company_job (company_id, job_id)', 'idx_ref_camp_company_created (company_id, created_at DESC)'],
        rlsEnabled: true,
        rlsPolicyName: 'rls_referral_campaigns_tenant_isolation',
        repositoryIsolationPattern: 'findByIdAndCompanyId(id, companyId), findByCompanyId(companyId, pageable), findByIdInAndCompanyId(ids, companyId)',
        isolationGuarantee: 'Composite unique key (id, company_id) anchors downstream child FKs; jobPosting.companyId verified before campaign creation.'
    },
    {
        tableName: 'referral_links',
        entityClassName: 'ReferralLink',
        ownershipCategory: 'TENANT_OWNED',
        tenantKeyColumn: 'company_id (NOT NULL)',
        personalOwnerColumn: 'referrer_user_id (NOT NULL)',
        compositeUniqueKeys: ['uk_ref_link_id_company (id, company_id)', 'uk_ref_link_token (referral_token)'],
        compositeForeignKeys: ['fk_ref_link_company (company_id -> companies.id)', 'fk_ref_link_campaign_tenant ((campaign_id, company_id) -> referral_campaigns(id, company_id))'],
        tenantScopedIndexes: ['idx_ref_link_company_campaign (company_id, campaign_id)', 'idx_ref_link_company_referrer (company_id, referrer_user_id)', 'idx_ref_link_company_created (company_id, created_at DESC)'],
        rlsEnabled: true,
        rlsPolicyName: 'rls_referral_links_tenant_isolation + rls_referral_links_personal_select',
        repositoryIsolationPattern: 'findByIdAndCompanyId(id, companyId), findByIdAndReferrerUserId(id, referrerUserId), findByCompanyIdAndCampaignId(companyId, campaignId)',
        isolationGuarantee: 'Composite FK guarantees referral_links.company_id == referral_campaigns.company_id; personal SELECT allowed only for owner referrer_user_id.'
    },
    {
        tableName: 'referral_submissions',
        entityClassName: 'ReferralSubmission',
        ownershipCategory: 'TENANT_OWNED',
        tenantKeyColumn: 'company_id (NOT NULL)',
        personalOwnerColumn: 'referrer_user_id (NOT NULL)',
        compositeUniqueKeys: ['uk_ref_sub_id_company (id, company_id)', 'uk_ref_sub_company_idempotency (company_id, idempotency_key)'],
        compositeForeignKeys: [
            'fk_ref_sub_company (company_id -> companies.id)',
            'fk_ref_sub_campaign_tenant ((campaign_id, company_id) -> referral_campaigns(id, company_id))',
            'fk_ref_sub_link_tenant ((referral_link_id, company_id) -> referral_links(id, company_id))'
        ],
        tenantScopedIndexes: ['idx_ref_sub_company_status (company_id, status)', 'idx_ref_sub_company_job (company_id, job_id)', 'idx_ref_sub_company_cand_email (company_id, lower(candidate_email))', 'idx_ref_sub_company_created (company_id, created_at DESC)'],
        rlsEnabled: true,
        rlsPolicyName: 'rls_referral_submissions_tenant_isolation + rls_referral_submissions_personal_select',
        repositoryIsolationPattern: 'findByIdAndCompanyId(id, companyId), findByCompanyId(companyId, pageable), findByIdInAndCompanyId(ids, companyId)',
        isolationGuarantee: 'Dual composite FKs guarantee submission, campaign, and link all belong to identical company_id; candidate deduplication is strictly per-tenant.'
    },
    {
        tableName: 'referral_reward_eligibilities',
        entityClassName: 'ReferralRewardEligibility',
        ownershipCategory: 'TENANT_OWNED',
        tenantKeyColumn: 'company_id (NOT NULL)',
        personalOwnerColumn: 'referrer_user_id (NOT NULL)',
        compositeUniqueKeys: ['uk_ref_rew_submission (referral_submission_id)'],
        compositeForeignKeys: [
            'fk_ref_rew_company (company_id -> companies.id)',
            'fk_ref_rew_submission_tenant ((referral_submission_id, company_id) -> referral_submissions(id, company_id))'
        ],
        tenantScopedIndexes: ['idx_ref_rew_company_status (company_id, eligibility_status)', 'idx_ref_rew_company_referrer (company_id, referrer_user_id)', 'idx_ref_rew_company_created (company_id, created_at DESC)'],
        rlsEnabled: true,
        rlsPolicyName: 'rls_referral_reward_eligibilities_tenant_isolation + rls_referral_reward_eligibilities_personal_select',
        repositoryIsolationPattern: 'findByIdAndCompanyId(id, companyId), findByReferralSubmissionIdAndCompanyId(submissionId, companyId), findByIdAndReferrerUserId(id, referrerUserId)',
        isolationGuarantee: 'Composite FK guarantees reward eligibility record always matches parent referral submission company_id.'
    },
    {
        tableName: 'referral_architecture_components',
        entityClassName: 'ReferralArchitectureComponent',
        ownershipCategory: 'PLATFORM_SCOPED',
        tenantKeyColumn: 'NONE (Platform Metadata)',
        personalOwnerColumn: null,
        compositeUniqueKeys: ['uk_ref_arch_component_code (component_code)'],
        compositeForeignKeys: [],
        tenantScopedIndexes: [],
        rlsEnabled: false,
        rlsPolicyName: 'NONE (Governed by @PreAuthorize ADMIN/SUPER_ADMIN)',
        repositoryIsolationPattern: 'Platform-only metadata repository',
        isolationGuarantee: 'Restricted to platform administrators; contains zero tenant business records.'
    },
    {
        tableName: 'referral_audit_findings',
        entityClassName: 'ReferralAuditFinding',
        ownershipCategory: 'PLATFORM_SCOPED',
        tenantKeyColumn: 'NONE (Platform Audit Log)',
        personalOwnerColumn: null,
        compositeUniqueKeys: ['uk_ref_audit_finding_code (finding_code)'],
        compositeForeignKeys: [],
        tenantScopedIndexes: [],
        rlsEnabled: false,
        rlsPolicyName: 'NONE (Governed by @PreAuthorize ADMIN/SUPER_ADMIN)',
        repositoryIsolationPattern: 'Platform-only audit repository',
        isolationGuarantee: 'Restricted to platform administrators; tracks architectural readiness findings.'
    },
    {
        tableName: 'referral_schema_migrations',
        entityClassName: 'ReferralSchemaMigration (DDL Ledger)',
        ownershipCategory: 'PLATFORM_SCOPED',
        tenantKeyColumn: 'NONE (Platform Schema Ledger)',
        personalOwnerColumn: null,
        compositeUniqueKeys: ['uk_ref_schema_mig_version (migration_version)'],
        compositeForeignKeys: [],
        tenantScopedIndexes: [],
        rlsEnabled: false,
        rlsPolicyName: 'NONE (Read-only DDL version ledger)',
        repositoryIsolationPattern: 'JdbcTemplate read-only inspection',
        isolationGuarantee: 'Tracks versioned SQL migrations (V165_0, V165_1, V166_1); contains zero tenant data.'
    }
];

let matrixState = [...FALLBACK_OWNERSHIP_MATRIX];

function showAlert(message, type = 'info') {
    const banner = document.getElementById('ref-alert-banner');
    if (!banner) return;
    banner.className = `ref-alert ref-alert-${type}`;
    banner.textContent = message;
    banner.style.display = 'flex';
}

function renderOwnershipMatrix() {
    const tbody = document.getElementById('ownership-tbody');
    if (!tbody) return;

    const searchInput = document.getElementById('ownership-search-input');
    const catFilter = document.getElementById('ownership-category-filter');

    const query = (searchInput ? searchInput.value : '').trim().toLowerCase();
    const cat = catFilter ? catFilter.value : 'ALL';

    const filtered = matrixState.filter(item => {
        const matchesCat = cat === 'ALL' || item.ownershipCategory === cat;
        const matchesQuery = !query ||
            item.tableName.toLowerCase().includes(query) ||
            (item.entityClassName && item.entityClassName.toLowerCase().includes(query)) ||
            (item.rlsPolicyName && item.rlsPolicyName.toLowerCase().includes(query));
        return matchesCat && matchesQuery;
    });

    if (filtered.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #64748b;">No tables match the current filter.</td></tr>';
        return;
    }

    tbody.innerHTML = filtered.map(item => {
        const catBadge = item.ownershipCategory === 'TENANT_OWNED'
            ? '<span class="ref-badge badge-tenant-owned">TENANT_OWNED</span>'
            : '<span class="ref-badge badge-platform-scoped">PLATFORM_SCOPED</span>';
        const rlsBadge = item.rlsEnabled
            ? '<span class="ref-badge badge-rls-active">ENABLED</span>'
            : '<span class="ref-badge" style="background:#f1f5f9;color:#475569;">N/A (Platform)</span>';
        const fkCount = Array.isArray(item.compositeForeignKeys) ? item.compositeForeignKeys.length : 0;

        return `
            <tr data-table-name="${item.tableName}" style="cursor: pointer;">
                <td><code class="ref-code-span">${item.tableName}</code></td>
                <td>${catBadge}</td>
                <td><code class="ref-code-span">${item.tenantKeyColumn || 'NONE'}</code></td>
                <td>${item.personalOwnerColumn ? `<code class="ref-code-span">${item.personalOwnerColumn}</code>` : '<span style="color:#94a3b8;">None</span>'}</td>
                <td><strong>${fkCount}</strong> constraint(s)</td>
                <td>${rlsBadge}</td>
                <td>
                    <button class="ref-btn-secondary btn-inspect-table" data-table="${item.tableName}" style="padding: 4px 10px; font-size: 12px;">
                        Inspect
                    </button>
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('tr[data-table-name]').forEach(row => {
        row.addEventListener('click', () => {
            const tableName = row.getAttribute('data-table-name');
            openTableDrawer(tableName);
        });
    });
}

function openTableDrawer(tableName) {
    const item = matrixState.find(t => t.tableName === tableName);
    if (!item) return;

    const drawer = document.getElementById('table-detail-drawer');
    const backdrop = document.getElementById('table-drawer-backdrop');
    const titleEl = document.getElementById('drawer-table-title');
    const bodyEl = document.getElementById('drawer-table-body');
    if (!drawer || !backdrop || !bodyEl) return;

    if (titleEl) titleEl.textContent = `Table Isolation: ${item.tableName}`;

    bodyEl.innerHTML = `
        <div style="display: grid; gap: 14px; font-size: 13px; line-height: 1.6;">
            <div>
                <strong>JPA Entity Class:</strong> <code class="ref-code-span">${item.entityClassName}</code>
            </div>
            <div>
                <strong>Ownership Classification:</strong>
                <span class="ref-badge ${item.ownershipCategory === 'TENANT_OWNED' ? 'badge-tenant-owned' : 'badge-platform-scoped'}">${item.ownershipCategory}</span>
            </div>
            <div>
                <strong>Tenant Key Column:</strong> <code class="ref-code-span">${item.tenantKeyColumn}</code>
            </div>
            <div>
                <strong>Personal Owner Column:</strong> <code class="ref-code-span">${item.personalOwnerColumn || 'None'}</code>
            </div>
            <div>
                <strong>PostgreSQL RLS Policy:</strong> <code class="ref-code-span">${item.rlsPolicyName}</code>
            </div>
            <div>
                <strong>Repository Isolation Pattern:</strong>
                <div style="background:#f8fafc;border:1px solid #e2e8f0;padding:8px;border-radius:6px;margin-top:4px;">
                    <code>${item.repositoryIsolationPattern}</code>
                </div>
            </div>
            <div>
                <strong>Composite Foreign Keys:</strong>
                <ul style="margin: 4px 0 0 18px; padding: 0;">
                    ${(item.compositeForeignKeys || []).map(fk => `<li><code class="ref-code-span">${fk}</code></li>`).join('') || '<li>None</li>'}
                </ul>
            </div>
            <div>
                <strong>Tenant-Scoped Indexes:</strong>
                <ul style="margin: 4px 0 0 18px; padding: 0;">
                    ${(item.tenantScopedIndexes || []).map(idx => `<li><code class="ref-code-span">${idx}</code></li>`).join('') || '<li>None</li>'}
                </ul>
            </div>
            <div>
                <strong>Isolation Guarantee:</strong>
                <p style="margin: 4px 0 0 0; color: #334155;">${item.isolationGuarantee}</p>
            </div>
        </div>
    `;

    backdrop.style.display = 'block';
    drawer.style.display = 'block';
}

function closeTableDrawer() {
    const drawer = document.getElementById('table-detail-drawer');
    const backdrop = document.getElementById('table-drawer-backdrop');
    if (drawer) drawer.style.display = 'none';
    if (backdrop) backdrop.style.display = 'none';
}

async function loadIsolationDashboard() {
    try {
        const [overview, matrix, dbSec] = await Promise.all([
            referralIsolationApi.getOverview(),
            referralIsolationApi.getOwnershipMatrix(),
            referralIsolationApi.getDatabaseSecurityStatus()
        ]);

        if (overview) {
            const tTables = document.getElementById('metric-tenant-tables');
            const cFks = document.getElementById('metric-composite-fks');
            const rlsPols = document.getElementById('metric-rls-policies');
            const lastAudit = document.getElementById('ref-last-audit-label');
            if (tTables) tTables.textContent = `${overview.tenantOwnedTablesCount} / ${overview.totalReferralTables}`;
            if (cFks) cFks.textContent = String(overview.compositeForeignKeyCount);
            if (rlsPols) rlsPols.textContent = String(overview.rlsPolicyCount);
            if (lastAudit) lastAudit.textContent = new Date().toLocaleTimeString();
        }

        if (Array.isArray(matrix) && matrix.length > 0) {
            matrixState = matrix;
            const countEl = document.getElementById('tab-tables-count');
            if (countEl) countEl.textContent = String(matrix.length);
        }

        if (dbSec) {
            renderDatabaseSecurityPanel(dbSec);
        }
    } catch (err) {
        matrixState = [...FALLBACK_OWNERSHIP_MATRIX];
        renderDatabaseSecurityPanel({
            databaseProduct: 'PostgreSQL (Fallback Inspection Mode)',
            postgresqlEngine: true,
            rlsSupported: true,
            rlsEnforcedForCurrentRole: false,
            rlsBypassWarning: 'Application service + repository + composite FK layers are strictly enforced; verify NOSUPERUSER NOBYPASSRLS role for production RLS enforcement.',
            tenantSessionVariableName: 'hyrrapp.current_tenant_id',
            userSessionVariableName: 'hyrrapp.current_user_id',
            platformAdminSessionVariableName: 'hyrrapp.current_is_platform_admin',
            rlsEnabledTables: ['company_referral_policies', 'referral_campaigns', 'referral_links', 'referral_submissions', 'referral_reward_eligibilities'],
            compositeTenantForeignKeys: [
                'fk_ref_link_campaign_tenant: referral_links(campaign_id, company_id) -> referral_campaigns(id, company_id)',
                'fk_ref_sub_campaign_tenant: referral_submissions(campaign_id, company_id) -> referral_campaigns(id, company_id)',
                'fk_ref_sub_link_tenant: referral_submissions(referral_link_id, company_id) -> referral_links(id, company_id)',
                'fk_ref_rew_submission_tenant: referral_reward_eligibilities(referral_submission_id, company_id) -> referral_submissions(id, company_id)'
            ]
        });
    }

    renderOwnershipMatrix();
}

function renderDatabaseSecurityPanel(dbSec) {
    const summaryEl = document.getElementById('db-posture-summary');
    const jsonEl = document.getElementById('db-security-json-output');
    if (summaryEl && dbSec) {
        summaryEl.innerHTML = `
            <div><strong>Database Engine:</strong> ${dbSec.databaseProduct || 'PostgreSQL'}</div>
            <div><strong>Runtime DB Role:</strong> <code class="ref-code-span">${dbSec.currentDatabaseUser || 'postgres'}</code></div>
            <div><strong>Tenant Session Variable:</strong> <code class="ref-code-span">${dbSec.tenantSessionVariableName || 'hyrrapp.current_tenant_id'}</code></div>
            <div><strong>RLS Tables Protected:</strong> ${(dbSec.rlsEnabledTables || []).length} Tenant-Owned Tables</div>
            <div style="margin-top: 8px; padding: 8px; border-radius: 6px; background: #fffbeb; color: #92400e; font-size: 12px;">
                <strong>Operational Note:</strong> ${dbSec.rlsBypassWarning || 'PostgreSQL RLS policies active.'}
            </div>
        `;
    }
    if (jsonEl && dbSec) {
        jsonEl.textContent = JSON.stringify(dbSec, null, 2);
    }
}

export function simulateLocalBoundaryDecision(request) {
    const scenario = request.scenarioType;
    const activeId = Number(request.activeCompanyId);
    const targetId = Number(request.targetResourceCompanyId);
    const sameTenant = activeId === targetId;

    if (scenario === 'SAME_TENANT_AUTHORIZED_ACCESS' && sameTenant) {
        return {
            scenarioType: scenario,
            isolatedAndBlocked: false,
            httpStatus: 200,
            errorCode: 'NONE',
            ruleId: 'REF-DOM-009',
            enforcedAtLayer: 'APPLICATION_SERVICE_AND_REPOSITORY',
            activeCompanyId: activeId,
            targetResourceCompanyId: targetId,
            summary: `Authorized same-tenant access allowed for companyId=${activeId}.`,
            defenseTrace: [
                `1. TenantContextHolder verified active tenant=${activeId}`,
                `2. Repository query findByIdAndCompanyId(id, ${activeId}) matched same-tenant record`,
                `3. PostgreSQL RLS policy matched hyrrapp.current_tenant_id='${activeId}'`
            ]
        };
    }

    return {
        scenarioType: scenario,
        isolatedAndBlocked: true,
        httpStatus: scenario === 'CROSS_TENANT_READ_BY_ID' ? 404 : (scenario === 'CROSS_ENTITY_FOREIGN_KEY_MISMATCH' ? 422 : 403),
        errorCode: scenario === 'CROSS_TENANT_READ_BY_ID' ? 'REFERRAL_RESOURCE_NOT_FOUND' : 'REFERRAL_TENANT_ACCESS_DENIED',
        ruleId: 'REF-DOM-009',
        enforcedAtLayer: 'SERVICE_GUARD + REPOSITORY_COMPANY_SCOPE + POSTGRESQL_RLS',
        activeCompanyId: activeId,
        targetResourceCompanyId: targetId,
        summary: `Blocked cross-tenant ${scenario} from Company ${activeId} targeting Company ${targetId}.`,
        defenseTrace: [
            `1. Active tenant context resolved to companyId=${activeId}`,
            `2. Target resource belongs to companyId=${targetId} (Cross-Tenant Mismatch Detected)`,
            `3. Repository query scoped with WHERE company_id = ${activeId} excluded Company ${targetId} rows`,
            `4. Composite FK & PostgreSQL RLS policy blocked cross-tenant data access`
        ]
    };
}

function setupEventListeners() {
    // Tabs
    document.querySelectorAll('.ref-tab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.ref-tab-btn').forEach(b => {
                b.classList.remove('active');
                b.setAttribute('aria-selected', 'false');
            });
            btn.classList.add('active');
            btn.setAttribute('aria-selected', 'true');

            const targetTab = btn.getAttribute('data-tab');
            ['ownership', 'db-security', 'context', 'simulator'].forEach(tabId => {
                const pane = document.getElementById(`tab-content-${tabId}`);
                if (pane) {
                    pane.style.display = tabId === targetTab ? 'block' : 'none';
                }
            });
        });
    });

    // Filters
    const searchInput = document.getElementById('ownership-search-input');
    const catFilter = document.getElementById('ownership-category-filter');
    if (searchInput) searchInput.addEventListener('input', renderOwnershipMatrix);
    if (catFilter) catFilter.addEventListener('change', renderOwnershipMatrix);

    // Drawer close
    const closeBtn = document.getElementById('drawer-close-btn');
    const backdrop = document.getElementById('table-drawer-backdrop');
    if (closeBtn) closeBtn.addEventListener('click', closeTableDrawer);
    if (backdrop) backdrop.addEventListener('click', closeTableDrawer);

    // Refresh
    const refreshBtn = document.getElementById('ref-btn-refresh');
    if (refreshBtn) {
        refreshBtn.addEventListener('click', () => {
            loadIsolationDashboard();
            showAlert('Multi-tenant isolation diagnostics refreshed.', 'info');
        });
    }

    // Tenant Context Verification
    const verifyBtn = document.getElementById('btn-verify-context');
    if (verifyBtn) {
        verifyBtn.addEventListener('click', async () => {
            const companyInput = document.getElementById('ctx-company-id-input');
            const outputPre = document.getElementById('ctx-output-pre');
            const targetCompanyId = companyInput ? parseInt(companyInput.value, 10) : 101;
            try {
                const res = await referralIsolationApi.verifyContext({
                    targetCompanyId,
                    requireActiveCompanyStatus: true
                });
                if (outputPre) outputPre.textContent = JSON.stringify(res, null, 2);
            } catch (err) {
                if (outputPre) {
                    outputPre.textContent = JSON.stringify({
                        targetCompanyId,
                        contextValid: false,
                        denialReason: err.message || 'Verification requires authenticated session; local tenant guard active.',
                        localActiveCompanyId: referralTenantGuard.getActiveCompanyId() || targetCompanyId
                    }, null, 2);
                }
            }
        });
    }

    // UI Company Switcher Guard buttons
    const switchBtnA = document.getElementById('btn-switch-company-a');
    const switchBtnB = document.getElementById('btn-switch-company-b');
    const updateSwitcherUi = (companyId) => {
        referralTenantGuard.setCachedResource(companyId, 'sampleCampaigns', [{ id: 1, companyId }]);
        referralTenantGuard.setActiveCompanyId(companyId);
        const label = document.getElementById('ui-active-company-label');
        const status = document.getElementById('ui-cache-status-label');
        const input = document.getElementById('ctx-company-id-input');
        if (label) label.textContent = String(companyId);
        if (input) input.value = String(companyId);
        if (status) {
            status.textContent = `Purged previous company cache & bound X-Company-ID: ${companyId}`;
        }
    };
    if (switchBtnA) switchBtnA.addEventListener('click', () => updateSwitcherUi(101));
    if (switchBtnB) switchBtnB.addEventListener('click', () => updateSwitcherUi(202));

    // Simulator Presets
    document.querySelectorAll('.btn-preset-sim').forEach(btn => {
        btn.addEventListener('click', () => {
            const scenario = btn.getAttribute('data-scenario');
            const active = btn.getAttribute('data-active');
            const target = btn.getAttribute('data-target');
            const sel = document.getElementById('sim-scenario-select');
            const actIn = document.getElementById('sim-active-company-input');
            const tgtIn = document.getElementById('sim-target-company-input');
            if (sel && scenario) sel.value = scenario;
            if (actIn && active) actIn.value = active;
            if (tgtIn && target) tgtIn.value = target;
        });
    });

    // Execute Simulator
    const runSimBtn = document.getElementById('btn-run-simulation');
    if (runSimBtn) {
        runSimBtn.addEventListener('click', async () => {
            const sel = document.getElementById('sim-scenario-select');
            const actIn = document.getElementById('sim-active-company-input');
            const tgtIn = document.getElementById('sim-target-company-input');
            const outPre = document.getElementById('sim-output-pre');

            const req = {
                scenarioType: sel ? sel.value : 'CROSS_TENANT_READ_BY_ID',
                activeCompanyId: actIn ? parseInt(actIn.value, 10) : 101,
                targetResourceCompanyId: tgtIn ? parseInt(tgtIn.value, 10) : 202,
                resourceId: 9001
            };

            try {
                const res = await referralIsolationApi.simulateBoundary(req);
                if (outPre) outPre.textContent = JSON.stringify(res, null, 2);
            } catch (err) {
                const fallbackRes = simulateLocalBoundaryDecision(req);
                if (outPre) outPre.textContent = JSON.stringify(fallbackRes, null, 2);
            }
        });
    }
}

if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', () => {
        setupEventListeners();
        loadIsolationDashboard();
    });
}

