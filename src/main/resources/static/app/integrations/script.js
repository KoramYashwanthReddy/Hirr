import { IntegrationCoreApi } from './core/api.js';
import {
    renderStatusBadge,
    renderOwnershipBadge,
    renderInstanceCard,
    renderProviderCard,
    renderEmptyState,
    renderLoadingSkeleton,
    renderErrorState,
    renderPageHeader,
    renderPagination,
    ConfirmationDialog,
    PermissionGate,
    showToast,
    escapeHtml,
    renderCredentialVaultCard,
    renderCredentialStatusBadge,
    renderExternalAccountCard,
    renderExternalAccountStatusBadge,
    renderApiKeyCard,
    renderApiKeyStatusBadge,
    renderRolePermissionCard,
    renderConsentCard,
    renderConsentStatusBadge,
    renderConsentHistoryTable
} from './ui/integration-components.js';

// State management
let allProviders = [];
let allInstances = [];
let currentScope = '';
let currentCategory = '';
let currentStatus = '';
let searchQuery = '';
let currentViewMode = localStorage.getItem('hyrr_integ_view_mode') || 'grid'; // 'grid' | 'table'
let currentPage = 1;
const PAGE_SIZE = 9;

let userContext = {
    role: 'USER',
    isPlatformAdmin: false,
    companyId: null,
    companyName: ''
};

let currentOwnershipInstanceId = null;

// DOM References
const pageHeaderContainer = document.getElementById('pageHeaderContainer');
const errorStateContainer = document.getElementById('errorStateContainer');
const kpiTotalProviders = document.getElementById('kpiTotalProviders');
const kpiTotalInstances = document.getElementById('kpiTotalInstances');
const kpiConnectedInstances = document.getElementById('kpiConnectedInstances');
const kpiPendingInstances = document.getElementById('kpiPendingInstances');

const instancesGridContainer = document.getElementById('instancesGridContainer');
const instancesTableContainer = document.getElementById('instancesTableContainer');
const instancesTableBody = document.getElementById('instancesTableBody');
const instanceCountLabel = document.getElementById('instanceCountLabel');
const paginationContainer = document.getElementById('paginationContainer');

const catalogGridContainer = document.getElementById('catalogGridContainer');
const catalogCountLabel = document.getElementById('catalogCountLabel');

const scopeTabGroup = document.getElementById('scopeTabGroup');
const tabPlatformScope = document.getElementById('tabPlatformScope');
const filterCategory = document.getElementById('filterCategory');
const filterStatus = document.getElementById('filterStatus');
const searchIntegration = document.getElementById('searchIntegration');
const btnRefresh = document.getElementById('btnRefresh');
const drawerInstSyncContainer = document.getElementById('drawerInstSyncContainer');
const drawerInstSlackContainer = document.getElementById('drawerInstSlackContainer');
const drawerSlackActions = document.getElementById('drawerSlackActions');
const drawerSlackResult = document.getElementById('drawerSlackResult');
const drawerInstAiContainer = document.getElementById('drawerInstAiContainer');
const drawerAiPrompt = document.getElementById('drawerAiPrompt');
const drawerAiResult = document.getElementById('drawerAiResult');
const btnDrawerAiScreen = document.getElementById('btnDrawerAiScreen');
const drawerSyncActions = document.getElementById('drawerSyncActions');
const drawerSyncHistory = document.getElementById('drawerSyncHistory');
const btnDrawerRefreshSync = document.getElementById('btnDrawerRefreshSync');

const btnViewGrid = document.getElementById('btnViewGrid');
const btnViewTable = document.getElementById('btnViewTable');

const navHomeLink = document.getElementById('navHomeLink');
const navContextBreadcrumb = document.getElementById('navContextBreadcrumb');
const backBtn = document.getElementById('backBtn');

// Modals
const modalRegister = document.getElementById('modalRegister');
const formRegisterInstance = document.getElementById('formRegisterInstance');
const regProviderId = document.getElementById('regProviderId');
const regName = document.getElementById('regName');
const regScope = document.getElementById('regScope');
const regScopePlatformOption = document.getElementById('regScopePlatformOption');
const regCompanyGroup = document.getElementById('regCompanyGroup');
const regCompanyId = document.getElementById('regCompanyId');
const regConfigMetadata = document.getElementById('regConfigMetadata');
const btnOpenRegisterModal = document.getElementById('btnOpenRegisterModal');
const btnCloseRegisterModal = document.getElementById('btnCloseRegisterModal');
const btnCancelRegister = document.getElementById('btnCancelRegister');
const btnSubmitRegister = document.getElementById('btnSubmitRegister');

const modalStatus = document.getElementById('modalStatus');
const formChangeStatus = document.getElementById('formChangeStatus');
const statusInstanceId = document.getElementById('statusInstanceId');
const statusInstanceName = document.getElementById('statusInstanceName');
const statusCurrentBadge = document.getElementById('statusCurrentBadge');
const statusTargetState = document.getElementById('statusTargetState');
const statusReason = document.getElementById('statusReason');
const btnCloseStatusModal = document.getElementById('btnCloseStatusModal');
const btnCancelStatus = document.getElementById('btnCancelStatus');
const btnSubmitStatus = document.getElementById('btnSubmitStatus');

const modalActivity = document.getElementById('modalActivity');
const activityTableBody = document.getElementById('activityTableBody');
const btnCloseActivityModal = document.getElementById('btnCloseActivityModal');
const btnCloseActivityBtn = document.getElementById('btnCloseActivityBtn');

const modalOwnership = document.getElementById('modalOwnership');
const btnCloseOwnershipModal = document.getElementById('btnCloseOwnershipModal');
const btnCloseOwnershipBtn = document.getElementById('btnCloseOwnershipBtn');
const btnVerifyOwnershipIntegrity = document.getElementById('btnVerifyOwnershipIntegrity');
const btnOpenTransferFromOwnership = document.getElementById('btnOpenTransferFromOwnership');
const ownInstanceName = document.getElementById('ownInstanceName');
const ownInstanceKey = document.getElementById('ownInstanceKey');
const ownScopeBadge = document.getElementById('ownScopeBadge');
const ownCompanyName = document.getElementById('ownCompanyName');
const ownCompanyMeta = document.getElementById('ownCompanyMeta');
const ownUserName = document.getElementById('ownUserName');
const ownUserMeta = document.getElementById('ownUserMeta');
const ownIntegrityBadge = document.getElementById('ownIntegrityBadge');
const ownIntegrityNotes = document.getElementById('ownIntegrityNotes');
const ownCreatedBy = document.getElementById('ownCreatedBy');
const ownCreatedAt = document.getElementById('ownCreatedAt');
const ownUpdatedBy = document.getElementById('ownUpdatedBy');
const ownUpdatedAt = document.getElementById('ownUpdatedAt');

const modalTransfer = document.getElementById('modalTransfer');
const btnCloseTransferModal = document.getElementById('btnCloseTransferModal');
const btnCancelTransfer = document.getElementById('btnCancelTransfer');
const formTransferOwnership = document.getElementById('formTransferOwnership');
const transferInstanceId = document.getElementById('transferInstanceId');
const transferInstanceName = document.getElementById('transferInstanceName');
const transferTargetScope = document.getElementById('transferTargetScope');
const transferScopePlatformOption = document.getElementById('transferScopePlatformOption');
const transferCompanyGroup = document.getElementById('transferCompanyGroup');
const transferTargetCompanyId = document.getElementById('transferTargetCompanyId');
const transferUserGroup = document.getElementById('transferUserGroup');
const transferTargetUserId = document.getElementById('transferTargetUserId');
const transferReason = document.getElementById('transferReason');
const btnSubmitTransfer = document.getElementById('btnSubmitTransfer');

// Module 05: Catalog & Provider Registry DOM References
const btnOpenNewProviderModal = document.getElementById('btnOpenNewProviderModal');
const catalogFilterCategory = document.getElementById('catalogFilterCategory');
const catalogFilterAuthType = document.getElementById('catalogFilterAuthType');
const catalogFilterLifecycle = document.getElementById('catalogFilterLifecycle');
const searchCatalog = document.getElementById('searchCatalog');
const catalogPaginationContainer = document.getElementById('catalogPaginationContainer');

// Details Drawer DOM References
const drawerProviderBackdrop = document.getElementById('drawerProviderBackdrop');
const drawerProviderTitle = document.getElementById('drawerProviderTitle');
const drawerProviderKey = document.getElementById('drawerProviderKey');
const drawerProviderCategoryBadge = document.getElementById('drawerProviderCategoryBadge');
const drawerProviderConnectionBadge = document.getElementById('drawerProviderConnectionBadge');
const drawerProviderLifecycleBadge = document.getElementById('drawerProviderLifecycleBadge');
const drawerProviderDescription = document.getElementById('drawerProviderDescription');
const drawerDetailedDescGroup = document.getElementById('drawerDetailedDescGroup');
const drawerProviderDetailedDescription = document.getElementById('drawerProviderDetailedDescription');
const drawerProviderAuthType = document.getElementById('drawerProviderAuthType');
const drawerProviderType = document.getElementById('drawerProviderType');
const drawerProviderScopes = document.getElementById('drawerProviderScopes');
const drawerProviderCapabilities = document.getElementById('drawerProviderCapabilities');
const drawerDocsLink = document.getElementById('drawerDocsLink');
const drawerWebsiteLink = document.getElementById('drawerWebsiteLink');
const btnCloseProviderDrawer = document.getElementById('btnCloseProviderDrawer');
const btnCloseProviderDrawerBtn = document.getElementById('btnCloseProviderDrawerBtn');
const drawerBtnConfigure = document.getElementById('drawerBtnConfigure');

// Admin Provider Registry Modal References
const modalProviderAdmin = document.getElementById('modalProviderAdmin');
const formProviderAdmin = document.getElementById('formProviderAdmin');
const adminIsEditMode = document.getElementById('adminIsEditMode');
const adminProviderKey = document.getElementById('adminProviderKey');
const adminProviderName = document.getElementById('adminProviderName');
const adminProviderDescription = document.getElementById('adminProviderDescription');
const adminProviderDetailedDescription = document.getElementById('adminProviderDetailedDescription');
const adminProviderCategory = document.getElementById('adminProviderCategory');
const adminProviderAuthType = document.getElementById('adminProviderAuthType');
const adminProviderType = document.getElementById('adminProviderType');
const adminProviderLifecycle = document.getElementById('adminProviderLifecycle');
const adminProviderDocsUrl = document.getElementById('adminProviderDocsUrl');
const adminProviderWebsiteUrl = document.getElementById('adminProviderWebsiteUrl');
const adminAdapterImplemented = document.getElementById('adminAdapterImplemented');
const btnCloseProviderAdminModal = document.getElementById('btnCloseProviderAdminModal');
const btnCancelProviderAdmin = document.getElementById('btnCancelProviderAdmin');
const btnSubmitProviderAdmin = document.getElementById('btnSubmitProviderAdmin');
const modalProviderAdminTitle = document.getElementById('modalProviderAdminTitle');

let currentActiveDrawerProvider = null;
let catalogCurrentPage = 0;
const CATALOG_PAGE_SIZE = 12;
let catalogSearchQuery = '';
let catalogCurrentCategory = '';
let catalogCurrentAuthType = '';
let catalogCurrentLifecycle = '';

// Module 06: Universal Wizard DOM References
const modalWizard = document.getElementById('modalWizard');
const btnWizardClose = document.getElementById('btnWizardClose');
const wizStepper = document.getElementById('wizStepper');
const wizStepIndicatorLabel = document.getElementById('wizStepIndicatorLabel');
const wizErrorBanner = document.getElementById('wizErrorBanner');
const wizBtnCancel = document.getElementById('wizBtnCancel');
const wizBtnBack = document.getElementById('wizBtnBack');
const wizBtnNext = document.getElementById('wizBtnNext');

// Wizard Stages
const wizStage1 = document.getElementById('wizStage1');
const wizStage2 = document.getElementById('wizStage2');
const wizStage3 = document.getElementById('wizStage3');
const wizStage4 = document.getElementById('wizStage4');
const wizStage5 = document.getElementById('wizStage5');
const wizStage6 = document.getElementById('wizStage6');
const wizStage7 = document.getElementById('wizStage7');
const wizStage8 = document.getElementById('wizStage8');

// Wizard Stage 1 Controls
const wizSearchProvider = document.getElementById('wizSearchProvider');
const wizFilterCategory = document.getElementById('wizFilterCategory');
const wizProviderGrid = document.getElementById('wizProviderGrid');

// Wizard Stage 2 Controls
const wizScopeCardsContainer = document.getElementById('wizScopeCardsContainer');
const wizCompanyPickerGroup = document.getElementById('wizCompanyPickerGroup');
const wizCompanyIdInput = document.getElementById('wizCompanyIdInput');

// Wizard Stage 3 Controls
const wizRequirementsContent = document.getElementById('wizRequirementsContent');

// Wizard Stage 4 Controls
const wizConfigForm = document.getElementById('wizConfigForm');
const wizDynamicFieldsContainer = document.getElementById('wizDynamicFieldsContainer');

// Wizard Stage 5 Controls
const wizAuthContainer = document.getElementById('wizAuthContainer');

// Wizard Stage 6 Controls
const wizValidateContainer = document.getElementById('wizValidateContainer');

// Wizard Stage 7 Controls
const wizReviewContainer = document.getElementById('wizReviewContainer');

// Wizard Stage 8 Controls
const wizCompleteContainer = document.getElementById('wizCompleteContainer');

// Wizard State Machine
let currentWizardSession = null;
let currentWizardStage = 1;
let currentWizardProvider = null;
let currentWizardScope = null;
let currentWizardCompanyId = null;
let currentWizardRequirements = null;
let currentWizardInstanceName = '';

// Module 07: Instance Details & Lifecycle Drawer DOM References
const drawerInstanceBackdrop = document.getElementById('drawerInstanceBackdrop');
const drawerInstanceTitle = document.getElementById('drawerInstanceTitle');
const drawerInstanceKey = document.getElementById('drawerInstanceKey');
const btnCloseInstanceDrawer = document.getElementById('btnCloseInstanceDrawer');
const btnCloseInstanceDrawerBtn = document.getElementById('btnCloseInstanceDrawerBtn');
const drawerInstStatusBadge = document.getElementById('drawerInstStatusBadge');
const drawerInstHealthBadge = document.getElementById('drawerInstHealthBadge');
const drawerInstScopeBadge = document.getElementById('drawerInstScopeBadge');
const drawerInstProviderName = document.getElementById('drawerInstProviderName');
const drawerInstCategory = document.getElementById('drawerInstCategory');
const drawerInstAdapterReadiness = document.getElementById('drawerInstAdapterReadiness');
const drawerInstTenantContext = document.getElementById('drawerInstTenantContext');
const formDrawerUpdateInstance = document.getElementById('formDrawerUpdateInstance');
const drawerInstNameInput = document.getElementById('drawerInstNameInput');
const drawerInstConfigMetadata = document.getElementById('drawerInstConfigMetadata');
const btnDrawerSaveSettings = document.getElementById('btnDrawerSaveSettings');
const drawerInstSaveStatus = document.getElementById('drawerInstSaveStatus');
const btnDrawerRevalidate = document.getElementById('btnDrawerRevalidate');
const drawerInstLastValidated = document.getElementById('drawerInstLastValidated');
const drawerInstValidationStatus = document.getElementById('drawerInstValidationStatus');
const drawerInstErrorRow = document.getElementById('drawerInstErrorRow');
const drawerInstErrorSummary = document.getElementById('drawerInstErrorSummary');
const drawerInstCreatedBy = document.getElementById('drawerInstCreatedBy');
const drawerInstCreatedAt = document.getElementById('drawerInstCreatedAt');
const drawerInstUpdatedBy = document.getElementById('drawerInstUpdatedBy');
const drawerInstUpdatedAt = document.getElementById('drawerInstUpdatedAt');
const drawerInstDecommissionRow = document.getElementById('drawerInstDecommissionRow');
const drawerInstDecommissionedAt = document.getElementById('drawerInstDecommissionedAt');
const drawerInstDecommissionReason = document.getElementById('drawerInstDecommissionReason');
const btnDrawerToggleEnable = document.getElementById('btnDrawerToggleEnable');
const btnDrawerReauthorize = document.getElementById('btnDrawerReauthorize');
const btnDrawerDisconnect = document.getElementById('btnDrawerDisconnect');
const btnDrawerDecommission = document.getElementById('btnDrawerDecommission');
const drawerInstDeliveryContainer = document.getElementById('drawerInstDeliveryContainer');
const formDrawerTestDelivery = document.getElementById('formDrawerTestDelivery');
const drawerDeliveryDestinationLabel = document.getElementById('drawerDeliveryDestinationLabel');
const drawerDeliveryDestination = document.getElementById('drawerDeliveryDestination');
const drawerDeliveryHint = document.getElementById('drawerDeliveryHint');
const drawerDeliveryValidation = document.getElementById('drawerDeliveryValidation');
const btnDrawerSendTestDelivery = document.getElementById('btnDrawerSendTestDelivery');
const btnDrawerRefreshDeliveries = document.getElementById('btnDrawerRefreshDeliveries');
const drawerDeliveryResult = document.getElementById('drawerDeliveryResult');
const drawerDeliveryHistory = document.getElementById('drawerDeliveryHistory');

let currentActiveDrawerInstance = null;

// ==========================================
// INITIALIZATION
// ==========================================
document.addEventListener('DOMContentLoaded', async () => {
    initUserContext();
    bindEvents();
    setViewMode(currentViewMode);

    const urlParams = new URLSearchParams(window.location.search);
    if (urlParams.get('oauth_status') === 'success') {
        showToast('Third-party OAuth account connected successfully!', 'success');
        window.history.replaceState({}, document.title, window.location.pathname);
    } else if (urlParams.get('oauth_status') === 'error') {
        const err = urlParams.get('error_message') || 'OAuth authorization failed';
        showToast(err, 'danger');
        window.history.replaceState({}, document.title, window.location.pathname);
    }

    await loadData();
});

function initUserContext() {
    const token = IntegrationCoreApi.getAuthToken();
    if (!token) return;

    try {
        const payloadBase64 = token.split('.')[1];
        const payloadJson = atob(payloadBase64.replace(/-/g, '+').replace(/_/g, '/'));
        const payload = JSON.parse(payloadJson);

        const roles = payload.roles || [];
        const role = payload.role || (roles.length > 0 ? roles[0].replace('ROLE_', '') : 'USER');
        userContext.role = role;
        userContext.isPlatformAdmin = (role === 'SUPER_ADMIN' || role === 'ADMIN' || roles.includes('ROLE_SUPER_ADMIN') || roles.includes('ROLE_ADMIN'));
        userContext.companyId = payload.companyId || null;

        // Try getting company name from localStorage
        try {
            const storedUser = JSON.parse(localStorage.getItem('hyrr_user') || '{}');
            if (storedUser.companyName) userContext.companyName = storedUser.companyName;
        } catch (e) { }

        // Adjust UI visibility for platform admin
        if (userContext.isPlatformAdmin) {
            tabPlatformScope.style.display = 'inline-block';
            regScopePlatformOption.style.display = 'block';
            regCompanyGroup.style.display = 'block';
            if (transferScopePlatformOption) transferScopePlatformOption.style.display = 'block';
            if (btnOpenNewProviderModal) btnOpenNewProviderModal.style.display = 'inline-flex';
            if (catalogFilterLifecycle) catalogFilterLifecycle.style.display = 'inline-block';
            navContextBreadcrumb.textContent = 'Platform Administration';
            const backUrl = '/app/superadmin/dashboard/';
            navHomeLink.href = backUrl;
            backBtn.href = backUrl;
        } else if (['COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER'].includes(role)) {
            navContextBreadcrumb.textContent = userContext.companyName || 'Organization';
            const backUrl = '/app/company-admin/';
            navHomeLink.href = backUrl;
            backBtn.href = backUrl;
        } else {
            navContextBreadcrumb.textContent = 'Personal Account';
            const backUrl = '/app/dashboard/';
            navHomeLink.href = backUrl;
            backBtn.href = backUrl;
        }

        // Render Page Header using Component
        pageHeaderContainer.innerHTML = renderPageHeader({
            title: 'API & Integrations',
            subtitle: 'Unified platform for external services, automation, webhook delivery, and credentials.',
            role: userContext.role,
            companyName: userContext.companyName
        });

    } catch (e) {
        console.warn('Could not parse user JWT payload', e);
    }
}

function bindEvents() {
    btnRefresh.addEventListener('click', () => loadData(true));

    // Scope Tabs
    scopeTabGroup.querySelectorAll('.ir-tab-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            scopeTabGroup.querySelectorAll('.ir-tab-btn').forEach(b => {
                b.classList.remove('active');
                b.setAttribute('aria-selected', 'false');
            });
            btn.classList.add('active');
            btn.setAttribute('aria-selected', 'true');
            currentScope = btn.dataset.scope;
            currentPage = 1;
            applyFilters();
        });
    });

    // Category filter
    filterCategory.addEventListener('change', (e) => {
        currentCategory = e.target.value;
        currentPage = 1;
        applyFilters();
    });

    // Status filter
    filterStatus.addEventListener('change', (e) => {
        currentStatus = e.target.value;
        currentPage = 1;
        applyFilters();
    });

    // Search input
    searchIntegration.addEventListener('input', (e) => {
        searchQuery = e.target.value.trim().toLowerCase();
        currentPage = 1;
        applyFilters();
    });

    // View mode toggle
    btnViewGrid.addEventListener('click', () => setViewMode('grid'));
    btnViewTable.addEventListener('click', () => setViewMode('table'));

    // Register Modal & Wizard (Module 06)
    btnOpenRegisterModal.addEventListener('click', () => openWizard());
    btnCloseRegisterModal.addEventListener('click', () => closeModal(modalRegister));
    btnCancelRegister.addEventListener('click', () => closeModal(modalRegister));
    formRegisterInstance.addEventListener('submit', handleRegisterSubmit);

    // Status Modal
    btnCloseStatusModal.addEventListener('click', () => closeModal(modalStatus));
    btnCancelStatus.addEventListener('click', () => closeModal(modalStatus));
    formChangeStatus.addEventListener('submit', handleChangeStatusSubmit);

    // Activity Modal
    btnCloseActivityModal.addEventListener('click', () => closeModal(modalActivity));
    btnCloseActivityBtn.addEventListener('click', () => closeModal(modalActivity));

    // Ownership Modal
    btnCloseOwnershipModal.addEventListener('click', () => closeModal(modalOwnership));
    btnCloseOwnershipBtn.addEventListener('click', () => closeModal(modalOwnership));
    btnVerifyOwnershipIntegrity.addEventListener('click', () => handleVerifyOwnershipIntegrity(currentOwnershipInstanceId));
    btnOpenTransferFromOwnership.addEventListener('click', () => {
        closeModal(modalOwnership);
        openTransferModal(currentOwnershipInstanceId);
    });

    // Transfer Modal
    btnCloseTransferModal.addEventListener('click', () => closeModal(modalTransfer));
    btnCancelTransfer.addEventListener('click', () => closeModal(modalTransfer));
    transferTargetScope.addEventListener('change', handleTransferScopeChange);
    formTransferOwnership.addEventListener('submit', handleTransferSubmit);

    // Module 05: Catalog Events
    if (catalogFilterCategory) {
        catalogFilterCategory.addEventListener('change', (e) => {
            catalogCurrentCategory = e.target.value;
            catalogCurrentPage = 0;
            loadCatalogPage();
        });
    }

    if (catalogFilterAuthType) {
        catalogFilterAuthType.addEventListener('change', (e) => {
            catalogCurrentAuthType = e.target.value;
            catalogCurrentPage = 0;
            loadCatalogPage();
        });
    }

    if (catalogFilterLifecycle) {
        catalogFilterLifecycle.addEventListener('change', (e) => {
            catalogCurrentLifecycle = e.target.value;
            catalogCurrentPage = 0;
            loadCatalogPage();
        });
    }

    if (searchCatalog) {
        searchCatalog.addEventListener('input', (e) => {
            catalogSearchQuery = e.target.value.trim();
            catalogCurrentPage = 0;
            loadCatalogPage();
        });
    }

    // Drawer events
    if (btnCloseProviderDrawer) btnCloseProviderDrawer.addEventListener('click', closeProviderDrawer);
    if (btnCloseProviderDrawerBtn) btnCloseProviderDrawerBtn.addEventListener('click', closeProviderDrawer);
    if (drawerBtnConfigure) {
        drawerBtnConfigure.addEventListener('click', () => {
            if (currentActiveDrawerProvider) {
                const prov = currentActiveDrawerProvider;
                closeProviderDrawer();
                openWizard(prov.id);
            }
        });
    }

    // Admin Provider Registry Modal events
    if (btnOpenNewProviderModal) {
        btnOpenNewProviderModal.addEventListener('click', () => openProviderAdminModal());
    }
    if (btnCloseProviderAdminModal) {
        btnCloseProviderAdminModal.addEventListener('click', () => closeModal(modalProviderAdmin));
    }
    if (btnCancelProviderAdmin) {
        btnCancelProviderAdmin.addEventListener('click', () => closeModal(modalProviderAdmin));
    }
    if (formProviderAdmin) {
        formProviderAdmin.addEventListener('submit', handleProviderAdminSubmit);
    }

    // Module 06 Wizard Events
    if (btnWizardClose) btnWizardClose.addEventListener('click', handleWizardCancel);
    if (wizBtnCancel) wizBtnCancel.addEventListener('click', handleWizardCancel);
    if (wizBtnBack) wizBtnBack.addEventListener('click', handleWizardBack);
    if (wizBtnNext) wizBtnNext.addEventListener('click', handleWizardNext);

    if (wizSearchProvider) {
        wizSearchProvider.addEventListener('input', () => filterAndRenderWizardProviders());
    }
    if (wizFilterCategory) {
        wizFilterCategory.addEventListener('change', () => filterAndRenderWizardProviders());
    }

    // Module 07 Instance Details Drawer Events
    if (btnCloseInstanceDrawer) btnCloseInstanceDrawer.addEventListener('click', closeInstanceDrawer);
    if (btnCloseInstanceDrawerBtn) btnCloseInstanceDrawerBtn.addEventListener('click', closeInstanceDrawer);
    if (formDrawerUpdateInstance) formDrawerUpdateInstance.addEventListener('submit', handleDrawerSaveSettings);
    if (btnDrawerRevalidate) btnDrawerRevalidate.addEventListener('click', handleDrawerRevalidate);
    if (btnDrawerToggleEnable) btnDrawerToggleEnable.addEventListener('click', handleDrawerToggleEnable);
    if (btnDrawerReauthorize) btnDrawerReauthorize.addEventListener('click', handleDrawerReauthorize);
    if (btnDrawerDisconnect) btnDrawerDisconnect.addEventListener('click', handleDrawerDisconnect);
    if (btnDrawerDecommission) btnDrawerDecommission.addEventListener('click', handleDrawerDecommission);
    if (formDrawerTestDelivery) formDrawerTestDelivery.addEventListener('submit', handleDrawerTestDelivery);
    if (btnDrawerRefreshDeliveries) btnDrawerRefreshDeliveries.addEventListener('click', () => loadDrawerDeliveries());
    if (btnDrawerRefreshSync) btnDrawerRefreshSync.addEventListener('click', () => currentActiveDrawerInstance && loadDrawerSyncRuns(currentActiveDrawerInstance.id));
}

function setViewMode(mode) {
    currentViewMode = mode;
    localStorage.setItem('hyrr_integ_view_mode', mode);

    if (mode === 'grid') {
        btnViewGrid.classList.add('active');
        btnViewGrid.setAttribute('aria-pressed', 'true');
        btnViewTable.classList.remove('active');
        btnViewTable.setAttribute('aria-pressed', 'false');
        instancesGridContainer.style.display = 'grid';
        instancesTableContainer.style.display = 'none';
    } else {
        btnViewTable.classList.add('active');
        btnViewTable.setAttribute('aria-pressed', 'true');
        btnViewGrid.classList.remove('active');
        btnViewGrid.setAttribute('aria-pressed', 'false');
        instancesGridContainer.style.display = 'none';
        instancesTableContainer.style.display = 'block';
    }
}

// ==========================================
// DATA LOADING
// ==========================================
async function loadData(showToastNotification = false) {
    try {
        errorStateContainer.innerHTML = '';
        instancesGridContainer.innerHTML = renderLoadingSkeleton({ type: 'cards', count: 3 });
        instancesTableBody.innerHTML = renderLoadingSkeleton({ type: 'table', count: 3 });
        catalogGridContainer.innerHTML = renderLoadingSkeleton({ type: 'cards', count: 3 });

        const [providersRes, instancesRes] = await Promise.all([
            IntegrationCoreApi.listProviders(),
            IntegrationCoreApi.listInstances()
        ]);

        allProviders = providersRes || [];
        allInstances = instancesRes || [];

        populateProviderDropdown();
        applyFilters();
        updateKpis();
        await Promise.all([loadCatalogPage(), loadCatalogCategories()]);
        await Promise.allSettled([loadRolePermissions(), loadConsents()]);

        if (showToastNotification) {
            showToast('Integration data synchronized successfully', 'success');
        }
    } catch (err) {
        console.error('Failed to load integration data:', err);
        errorStateContainer.innerHTML = renderErrorState({
            title: 'Synchronization Error',
            message: err.message || 'Unable to retrieve integration instances and providers from server.'
        });
        document.getElementById('btnRetryLoad')?.addEventListener('click', () => loadData(true));
        instancesGridContainer.innerHTML = '';
        instancesTableBody.innerHTML = `<tr><td colspan="7" style="text-align:center; color:var(--ir-danger);">${escapeHtml(err.message)}</td></tr>`;
        catalogGridContainer.innerHTML = '';
    }
}

function updateKpis() {
    kpiTotalProviders.textContent = allProviders.length;
    kpiTotalInstances.textContent = allInstances.length;

    const connected = allInstances.filter(i => i.status === 'CONNECTED').length;
    const pending = allInstances.filter(i => i.status !== 'CONNECTED').length;

    kpiConnectedInstances.textContent = connected;
    kpiPendingInstances.textContent = pending;
}

function populateProviderDropdown() {
    regProviderId.innerHTML = '<option value="">Select a provider...</option>';
    allProviders.forEach(p => {
        const opt = document.createElement('option');
        opt.value = p.providerId;
        opt.textContent = `${p.name} (${p.category})`;
        regProviderId.appendChild(opt);
    });
}

// ==========================================
// FILTERING & RENDERING
// ==========================================
function applyFilters() {
    // 1. Filter Instances
    const filteredInstances = allInstances.filter(inst => {
        const matchesScope = !currentScope || inst.scope === currentScope;
        const matchesCategory = !currentCategory || inst.providerCategory === currentCategory;
        const matchesStatus = !currentStatus || inst.status === currentStatus;
        const matchesSearch = !searchQuery ||
            inst.name.toLowerCase().includes(searchQuery) ||
            inst.instanceKey.toLowerCase().includes(searchQuery) ||
            (inst.providerName && inst.providerName.toLowerCase().includes(searchQuery)) ||
            (inst.providerId && inst.providerId.toLowerCase().includes(searchQuery));
        return matchesScope && matchesCategory && matchesStatus && matchesSearch;
    });

    renderInstances(filteredInstances);

    // 2. Filter Providers
    const filteredProviders = allProviders.filter(prov => {
        const matchesScope = !currentScope || (prov.supportedScopes && prov.supportedScopes.includes(currentScope));
        const matchesCategory = !currentCategory || prov.category === currentCategory;
        const matchesSearch = !searchQuery ||
            prov.name.toLowerCase().includes(searchQuery) ||
            prov.providerId.toLowerCase().includes(searchQuery) ||
            (prov.description && prov.description.toLowerCase().includes(searchQuery));
        return matchesScope && matchesCategory && matchesSearch;
    });

    renderProviders(filteredProviders);
}

function renderInstances(instances) {
    instanceCountLabel.textContent = `Showing ${instances.length} of ${allInstances.length} instances`;

    if (!instances || instances.length === 0) {
        const emptyHtml = renderEmptyState({
            title: 'No Integration Instances Found',
            description: currentScope || searchQuery || currentCategory || currentStatus
                ? 'No instances match your current filter or search criteria.'
                : 'No integration instances have been created yet. Register your first connection below.',
            actionText: '+ Register Instance',
            actionId: 'btnEmptyRegister'
        });
        instancesGridContainer.innerHTML = emptyHtml;
        instancesTableBody.innerHTML = `<tr><td colspan="7">${emptyHtml}</td></tr>`;
        paginationContainer.innerHTML = '';
        document.getElementById('btnEmptyRegister')?.addEventListener('click', () => openRegisterModal());
        return;
    }

    // Pagination slice
    const totalPages = Math.ceil(instances.length / PAGE_SIZE);
    if (currentPage > totalPages) currentPage = 1;
    const startIndex = (currentPage - 1) * PAGE_SIZE;
    const paginatedInstances = instances.slice(startIndex, startIndex + PAGE_SIZE);

    // Render Grid
    instancesGridContainer.innerHTML = paginatedInstances.map(inst => {
        const canManage = PermissionGate.canManage(userContext, inst.scope, inst.companyId);
        return renderInstanceCard(inst, { canManage });
    }).join('');

    // Render Table
    instancesTableBody.innerHTML = paginatedInstances.map(inst => {
        const canManage = PermissionGate.canManage(userContext, inst.scope, inst.companyId);
        const scopeBadge = renderOwnershipBadge(inst.scope, inst.companyName || inst.userName);
        const statusBadge = renderStatusBadge(inst.status, inst.statusMessage);

        const dateStr = inst.updatedAt ? new Date(inst.updatedAt).toLocaleDateString(undefined, {
            month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit'
        }) : '-';

        return `
            <tr>
                <td>
                    <div style="font-weight:700; color:var(--ir-text-primary);">${escapeHtml(inst.name)}</div>
                    <div style="font-size:0.75rem; color:var(--ir-text-muted); font-family:var(--ir-font-mono);">${escapeHtml(inst.instanceKey)}</div>
                </td>
                <td>
                    <div style="font-weight:600;">${escapeHtml(inst.providerName || inst.providerId)}</div>
                    <div style="font-size:0.75rem; color:var(--ir-text-muted);">${escapeHtml(inst.providerCategory || '')}</div>
                </td>
                <td>${scopeBadge}</td>
                <td><span style="font-size:0.82rem; color:var(--ir-text-secondary);">${escapeHtml(inst.companyName || inst.userName || 'Platform-wide')}</span></td>
                <td>${statusBadge}</td>
                <td style="font-size:0.8rem; color:var(--ir-text-muted);">${escapeHtml(dateStr)}</td>
                <td style="text-align:right;">
                    <div style="display:inline-flex; gap:6px; justify-content:flex-end;">
                        <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-inspect-instance" data-id="${inst.id}">
                            Details
                        </button>
                        <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-inspect-owner" data-id="${inst.id}">
                            Ownership
                        </button>
                        <button type="button" class="ir-btn ir-btn-secondary ir-btn-sm btn-view-trail" data-id="${inst.id}">
                            Trail
                        </button>
                        ${canManage ? `
                            <button type="button" class="ir-btn ir-btn-primary ir-btn-sm btn-manage-state" data-id="${inst.id}">
                                State
                            </button>
                            <button type="button" class="ir-btn ir-btn-danger ir-btn-sm btn-delete-instance" data-id="${inst.id}">
                                &times;
                            </button>
                        ` : ''}
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    // Render Pagination Controls
    paginationContainer.innerHTML = renderPagination({
        currentPage,
        totalPages,
        totalItems: instances.length,
        pageSize: PAGE_SIZE
    });

    // Pagination events
    document.getElementById('btnPagePrev')?.addEventListener('click', () => {
        if (currentPage > 1) {
            currentPage--;
            renderInstances(instances);
        }
    });
    document.getElementById('btnPageNext')?.addEventListener('click', () => {
        if (currentPage < totalPages) {
            currentPage++;
            renderInstances(instances);
        }
    });

    // Attach row/card button events
    const attachHandlers = (root) => {
        root.querySelectorAll('.btn-inspect-instance').forEach(btn => {
            btn.addEventListener('click', () => openInstanceDrawer(Number(btn.dataset.id)));
        });
        root.querySelectorAll('.btn-inspect-owner').forEach(btn => {
            btn.addEventListener('click', () => openOwnershipModal(Number(btn.dataset.id)));
        });
        root.querySelectorAll('.btn-view-trail').forEach(btn => {
            btn.addEventListener('click', () => openActivityModal(Number(btn.dataset.id)));
        });
        root.querySelectorAll('.btn-manage-state').forEach(btn => {
            btn.addEventListener('click', () => openStatusModal(Number(btn.dataset.id)));
        });
        root.querySelectorAll('.btn-delete-instance').forEach(btn => {
            btn.addEventListener('click', () => handleDeleteInstance(Number(btn.dataset.id)));
        });
    };

    attachHandlers(instancesGridContainer);
    attachHandlers(instancesTableBody);
}

function renderProviders(providers) {
    catalogCountLabel.textContent = `Showing ${providers.length} of ${allProviders.length} providers`;

    if (!providers || providers.length === 0) {
        catalogGridContainer.innerHTML = renderEmptyState({
            title: 'No Providers Match Filter',
            description: 'No third-party catalog providers match your search or category selection.'
        });
        return;
    }

    const canManageCatalog = userContext.isPlatformAdmin;
    catalogGridContainer.innerHTML = providers.map(p => renderProviderCard(p, { canManageCatalog })).join('');

    // Attach Provider Details handlers
    catalogGridContainer.querySelectorAll('.btn-provider-details').forEach(btn => {
        btn.addEventListener('click', () => {
            openProviderDrawer(btn.dataset.providerId);
        });
    });

    // Attach Admin Edit handlers
    catalogGridContainer.querySelectorAll('.btn-edit-provider').forEach(btn => {
        btn.addEventListener('click', () => {
            openProviderAdminModal(btn.dataset.providerId);
        });
    });

    // Attach Configure Instance handlers
    catalogGridContainer.querySelectorAll('.btn-configure-provider').forEach(btn => {
        btn.addEventListener('click', () => {
            openRegisterModal(btn.dataset.providerId, btn.dataset.providerName);
        });
    });
}

// ==========================================
// MODULE 05: CATALOG & DRAWER CONTROLS
// ==========================================
async function loadCatalogPage() {
    try {
        catalogGridContainer.innerHTML = renderLoadingSkeleton({ type: 'cards', count: 3 });

        const params = {
            page: catalogCurrentPage,
            size: CATALOG_PAGE_SIZE,
            sortBy: 'name',
            sortDir: 'ASC'
        };

        if (catalogSearchQuery) params.search = catalogSearchQuery;
        if (catalogCurrentCategory) params.category = catalogCurrentCategory;
        if (catalogCurrentAuthType) params.authenticationMethod = catalogCurrentAuthType;
        if (catalogCurrentLifecycle) params.lifecycleStatus = catalogCurrentLifecycle;
        if (currentScope) params.supportedScope = currentScope;

        const response = await IntegrationCoreApi.getCatalog(params);
        const items = response.items || [];
        const totalItems = response.totalItems !== undefined ? response.totalItems : items.length;
        const totalPages = response.totalPages !== undefined ? response.totalPages : 1;

        catalogCountLabel.textContent = `Showing ${items.length} of ${totalItems} providers`;

        if (items.length === 0) {
            catalogGridContainer.innerHTML = renderEmptyState({
                title: 'No Integration Providers Found',
                description: 'No catalog providers match your filter criteria.'
            });
            catalogPaginationContainer.innerHTML = '';
            return;
        }

        const canManageCatalog = userContext.isPlatformAdmin;
        catalogGridContainer.innerHTML = items.map(p => renderProviderCard(p, { canManageCatalog })).join('');

        // Attach handlers
        catalogGridContainer.querySelectorAll('.btn-provider-details').forEach(btn => {
            btn.addEventListener('click', () => openProviderDrawer(btn.dataset.providerId));
        });

        catalogGridContainer.querySelectorAll('.btn-edit-provider').forEach(btn => {
            btn.addEventListener('click', () => openProviderAdminModal(btn.dataset.providerId));
        });

        catalogGridContainer.querySelectorAll('.btn-configure-provider').forEach(btn => {
            btn.addEventListener('click', () => openRegisterModal(btn.dataset.providerId, btn.dataset.providerName));
        });

        // Render Catalog Pagination
        catalogPaginationContainer.innerHTML = renderPagination({
            currentPage: catalogCurrentPage + 1,
            totalPages: Math.max(1, totalPages),
            totalItems,
            pageSize: CATALOG_PAGE_SIZE
        });

        document.getElementById('catalogPaginationContainer')?.querySelector('#btnPagePrev')?.addEventListener('click', () => {
            if (catalogCurrentPage > 0) {
                catalogCurrentPage--;
                loadCatalogPage();
            }
        });
        document.getElementById('catalogPaginationContainer')?.querySelector('#btnPageNext')?.addEventListener('click', () => {
            if (catalogCurrentPage < totalPages - 1) {
                catalogCurrentPage++;
                loadCatalogPage();
            }
        });

    } catch (err) {
        console.error('Failed to load catalog page:', err);
        catalogGridContainer.innerHTML = renderErrorState({
            title: 'Catalog Retrieval Error',
            message: err.message || 'Unable to load integration catalog.'
        });
    }
}

async function loadCatalogCategories() {
    try {
        const categories = await IntegrationCoreApi.getCatalogCategories();
        if (catalogFilterCategory && Array.isArray(categories)) {
            catalogFilterCategory.innerHTML = '<option value="">All Categories</option>' +
                categories.map(c => `<option value="${escapeHtml(c.category)}">${escapeHtml(c.displayName)} (${c.providerCount})</option>`).join('');
        }
    } catch (err) {
        console.warn('Failed to load catalog category counts:', err);
    }
}

async function openProviderDrawer(providerKey) {
    try {
        const provider = await IntegrationCoreApi.getCatalogProviderDetails(providerKey);
        currentActiveDrawerProvider = provider;

        drawerProviderTitle.textContent = provider.name || providerKey;
        drawerProviderKey.textContent = provider.providerKey || provider.providerId;
        drawerProviderCategoryBadge.textContent = provider.category || 'GENERAL';
        drawerProviderDescription.textContent = provider.description || '';

        // Honest connection badge
        if (provider.connectionSupported) {
            drawerProviderConnectionBadge.textContent = '● Ready to Connect';
            drawerProviderConnectionBadge.style.background = 'var(--ir-success-light)';
            drawerProviderConnectionBadge.style.color = 'var(--ir-success-hover)';
            drawerProviderConnectionBadge.style.border = '1px solid var(--ir-success-border)';
        } else {
            drawerProviderConnectionBadge.textContent = 'Catalog Reference • Adapter Planned';
            drawerProviderConnectionBadge.style.background = '#F1F5F9';
            drawerProviderConnectionBadge.style.color = '#64748B';
            drawerProviderConnectionBadge.style.border = '1px solid #CBD5E1';
        }

        drawerProviderLifecycleBadge.textContent = provider.status || 'ACTIVE';

        if (provider.detailedDescription) {
            drawerProviderDetailedDescription.textContent = provider.detailedDescription;
            drawerDetailedDescGroup.style.display = 'block';
        } else {
            drawerDetailedDescGroup.style.display = 'none';
        }

        drawerProviderAuthType.textContent = provider.authType || 'NONE';
        drawerProviderType.textContent = provider.providerType || 'EXTERNAL_SERVICE';

        drawerProviderScopes.innerHTML = (provider.supportedScopes || [])
            .map(s => renderOwnershipBadge(s)).join(' ');

        drawerProviderCapabilities.innerHTML = (provider.supportedCapabilities || [])
            .map(cap => `<span class="ir-badge" style="background:#F1F5F9; color:#475569; border:1px solid #E2E8F0;">${escapeHtml(cap)}</span>`)
            .join(' ');

        if (provider.docsUrl) {
            drawerDocsLink.href = provider.docsUrl;
            drawerDocsLink.style.display = 'inline-flex';
        } else {
            drawerDocsLink.style.display = 'none';
        }

        if (provider.websiteUrl) {
            drawerWebsiteLink.href = provider.websiteUrl;
            drawerWebsiteLink.style.display = 'inline-flex';
        } else {
            drawerWebsiteLink.style.display = 'none';
        }

        drawerProviderBackdrop.classList.add('active');
    } catch (err) {
        showToast(err.message || 'Failed to open provider details', 'danger');
    }
}

function closeProviderDrawer() {
    drawerProviderBackdrop.classList.remove('active');
    currentActiveDrawerProvider = null;
}

async function openProviderAdminModal(providerKey = null) {
    formProviderAdmin.reset();
    if (providerKey) {
        // Edit Mode
        adminIsEditMode.value = 'true';
        modalProviderAdminTitle.textContent = 'Edit Integration Provider';
        adminProviderKey.value = providerKey;
        adminProviderKey.readOnly = true;

        try {
            const provider = await IntegrationCoreApi.getCatalogProviderDetails(providerKey);
            adminProviderName.value = provider.name || '';
            adminProviderDescription.value = provider.description || '';
            adminProviderDetailedDescription.value = provider.detailedDescription || '';
            adminProviderCategory.value = provider.category || 'COMMUNICATIONS';
            adminProviderAuthType.value = provider.authType || 'OAUTH2';
            adminProviderType.value = provider.providerType || 'EXTERNAL_SERVICE';
            adminProviderLifecycle.value = provider.status || 'ACTIVE';
            adminProviderDocsUrl.value = provider.docsUrl || '';
            adminProviderWebsiteUrl.value = provider.websiteUrl || '';
            adminAdapterImplemented.checked = Boolean(provider.adapterImplemented);

            const scopes = provider.supportedScopes || [];
            document.querySelectorAll('input[name="adminScope"]').forEach(cb => {
                cb.checked = scopes.includes(cb.value);
            });
        } catch (err) {
            showToast(err.message || 'Failed to load provider definition for edit', 'danger');
            return;
        }
    } else {
        // Create Mode
        adminIsEditMode.value = 'false';
        modalProviderAdminTitle.textContent = 'Register Integration Provider';
        adminProviderKey.readOnly = false;
        adminProviderLifecycle.value = 'DRAFT';
    }

    openModal(modalProviderAdmin);
}

async function handleProviderAdminSubmit(e) {
    e.preventDefault();

    const isEdit = adminIsEditMode.value === 'true';
    const key = adminProviderKey.value.trim().toLowerCase();
    const name = adminProviderName.value.trim();
    const description = adminProviderDescription.value.trim();
    const detailedDescription = adminProviderDetailedDescription.value.trim() || null;
    const category = adminProviderCategory.value;
    const authType = adminProviderAuthType.value;
    const providerType = adminProviderType.value;
    const lifecycleStatus = adminProviderLifecycle.value;
    const docsUrl = adminProviderDocsUrl.value.trim() || null;
    const websiteUrl = adminProviderWebsiteUrl.value.trim() || null;
    const adapterImplemented = adminAdapterImplemented.checked;

    const selectedScopes = Array.from(document.querySelectorAll('input[name="adminScope"]:checked')).map(cb => cb.value);
    if (selectedScopes.length === 0) {
        showToast('At least one supported scope must be selected', 'danger');
        return;
    }

    const payload = {
        name,
        description,
        detailedDescription,
        category,
        authType,
        providerType,
        supportedScopes: selectedScopes,
        docsUrl,
        websiteUrl,
        adapterImplemented
    };

    try {
        btnSubmitProviderAdmin.disabled = true;
        btnSubmitProviderAdmin.textContent = 'Saving...';

        if (isEdit) {
            await IntegrationCoreApi.updateCatalogProvider(key, payload);
            // If lifecycle changed, send lifecycle status update
            await IntegrationCoreApi.changeProviderLifecycle(key, {
                targetStatus: lifecycleStatus,
                reason: 'Administrative registry update via Integration Hub'
            });
            showToast(`Provider '${name}' updated successfully!`, 'success');
        } else {
            payload.providerKey = key;
            payload.lifecycleStatus = lifecycleStatus;
            await IntegrationCoreApi.createCatalogProvider(payload);
            showToast(`Provider '${name}' created in registry successfully!`, 'success');
        }

        closeModal(modalProviderAdmin);
        await loadCatalogPage();
        await loadCatalogCategories();
    } catch (err) {
        showToast(err.message || 'Failed to save provider in registry', 'danger');
    } finally {
        btnSubmitProviderAdmin.disabled = false;
        btnSubmitProviderAdmin.textContent = 'Save Provider';
    }
}

// ==========================================
// MODAL ACTIONS
// ==========================================
function openRegisterModal(preselectProviderId = null, preselectProviderName = null) {
    formRegisterInstance.reset();
    if (preselectProviderId) {
        regProviderId.value = preselectProviderId;
        regName.value = preselectProviderName ? `${preselectProviderName} Connection` : '';
    }
    openModal(modalRegister);
}

async function handleRegisterSubmit(e) {
    e.preventDefault();

    const providerId = regProviderId.value.trim();
    const name = regName.value.trim();
    const scope = regScope.value;
    const companyIdStr = regCompanyId ? regCompanyId.value.trim() : '';
    const configMetadata = regConfigMetadata.value.trim();

    if (configMetadata) {
        try {
            JSON.parse(configMetadata);
        } catch (jsonErr) {
            showToast('Configuration metadata must be valid JSON', 'danger');
            return;
        }
    }

    const payload = {
        providerId,
        name,
        scope,
        configMetadata: configMetadata || null
    };

    if (scope === 'COMPANY' && userContext.isPlatformAdmin && companyIdStr) {
        payload.companyId = Number(companyIdStr);
    }

    try {
        btnSubmitRegister.disabled = true;
        btnSubmitRegister.textContent = 'Registering...';

        const created = await IntegrationCoreApi.createInstance(payload);
        closeModal(modalRegister);
        showToast(`Registered instance '${created.name}' successfully!`, 'success');
        await loadData();
    } catch (err) {
        showToast(err.message || 'Failed to create integration instance', 'danger');
    } finally {
        btnSubmitRegister.disabled = false;
        btnSubmitRegister.textContent = 'Register Instance';
    }
}

function openStatusModal(instanceId) {
    const inst = allInstances.find(i => i.id === instanceId);
    if (!inst) return;

    statusInstanceId.value = inst.id;
    statusInstanceName.textContent = inst.name;
    statusCurrentBadge.innerHTML = renderStatusBadge(inst.status, inst.statusMessage);
    statusReason.value = '';

    statusTargetState.innerHTML = '';
    const permitted = inst.permittedNextStates || [];
    if (permitted.length === 0) {
        statusTargetState.innerHTML = '<option value="">No permitted transitions available</option>';
        btnSubmitStatus.disabled = true;
    } else {
        btnSubmitStatus.disabled = false;
        permitted.forEach(st => {
            const opt = document.createElement('option');
            opt.value = st;
            opt.textContent = `${st}`;
            statusTargetState.appendChild(opt);
        });
    }

    openModal(modalStatus);
}

async function handleChangeStatusSubmit(e) {
    e.preventDefault();
    const id = Number(statusInstanceId.value);
    const targetStatus = statusTargetState.value;
    const reason = statusReason.value.trim();

    if (!targetStatus) return;

    try {
        btnSubmitStatus.disabled = true;
        btnSubmitStatus.textContent = 'Updating...';

        const updated = await IntegrationCoreApi.changeStatus(id, targetStatus, reason);
        closeModal(modalStatus);
        showToast(`Status updated to ${updated.status}`, 'success');
        await loadData();
    } catch (err) {
        showToast(err.message || 'Failed to transition status', 'danger');
    } finally {
        btnSubmitStatus.disabled = false;
        btnSubmitStatus.textContent = 'Apply Transition';
    }
}

async function openActivityModal(instanceId) {
    openModal(modalActivity);
    activityTableBody.innerHTML = '<tr><td colspan="5" style="text-align:center;">Loading activity trail...</td></tr>';

    try {
        const activities = await IntegrationCoreApi.getInstanceActivity(instanceId);
        if (!activities || activities.length === 0) {
            activityTableBody.innerHTML = '<tr><td colspan="5" style="text-align:center;">No activity trail recorded for this instance yet.</td></tr>';
            return;
        }

        activityTableBody.innerHTML = activities.map(act => {
            const time = act.createdAt ? new Date(act.createdAt).toLocaleString() : '-';
            const trans = (act.previousStatus || act.newStatus)
                ? `${act.previousStatus || 'INIT'} &rarr; ${act.newStatus || '-'}`
                : '-';

            return `
                <tr>
                    <td style="font-size:0.78rem; color:var(--ir-text-muted);">${escapeHtml(time)}</td>
                    <td><span class="ir-badge" style="background:#F1F5F9; color:#1E293B; border:1px solid #CBD5E1;">${escapeHtml(act.eventType)}</span></td>
                    <td style="font-weight:600; font-size:0.8rem;">${trans}</td>
                    <td>
                        <div style="font-weight:600;">${escapeHtml(act.performedBy)}</div>
                        <div style="font-size:0.72rem; color:var(--ir-text-muted);">${escapeHtml(act.userRole)}</div>
                    </td>
                    <td style="font-size:0.82rem; color:var(--ir-text-secondary);">${escapeHtml(act.details || '-')}</td>
                </tr>
            `;
        }).join('');
    } catch (err) {
        activityTableBody.innerHTML = `<tr><td colspan="5" style="text-align:center; color:var(--ir-danger);">${escapeHtml(err.message)}</td></tr>`;
    }
}

async function openOwnershipModal(instanceId) {
    const inst = allInstances.find(i => i.id === instanceId);
    if (!inst) return;

    currentOwnershipInstanceId = instanceId;
    openModal(modalOwnership);

    ownInstanceName.textContent = inst.name;
    ownInstanceKey.textContent = inst.instanceKey;
    ownScopeBadge.innerHTML = renderOwnershipBadge(inst.scope);
    ownCompanyName.textContent = 'Loading...';
    ownCompanyMeta.textContent = '';
    ownUserName.textContent = 'Loading...';
    ownUserMeta.textContent = '';
    ownIntegrityBadge.textContent = 'Checking...';
    ownIntegrityBadge.className = 'ir-badge';
    ownIntegrityNotes.textContent = 'Inspecting structural tenant invariants...';
    btnOpenTransferFromOwnership.style.display = 'none';

    try {
        const ownership = await IntegrationCoreApi.getOwnership(instanceId);

        ownScopeBadge.innerHTML = renderOwnershipBadge(ownership.scope);
        if (ownership.scope === 'COMPANY') {
            ownCompanyName.textContent = ownership.companyName || `Company #${ownership.companyId}`;
            ownCompanyMeta.textContent = `Company ID: ${ownership.companyId ?? 'N/A'}`;
            ownUserName.textContent = 'N/A (Organization Scoped)';
            ownUserMeta.textContent = 'No individual user bound';
        } else if (ownership.scope === 'PERSONAL_USER') {
            ownCompanyName.textContent = 'N/A (Personal Scoped)';
            ownCompanyMeta.textContent = 'No company bound';
            ownUserName.textContent = ownership.userName || `User #${ownership.userId}`;
            ownUserMeta.textContent = `User ID: ${ownership.userId ?? 'N/A'}`;
        } else {
            ownCompanyName.textContent = 'Platform / System';
            ownCompanyMeta.textContent = 'Platform-wide resource';
            ownUserName.textContent = 'System Owned';
            ownUserMeta.textContent = 'Platform-level execution';
        }

        if (ownership.invariantsValid) {
            ownIntegrityBadge.textContent = 'Valid Invariants';
            ownIntegrityBadge.style.backgroundColor = '#ECFDF5';
            ownIntegrityBadge.style.color = '#065F46';
            ownIntegrityBadge.style.borderColor = '#A7F3D0';
            ownIntegrityNotes.textContent = 'Structural ownership invariants verified. Scope matches tenant references.';
        } else {
            ownIntegrityBadge.textContent = 'Invariant Violations';
            ownIntegrityBadge.style.backgroundColor = '#FEF2F2';
            ownIntegrityBadge.style.color = '#991B1B';
            ownIntegrityBadge.style.borderColor = '#FECACA';
            const issues = (ownership.integrityIssues || []).join('; ');
            ownIntegrityNotes.textContent = `Violations detected: ${issues}`;
        }

        ownCreatedBy.textContent = ownership.createdBy ? `User #${ownership.createdBy}` : 'System';
        ownCreatedAt.textContent = ownership.createdAt ? new Date(ownership.createdAt).toLocaleString() : '-';
        ownUpdatedBy.textContent = ownership.updatedBy ? `User #${ownership.updatedBy}` : 'System';
        ownUpdatedAt.textContent = ownership.updatedAt ? new Date(ownership.updatedAt).toLocaleString() : '-';

        const perms = ownership.callerPermissions || [];
        if (perms.includes('TRANSFER_OWNERSHIP') || userContext.isPlatformAdmin) {
            btnOpenTransferFromOwnership.style.display = 'inline-block';
        }
    } catch (err) {
        ownIntegrityBadge.textContent = 'Error';
        ownIntegrityNotes.textContent = `Failed to fetch ownership metadata: ${err.message}`;
        showToast(err.message || 'Failed to inspect ownership metadata', 'danger');
    }
}

async function handleVerifyOwnershipIntegrity(instanceId) {
    if (!instanceId) return;

    btnVerifyOwnershipIntegrity.disabled = true;
    btnVerifyOwnershipIntegrity.textContent = 'Verifying...';

    try {
        const result = await IntegrationCoreApi.verifyOwnership(instanceId);
        if (result.invariantsValid) {
            ownIntegrityBadge.textContent = 'Valid Invariants';
            ownIntegrityBadge.style.backgroundColor = '#ECFDF5';
            ownIntegrityBadge.style.color = '#065F46';
            ownIntegrityBadge.style.borderColor = '#A7F3D0';
            ownIntegrityNotes.textContent = 'Integrity verification passed: All tenant boundary invariants are structurally sound.';
            showToast('Ownership invariants verified successfully!', 'success');
        } else {
            ownIntegrityBadge.textContent = 'Violations Detected';
            ownIntegrityBadge.style.backgroundColor = '#FEF2F2';
            ownIntegrityBadge.style.color = '#991B1B';
            ownIntegrityBadge.style.borderColor = '#FECACA';
            const issues = (result.integrityIssues || []).join('; ');
            ownIntegrityNotes.textContent = `Verification warnings: ${issues}`;
            showToast('Ownership invariant violations detected!', 'danger');
        }
    } catch (err) {
        showToast(err.message || 'Invariant verification check failed', 'danger');
    } finally {
        btnVerifyOwnershipIntegrity.disabled = false;
        btnVerifyOwnershipIntegrity.innerHTML = '&#10003; Verify Invariants';
    }
}

function openTransferModal(instanceId) {
    const inst = allInstances.find(i => i.id === instanceId);
    if (!inst) return;

    formTransferOwnership.reset();
    transferInstanceId.value = inst.id;
    transferInstanceName.textContent = inst.name;
    transferTargetScope.value = inst.scope === 'PERSONAL_USER' ? 'COMPANY' : 'PERSONAL_USER';
    handleTransferScopeChange();
    openModal(modalTransfer);
}

function handleTransferScopeChange() {
    const target = transferTargetScope.value;
    if (target === 'COMPANY') {
        transferCompanyGroup.style.display = 'block';
        transferUserGroup.style.display = 'none';
        transferTargetCompanyId.required = true;
        transferTargetUserId.required = false;
    } else if (target === 'PERSONAL_USER') {
        transferCompanyGroup.style.display = 'none';
        transferUserGroup.style.display = 'block';
        transferTargetCompanyId.required = false;
        transferTargetUserId.required = true;
    } else { // PLATFORM
        transferCompanyGroup.style.display = 'none';
        transferUserGroup.style.display = 'none';
        transferTargetCompanyId.required = false;
        transferTargetUserId.required = false;
    }
}

async function handleTransferSubmit(e) {
    e.preventDefault();

    const id = Number(transferInstanceId.value);
    const targetScope = transferTargetScope.value;
    const reason = transferReason.value.trim();

    const payload = { targetScope, reason };

    if (targetScope === 'COMPANY') {
        const cId = transferTargetCompanyId.value.trim();
        if (!cId) {
            showToast('Target Company ID is required for COMPANY scope', 'danger');
            return;
        }
        payload.targetCompanyId = Number(cId);
    } else if (targetScope === 'PERSONAL_USER') {
        const uId = transferTargetUserId.value.trim();
        if (!uId) {
            showToast('Target User ID is required for PERSONAL_USER scope', 'danger');
            return;
        }
        payload.targetUserId = Number(uId);
    }

    try {
        btnSubmitTransfer.disabled = true;
        btnSubmitTransfer.textContent = 'Transferring...';

        const updated = await IntegrationCoreApi.transferOwnership(id, payload);
        closeModal(modalTransfer);
        showToast(`Ownership transferred to ${updated.scope} successfully!`, 'success');
        await loadData();
    } catch (err) {
        showToast(err.message || 'Failed to transfer ownership', 'danger');
    } finally {
        btnSubmitTransfer.disabled = false;
        btnSubmitTransfer.textContent = 'Execute Transfer';
    }
}

async function handleDeleteInstance(instanceId) {
    const inst = allInstances.find(i => i.id === instanceId);
    const name = inst ? inst.name : `#${instanceId}`;

    const confirmed = await ConfirmationDialog.confirm({
        title: 'Delete Integration Instance',
        message: `Are you sure you want to delete integration instance '${name}'? This will disconnect the integration, revoke access tokens, and remove configuration.`,
        confirmText: 'Delete Instance',
        cancelText: 'Cancel',
        isDangerous: true
    });

    if (!confirmed) return;

    try {
        await IntegrationCoreApi.deleteInstance(instanceId);
        showToast(`Integration instance '${name}' deleted successfully`, 'success');
        await loadData();
    } catch (err) {
        showToast(err.message || 'Failed to delete integration instance', 'danger');
    }
}

// Helpers
function openModal(modal) {
    if (modal) modal.classList.add('open');
}

function closeModal(modal) {
    if (modal) modal.classList.remove('open');
}

function openDrawer(drawer) {
    if (drawer) drawer.classList.add('active');
}

function closeDrawer(drawer) {
    if (drawer) drawer.classList.remove('active');
}

// ============================================================================
// MODULE 06 — UNIVERSAL ADD INTEGRATION WIZARD ENGINE
// ============================================================================

const WIZARD_STAGE_NAMES = {
    1: 'Select Provider',
    2: 'Select Scope',
    3: 'Review Requirements',
    4: 'Configure Connection',
    5: 'Authorize Provider',
    6: 'Validate Connection',
    7: 'Review & Confirm',
    8: 'Setup Complete'
};

/**
 * Launch the Universal Add Integration Wizard.
 * Initiates an authorized wizard session on the backend.
 */
async function openWizard(preselectedProviderId = null) {
    try {
        clearWizardError();
        // Create an authorized setup session on the backend
        const session = await IntegrationCoreApi.createWizardSession();
        currentWizardSession = session;
        currentWizardStage = 1;
        currentWizardProvider = null;
        currentWizardScope = null;
        currentWizardCompanyId = userContext.companyId;
        currentWizardRequirements = null;
        currentWizardInstanceName = '';

        openModal(modalWizard);
        renderWizardProgress(1);

        // Populate category dropdown
        populateWizardCategoryFilter();

        // Load providers into Stage 1
        filterAndRenderWizardProviders();

        // Auto-select if a provider was explicitly chosen from catalog drawer
        if (preselectedProviderId) {
            const match = allProviders.find(p => p.id === preselectedProviderId || p.providerKey === preselectedProviderId);
            if (match) {
                await selectWizardProviderItem(match);
            }
        }
    } catch (err) {
        showToast(err.message || 'Failed to start integration wizard session', 'danger');
    }
}

function showWizardError(msg) {
    if (wizErrorBanner) {
        wizErrorBanner.textContent = msg;
        wizErrorBanner.style.display = 'block';
    }
}

function clearWizardError() {
    if (wizErrorBanner) {
        wizErrorBanner.textContent = '';
        wizErrorBanner.style.display = 'none';
    }
}

function renderWizardProgress(stageNum) {
    currentWizardStage = stageNum;
    clearWizardError();

    // Update label
    if (wizStepIndicatorLabel) {
        wizStepIndicatorLabel.textContent = `Step ${stageNum} of 8: ${WIZARD_STAGE_NAMES[stageNum]}`;
    }

    // Update Stepper circles and lines
    if (wizStepper) {
        const items = wizStepper.querySelectorAll('.wiz-step-item');
        items.forEach(item => {
            const step = Number(item.dataset.step);
            item.classList.remove('active', 'completed');
            if (step < stageNum) {
                item.classList.add('completed');
            } else if (step === stageNum) {
                item.classList.add('active');
            }
        });

        const lines = wizStepper.querySelectorAll('.wiz-step-line');
        lines.forEach(line => {
            const lineNum = Number(line.dataset.line);
            line.classList.remove('active');
            if (lineNum < stageNum) {
                line.classList.add('active');
            }
        });
    }

    // Toggle Stage Containers
    const stages = [wizStage1, wizStage2, wizStage3, wizStage4, wizStage5, wizStage6, wizStage7, wizStage8];
    stages.forEach((container, idx) => {
        if (container) {
            container.style.display = (idx + 1 === stageNum) ? 'block' : 'none';
        }
    });

    // Toggle Navigation Buttons
    if (wizBtnBack) {
        wizBtnBack.style.display = (stageNum > 1 && stageNum < 8) ? 'inline-flex' : 'none';
    }

    if (wizBtnNext) {
        if (stageNum === 8) {
            wizBtnNext.style.display = 'none';
            wizBtnCancel.textContent = 'Close';
        } else if (stageNum === 7) {
            wizBtnNext.style.display = 'inline-flex';
            wizBtnNext.textContent = 'Finish & Connect \u2713';
            wizBtnCancel.textContent = 'Cancel';
        } else if (stageNum === 6) {
            wizBtnNext.style.display = 'inline-flex';
            wizBtnNext.textContent = 'Next: Review \u2192';
            wizBtnCancel.textContent = 'Cancel';
        } else {
            wizBtnNext.style.display = 'inline-flex';
            wizBtnNext.textContent = 'Continue \u2192';
            wizBtnCancel.textContent = 'Cancel';
        }
    }
}

// -------------------------------------------------------------
// STAGE 1: PROVIDER SELECTION
// -------------------------------------------------------------
function populateWizardCategoryFilter() {
    if (!wizFilterCategory) return;
    const currentVal = wizFilterCategory.value;
    wizFilterCategory.innerHTML = '<option value="">All Categories</option>';
    const categories = Array.from(new Set(allProviders.map(p => p.category).filter(Boolean))).sort();
    categories.forEach(cat => {
        const opt = document.createElement('option');
        opt.value = cat;
        opt.textContent = cat;
        if (cat === currentVal) opt.selected = true;
        wizFilterCategory.appendChild(opt);
    });
}

function filterAndRenderWizardProviders() {
    if (!wizProviderGrid) return;

    const q = wizSearchProvider ? wizSearchProvider.value.trim().toLowerCase() : '';
    const cat = wizFilterCategory ? wizFilterCategory.value : '';

    const list = allProviders.filter(p => {
        const matchQ = !q || p.name.toLowerCase().includes(q) ||
            (p.providerKey && p.providerKey.toLowerCase().includes(q)) ||
            (p.description && p.description.toLowerCase().includes(q));
        const matchCat = !cat || p.category === cat;
        return matchQ && matchCat;
    });

    if (list.length === 0) {
        wizProviderGrid.innerHTML = `
            <div style="grid-column:1/-1; text-align:center; padding:32px; color:var(--ir-text-muted);">
                <p>No integration connectors found matching your query.</p>
            </div>
        `;
        return;
    }

    wizProviderGrid.innerHTML = list.map(prov => {
        const isSelected = currentWizardProvider && currentWizardProvider.id === prov.id;
        const borderStyle = isSelected ? 'border:2px solid var(--ir-primary); background:var(--ir-primary-light);' : 'border:1px solid var(--ir-border);';
        const readyBadge = prov.adapterImplemented
            ? `<span style="font-size:0.7rem; color:var(--ir-success); font-weight:700;">\u25cf Ready</span>`
            : `<span style="font-size:0.7rem; color:var(--ir-warning); font-weight:700;">\u25cf Roadmap</span>`;

        return `
            <div class="wiz-provider-card" data-provider-id="${prov.id}"
                 style="cursor:pointer; padding:14px; border-radius:var(--ir-radius-md); ${borderStyle} transition:var(--ir-transition); box-shadow:var(--ir-shadow-sm);">
                <div style="display:flex; justify-content:space-between; align-items:flex-start; margin-bottom:6px;">
                    <div style="font-weight:700; font-size:0.95rem; color:var(--ir-text-primary);">${escapeHtml(prov.name)}</div>
                    ${readyBadge}
                </div>
                <div style="font-size:0.75rem; color:var(--ir-text-muted); margin-bottom:6px;">
                    ${escapeHtml(prov.category || 'General')} &bull; ${escapeHtml(prov.authType || 'Standard')}
                </div>
                <div style="font-size:0.8rem; color:var(--ir-text-secondary); line-height:1.35; max-height:2.7em; overflow:hidden; text-overflow:ellipsis;">
                    ${escapeHtml(prov.description || 'Enterprise integration connector.')}
                </div>
            </div>
        `;
    }).join('');

    wizProviderGrid.querySelectorAll('.wiz-provider-card').forEach(card => {
        card.addEventListener('click', async () => {
            const pId = Number(card.dataset.providerId);
            const found = allProviders.find(p => p.id === pId);
            if (found) {
                await selectWizardProviderItem(found);
            }
        });
    });
}

async function selectWizardProviderItem(provider) {
    if (!currentWizardSession) return;
    try {
        clearWizardError();
        const updated = await IntegrationCoreApi.selectWizardProvider(currentWizardSession.sessionId, provider.id);
        currentWizardSession = updated;
        currentWizardProvider = provider;
        filterAndRenderWizardProviders();
    } catch (err) {
        showWizardError(err.message || 'Failed to select provider');
    }
}

// -------------------------------------------------------------
// STAGE 2: SCOPE SELECTION
// -------------------------------------------------------------
function renderWizardStage2() {
    if (!wizScopeCardsContainer || !currentWizardProvider) return;

    const supportedScopes = currentWizardProvider.supportedScopes || ['COMPANY'];
    const cards = [];

    // Personal Scope
    if (supportedScopes.includes('PERSONAL_USER')) {
        const isSelected = currentWizardScope === 'PERSONAL_USER';
        cards.push(`
            <div class="wiz-scope-card ${isSelected ? 'selected' : ''}" data-scope="PERSONAL_USER">
                <div style="font-weight:700; font-size:0.95rem; color:var(--ir-text-primary); margin-bottom:4px;">
                    Personal Scope (User-Owned)
                </div>
                <div style="font-size:0.8rem; color:var(--ir-text-secondary);">
                    This integration is bound exclusively to your user account. Only you can run actions and manage credentials.
                </div>
            </div>
        `);
    }

    // Company Scope
    if (supportedScopes.includes('COMPANY')) {
        const isSelected = currentWizardScope === 'COMPANY';
        const hasCompany = Boolean(userContext.companyId) || userContext.isPlatformAdmin;
        cards.push(`
            <div class="wiz-scope-card ${isSelected ? 'selected' : ''} ${!hasCompany ? 'disabled' : ''}" data-scope="COMPANY">
                <div style="font-weight:700; font-size:0.95rem; color:var(--ir-text-primary); margin-bottom:4px;">
                    Company Scope (Organization-Wide)
                </div>
                <div style="font-size:0.8rem; color:var(--ir-text-secondary);">
                    Available to authorized members of your company (${escapeHtml(userContext.companyName || 'Your Organization')}).
                </div>
            </div>
        `);
    }

    // Platform Scope (Super Admin only)
    if (supportedScopes.includes('PLATFORM')) {
        const isPlatformAllowed = userContext.isPlatformAdmin;
        const isSelected = currentWizardScope === 'PLATFORM';
        cards.push(`
            <div class="wiz-scope-card ${isSelected ? 'selected' : ''} ${!isPlatformAllowed ? 'disabled' : ''}" data-scope="PLATFORM">
                <div style="font-weight:700; font-size:0.95rem; color:var(--ir-text-primary); margin-bottom:4px;">
                    Platform Scope (Global HirrApp Instance)
                </div>
                <div style="font-size:0.8rem; color:var(--ir-text-secondary);">
                    Shared system-wide across all tenants and users. Requires Platform Administrator authorization.
                </div>
            </div>
        `);
    }

    wizScopeCardsContainer.innerHTML = cards.join('');

    // Toggle Company ID override for Super Admin
    if (userContext.isPlatformAdmin && currentWizardScope === 'COMPANY') {
        wizCompanyPickerGroup.style.display = 'block';
        if (wizCompanyIdInput && userContext.companyId) {
            wizCompanyIdInput.value = userContext.companyId;
        }
    } else {
        wizCompanyPickerGroup.style.display = 'none';
    }

    wizScopeCardsContainer.querySelectorAll('.wiz-scope-card:not(.disabled)').forEach(card => {
        card.addEventListener('click', () => {
            wizScopeCardsContainer.querySelectorAll('.wiz-scope-card').forEach(c => c.classList.remove('selected'));
            card.classList.add('selected');
            currentWizardScope = card.dataset.scope;
            if (userContext.isPlatformAdmin && currentWizardScope === 'COMPANY') {
                wizCompanyPickerGroup.style.display = 'block';
            } else {
                wizCompanyPickerGroup.style.display = 'none';
            }
        });
    });
}

// -------------------------------------------------------------
// STAGE 3: REQUIREMENTS REVIEW
// -------------------------------------------------------------
function renderWizardStage3() {
    if (!wizRequirementsContent || !currentWizardRequirements) return;
    const req = currentWizardRequirements;

    const permsHtml = (req.requiredPermissions && req.requiredPermissions.length > 0)
        ? req.requiredPermissions.map(p => `<span class="ir-badge ir-badge-neutral">${escapeHtml(p)}</span>`).join(' ')
        : '<span style="color:var(--ir-text-muted); font-size:0.85rem;">Standard account permissions</span>';

    const scopesHtml = (req.oauthScopes && req.oauthScopes.length > 0)
        ? req.oauthScopes.map(s => `<code style="padding:2px 6px; background:var(--ir-bg-muted); border-radius:4px; font-size:0.75rem;">${escapeHtml(s)}</code>`).join(' ')
        : '<span style="color:var(--ir-text-muted); font-size:0.85rem;">None</span>';

    const adapterNotice = req.adapterImplemented
        ? `<div style="padding:10px 14px; background:var(--ir-success-light); border-left:4px solid var(--ir-success); font-size:0.85rem; color:var(--ir-text-primary); margin-bottom:14px; border-radius:var(--ir-radius-sm);">
             <strong>Adapter Ready:</strong> This integration connector has a genuine production adapter and can execute live health validation.
           </div>`
        : `<div style="padding:10px 14px; background:var(--ir-warning-light); border-left:4px solid var(--ir-warning); font-size:0.85rem; color:var(--ir-text-primary); margin-bottom:14px; border-radius:var(--ir-radius-sm);">
             <strong>Adapter Pending (Module 08):</strong> The provider definition is active in the catalog, but the live execution adapter is slated for Module 08. Connection will be tested and reported transparently.
           </div>`;

    wizRequirementsContent.innerHTML = `
        ${adapterNotice}
        <div style="background:var(--ir-bg-card); border:1px solid var(--ir-border); border-radius:var(--ir-radius-md); padding:16px; margin-bottom:14px;">
            <h4 style="font-size:0.95rem; font-weight:700; margin-bottom:8px; color:var(--ir-text-primary);">Setup Requirements &amp; Instructions</h4>
            <p style="font-size:0.85rem; color:var(--ir-text-secondary); line-height:1.5; margin-bottom:12px;">
                ${escapeHtml(req.instructions || 'Review the requirements below before continuing.')}
            </p>
            <div style="display:grid; grid-template-columns:1fr 1fr; gap:12px; margin-bottom:12px;">
                <div>
                    <div style="font-size:0.75rem; text-transform:uppercase; color:var(--ir-text-muted); font-weight:600; margin-bottom:4px;">Authentication Mechanism</div>
                    <div style="font-weight:600; font-size:0.9rem;">${escapeHtml(req.authType || 'None')}</div>
                </div>
                <div>
                    <div style="font-size:0.75rem; text-transform:uppercase; color:var(--ir-text-muted); font-weight:600; margin-bottom:4px;">External Console Setup</div>
                    <div style="font-size:0.85rem;">${req.externalConsoleSetupUrl ? `<a href="${escapeHtml(req.externalConsoleSetupUrl)}" target="_blank" rel="noopener noreferrer" style="color:var(--ir-primary); text-decoration:underline;">Open Provider Portal &nearr;</a>` : 'Not required'}</div>
                </div>
            </div>
            <div style="margin-bottom:12px;">
                <div style="font-size:0.75rem; text-transform:uppercase; color:var(--ir-text-muted); font-weight:600; margin-bottom:4px;">Required Scopes / Permissions</div>
                <div style="display:flex; flex-wrap:wrap; gap:6px;">${scopesHtml}</div>
            </div>
            <div>
                <div style="font-size:0.75rem; text-transform:uppercase; color:var(--ir-text-muted); font-weight:600; margin-bottom:4px;">OAuth Redirect / Callback URL</div>
                <div style="background:var(--ir-bg-muted); padding:8px 12px; border-radius:4px; font-family:var(--ir-font-mono); font-size:0.8rem; word-break:break-all;">
                    ${escapeHtml(req.callbackUrl || window.location.origin + '/api/v1/integrations/oauth/callback')}
                </div>
            </div>
        </div>
    `;
}

// -------------------------------------------------------------
// STAGE 4: DYNAMIC CONFIGURATION FORM
// -------------------------------------------------------------
function renderWizardStage4() {
    if (!wizDynamicFieldsContainer || !currentWizardRequirements) return;
    const fields = currentWizardRequirements.configFields || [];

    let fieldsHtml = `
        <div class="ir-form-group" style="margin-bottom:14px;">
            <label class="ir-form-label" for="wizInstanceNameInput">Instance Connection Name *</label>
            <input type="text" id="wizInstanceNameInput" class="ir-form-input"
                   placeholder="e.g. Production ${escapeHtml(currentWizardProvider ? currentWizardProvider.name : 'Integration')}"
                   value="${escapeHtml(currentWizardInstanceName || '')}" required maxlength="120">
            <div class="ir-form-hint">A human-readable label to distinguish this integration connection in your workspace.</div>
        </div>
    `;

    if (fields.length === 0) {
        fieldsHtml += `
            <div style="padding:12px 16px; background:var(--ir-bg-muted); border-radius:var(--ir-radius-sm); font-size:0.85rem; color:var(--ir-text-secondary);">
                This connector does not require any additional non-secret configuration parameters. Click continue to proceed to authorization.
            </div>
        `;
    } else {
        fieldsHtml += fields.map(f => {
            const reqStar = f.required ? ' *' : '';
            const helpText = f.helpText ? `<div class="ir-form-hint">${escapeHtml(f.helpText)}</div>` : '';
            const fieldId = `wiz_field_${f.key}`;

            if (f.type === 'SELECT') {
                const optionsHtml = (f.options || []).map(opt => `<option value="${escapeHtml(opt)}">${escapeHtml(opt)}</option>`).join('');
                return `
                    <div class="ir-form-group" style="margin-bottom:14px;">
                        <label class="ir-form-label" for="${fieldId}">${escapeHtml(f.label)}${reqStar}</label>
                        <select id="${fieldId}" name="${escapeHtml(f.key)}" class="ir-select" style="width:100%;" ${f.required ? 'required' : ''}>
                            ${optionsHtml}
                        </select>
                        ${helpText}
                    </div>
                `;
            } else if (f.type === 'BOOLEAN') {
                return `
                    <div class="ir-form-group" style="margin-bottom:14px;">
                        <label style="display:flex; align-items:center; gap:8px; cursor:pointer;">
                            <input type="checkbox" id="${fieldId}" name="${escapeHtml(f.key)}">
                            <span style="font-weight:600; font-size:0.85rem;">${escapeHtml(f.label)}</span>
                        </label>
                        ${helpText}
                    </div>
                `;
            } else if (f.type === 'SECRET') {
                return `
                    <div class="ir-form-group" style="margin-bottom:14px;">
                        <label class="ir-form-label" for="${fieldId}">${escapeHtml(f.label)}${reqStar}</label>
                        <input type="password" id="${fieldId}" name="${escapeHtml(f.key)}" class="ir-form-input"
                               placeholder="${escapeHtml(f.placeholder || 'Enter secure value...')}" ${f.required ? 'required' : ''} autocomplete="new-password">
                        ${helpText}
                    </div>
                `;
            } else if (f.type === 'INTEGER') {
                return `
                    <div class="ir-form-group" style="margin-bottom:14px;">
                        <label class="ir-form-label" for="${fieldId}">${escapeHtml(f.label)}${reqStar}</label>
                        <input type="number" id="${fieldId}" name="${escapeHtml(f.key)}" class="ir-form-input"
                               placeholder="${escapeHtml(f.placeholder || '')}" ${f.required ? 'required' : ''}>
                        ${helpText}
                    </div>
                `;
            } else if (f.type === 'URL') {
                return `
                    <div class="ir-form-group" style="margin-bottom:14px;">
                        <label class="ir-form-label" for="${fieldId}">${escapeHtml(f.label)}${reqStar}</label>
                        <input type="url" id="${fieldId}" name="${escapeHtml(f.key)}" class="ir-form-input"
                               placeholder="${escapeHtml(f.placeholder || 'https://...')}" ${f.required ? 'required' : ''}>
                        ${helpText}
                    </div>
                `;
            } else { // TEXT
                return `
                    <div class="ir-form-group" style="margin-bottom:14px;">
                        <label class="ir-form-label" for="${fieldId}">${escapeHtml(f.label)}${reqStar}</label>
                        <input type="text" id="${fieldId}" name="${escapeHtml(f.key)}" class="ir-form-input"
                               placeholder="${escapeHtml(f.placeholder || '')}" ${f.required ? 'required' : ''}>
                        ${helpText}
                    </div>
                `;
            }
        }).join('');
    }

    wizDynamicFieldsContainer.innerHTML = fieldsHtml;
}

function collectWizardConfig() {
    const config = {};
    if (!currentWizardRequirements) return config;

    const fields = currentWizardRequirements.configFields || [];
    for (const f of fields) {
        const el = document.getElementById(`wiz_field_${f.key}`);
        if (!el) continue;

        if (f.type === 'BOOLEAN') {
            config[f.key] = el.checked;
        } else if (f.type === 'INTEGER') {
            const val = el.value.trim();
            if (val) config[f.key] = parseInt(val, 10);
        } else {
            const val = el.value.trim();
            if (val) config[f.key] = val;
        }
    }
    return config;
}

// -------------------------------------------------------------
// STAGE 5: AUTHORIZATION DISPATCH
// -------------------------------------------------------------
function renderWizardStage5() {
    if (!wizAuthContainer || !currentWizardSession) return;
    const sess = currentWizardSession;
    const authType = sess.authType || 'API_KEY';
    const authStatus = sess.authorizationStatus || 'PENDING';

    let content = `
        <div style="background:var(--ir-bg-card); border:1px solid var(--ir-border); border-radius:var(--ir-radius-md); padding:20px; text-align:center;">
            <div style="font-size:2.5rem; margin-bottom:12px;">\uD83D\uDD10</div>
            <h4 style="font-size:1.1rem; font-weight:700; color:var(--ir-text-primary); margin-bottom:8px;">
                ${authType === 'OAUTH2' ? 'OAuth 2.0 Authorization' : 'Credentials & API Key Authorization'}
            </h4>
            <p style="font-size:0.85rem; color:var(--ir-text-secondary); max-width:480px; margin:0 auto 16px;">
                ${authType === 'OAUTH2'
                    ? 'Authenticate HirrApp with the provider. You will be prompted to grant the necessary scopes in a secure flow.'
                    : 'Provide the required API key or credentials to authenticate this integration.'}
            </p>
    `;

    if (authStatus === 'AUTHORIZED') {
        content += `
            <div style="display:inline-flex; align-items:center; gap:8px; padding:8px 16px; background:var(--ir-success-light); border:1px solid var(--ir-success); color:var(--ir-success); border-radius:var(--ir-radius-pill); font-weight:700; font-size:0.85rem;">
                \u2713 Provider Successfully Authorized
            </div>
        `;
    } else if (authStatus === 'UNSUPPORTED') {
        content += `
            <div style="padding:12px 16px; background:var(--ir-warning-light); border:1px solid var(--ir-warning-border); border-radius:var(--ir-radius-sm); font-size:0.85rem; color:var(--ir-text-primary); text-align:left;">
                <strong>Honest Capability Notice:</strong> Live authentication for ${escapeHtml(sess.providerName)} is scheduled for Module 08/10. HirrApp does not generate fake tokens. You may proceed to review configuration.
            </div>
        `;
    } else {
        if (authType === 'OAUTH2') {
            content += `
                <div style="margin-top:12px;">
                    <button type="button" class="ir-btn ir-btn-primary" id="btnWizTriggerOAuth">
                        Launch OAuth Authorization Flow
                    </button>
                </div>
            `;
        } else {
            content += `
                <div style="max-width:400px; margin:0 auto; text-align:left; margin-top:16px;">
                    <div class="ir-form-group">
                        <label class="ir-form-label" for="wizApiKeyInput">Secret API Key / Token *</label>
                        <input type="password" id="wizApiKeyInput" class="ir-form-input" placeholder="e.g. sk_live_..." required autocomplete="off">
                        <div class="ir-form-hint">Protected via secure credential vault. Plaintext is never saved to draft sessions.</div>
                    </div>
                    <button type="button" class="ir-btn ir-btn-primary" id="btnWizSubmitApiKey" style="width:100%; margin-top:10px;">
                        Save &amp; Authorize Credentials
                    </button>
                </div>
            `;
        }
    }

    content += `</div>`;
    wizAuthContainer.innerHTML = content;

    const btnOAuth = document.getElementById('btnWizTriggerOAuth');
    if (btnOAuth) {
        btnOAuth.addEventListener('click', async () => {
            btnOAuth.disabled = true;
            btnOAuth.textContent = 'Contacting Provider...';
            try {
                const res = await IntegrationCoreApi.authorizeWizardProvider(currentWizardSession.sessionId, null, window.location.origin + '/api/v1/integrations/oauth/callback');
                currentWizardSession = res;
                renderWizardStage5();
            } catch (err) {
                showWizardError(err.message || 'Authorization failed');
                btnOAuth.disabled = false;
                btnOAuth.textContent = 'Retry Authorization';
            }
        });
    }

    const btnApiKey = document.getElementById('btnWizSubmitApiKey');
    if (btnApiKey) {
        btnApiKey.addEventListener('click', async () => {
            const keyInput = document.getElementById('wizApiKeyInput');
            const keyVal = keyInput ? keyInput.value.trim() : '';
            if (!keyVal) {
                showWizardError('Please enter a valid API Key / Token');
                return;
            }
            btnApiKey.disabled = true;
            btnApiKey.textContent = 'Securing Credentials...';
            try {
                const res = await IntegrationCoreApi.authorizeWizardProvider(currentWizardSession.sessionId, { apiKey: keyVal });
                currentWizardSession = res;
                renderWizardStage5();
            } catch (err) {
                showWizardError(err.message || 'Credential validation failed');
                btnApiKey.disabled = false;
                btnApiKey.textContent = 'Save & Authorize Credentials';
            }
        });
    }
}

// -------------------------------------------------------------
// STAGE 6: CONNECTION VALIDATION
// -------------------------------------------------------------
function renderWizardStage6() {
    if (!wizValidateContainer || !currentWizardSession) return;
    const sess = currentWizardSession;
    const valStatus = sess.validationStatus || 'NOT_VALIDATED';

    let statusBox = '';
    if (valStatus === 'PASSED') {
        statusBox = `
            <div style="padding:16px; background:var(--ir-success-light); border:1px solid var(--ir-success); border-radius:var(--ir-radius-md); margin-bottom:16px;">
                <div style="font-weight:700; color:var(--ir-success); font-size:1rem; margin-bottom:4px;">\u2713 Connection Verified Successfully</div>
                <div style="font-size:0.85rem; color:var(--ir-text-primary);">${escapeHtml(sess.validationMessage || 'All operational endpoints responded normally.')}</div>
            </div>
        `;
    } else if (valStatus === 'FAILED') {
        statusBox = `
            <div style="padding:16px; background:var(--ir-danger-light); border:1px solid var(--ir-danger-border); border-radius:var(--ir-radius-md); margin-bottom:16px;">
                <div style="font-weight:700; color:var(--ir-danger); font-size:1rem; margin-bottom:4px;">\u26A0 Connection Verification Failed</div>
                <div style="font-size:0.85rem; color:var(--ir-danger);">${escapeHtml(sess.validationMessage || 'Provider rejected credentials or timed out.')}</div>
            </div>
        `;
    } else if (valStatus === 'UNSUPPORTED') {
        statusBox = `
            <div style="padding:16px; background:var(--ir-warning-light); border:1px solid var(--ir-warning-border); border-radius:var(--ir-radius-md); margin-bottom:16px;">
                <div style="font-weight:700; color:var(--ir-text-primary); font-size:1rem; margin-bottom:4px;">\u2139 Provider Validation Notice</div>
                <div style="font-size:0.85rem; color:var(--ir-text-secondary);">${escapeHtml(sess.validationMessage || 'Live validation adapter not yet implemented (slated for Module 08).')}</div>
            </div>
        `;
    }

    wizValidateContainer.innerHTML = `
        <div style="text-align:center; padding:12px;">
            <h4 style="font-size:1.05rem; font-weight:700; margin-bottom:8px; color:var(--ir-text-primary);">Test &amp; Validate Connection</h4>
            <p style="font-size:0.85rem; color:var(--ir-text-secondary); max-width:480px; margin:0 auto 16px;">
                Verifying the connection ensures that the API endpoint is reachable, credentials are non-expired, and tenant isolation is maintained.
            </p>
            ${statusBox}
            <button type="button" class="ir-btn ir-btn-primary" id="btnWizRunValidation">
                ${valStatus === 'NOT_VALIDATED' ? 'Run Connection Health Check' : 'Re-test Connection'}
            </button>
        </div>
    `;

    const btnVal = document.getElementById('btnWizRunValidation');
    if (btnVal) {
        btnVal.addEventListener('click', async () => {
            btnVal.disabled = true;
            btnVal.textContent = 'Pinging Provider API...';
            try {
                const res = await IntegrationCoreApi.validateWizardConnection(currentWizardSession.sessionId);
                currentWizardSession = res;
                renderWizardStage6();
            } catch (err) {
                showWizardError(err.message || 'Validation request failed');
                btnVal.disabled = false;
                btnVal.textContent = 'Retry Validation';
            }
        });
    }
}

// -------------------------------------------------------------
// STAGE 7: REVIEW AND CONFIRM
// -------------------------------------------------------------
function renderWizardStage7() {
    if (!wizReviewContainer || !currentWizardSession) return;
    const sess = currentWizardSession;

    const configEntries = Object.entries(sess.configurationSummary || {});
    const configList = configEntries.length > 0
        ? configEntries.map(([k, v]) => `<div><strong>${escapeHtml(k)}:</strong> <code>${escapeHtml(String(v))}</code></div>`).join('')
        : '<div style="color:var(--ir-text-muted);">No custom properties configured</div>';

    wizReviewContainer.innerHTML = `
        <div style="margin-bottom:16px;">
            <h4 style="font-size:1rem; font-weight:700; color:var(--ir-text-primary);">Review &amp; Confirm Integration</h4>
            <p style="font-size:0.85rem; color:var(--ir-text-muted);">Confirm the final settings below before creating the live integration instance.</p>
        </div>
        <div style="background:var(--ir-bg-card); border:1px solid var(--ir-border); border-radius:var(--ir-radius-md); padding:16px; margin-bottom:14px;">
            <div style="display:grid; grid-template-columns:1fr 1fr; gap:14px; margin-bottom:14px;">
                <div>
                    <div style="font-size:0.75rem; text-transform:uppercase; color:var(--ir-text-muted); font-weight:600; margin-bottom:2px;">Connector Name</div>
                    <div style="font-weight:700; font-size:0.95rem; color:var(--ir-text-primary);">${escapeHtml(currentWizardInstanceName || sess.providerName)}</div>
                </div>
                <div>
                    <div style="font-size:0.75rem; text-transform:uppercase; color:var(--ir-text-muted); font-weight:600; margin-bottom:2px;">Catalog Provider</div>
                    <div style="font-weight:600; font-size:0.9rem;">${escapeHtml(sess.providerName)}</div>
                </div>
                <div>
                    <div style="font-size:0.75rem; text-transform:uppercase; color:var(--ir-text-muted); font-weight:600; margin-bottom:2px;">Ownership Scope</div>
                    <div>${renderOwnershipBadge(sess.scope, sess.scope === 'COMPANY' ? userContext.companyName : '')}</div>
                </div>
                <div>
                    <div style="font-size:0.75rem; text-transform:uppercase; color:var(--ir-text-muted); font-weight:600; margin-bottom:2px;">Authorization State</div>
                    <div style="font-weight:600; font-size:0.85rem;">${escapeHtml(sess.authorizationStatus || 'PENDING')}</div>
                </div>
            </div>
            <div style="border-top:1px solid var(--ir-border); padding-top:12px; margin-bottom:12px;">
                <div style="font-size:0.75rem; text-transform:uppercase; color:var(--ir-text-muted); font-weight:600; margin-bottom:6px;">Configuration Parameters (Secrets Redacted)</div>
                <div style="font-size:0.85rem; line-height:1.6;">${configList}</div>
            </div>
            <div style="border-top:1px solid var(--ir-border); padding-top:12px;">
                <div style="font-size:0.75rem; text-transform:uppercase; color:var(--ir-text-muted); font-weight:600; margin-bottom:4px;">Validation Outcome</div>
                <div style="font-size:0.85rem; font-weight:600;">${escapeHtml(sess.validationStatus || 'NOT_VALIDATED')} - ${escapeHtml(sess.validationMessage || 'Ready')}</div>
            </div>
        </div>
    `;
}

// -------------------------------------------------------------
// STAGE 8: COMPLETION SCREEN
// -------------------------------------------------------------
function renderWizardStage8(completedSession) {
    if (!wizCompleteContainer) return;
    const sess = completedSession || currentWizardSession;

    wizCompleteContainer.innerHTML = `
        <div style="font-size:3.5rem; margin-bottom:12px;">\uD83C\uDF89</div>
        <h3 style="font-size:1.35rem; font-weight:800; color:var(--ir-text-primary); margin-bottom:8px;">Integration Connected Successfully!</h3>
        <p style="font-size:0.9rem; color:var(--ir-text-secondary); max-width:480px; margin:0 auto 20px;">
            The connection for <strong>${escapeHtml(sess ? (sess.providerName || 'Provider') : '')}</strong> has been registered and initialized in your workspace.
        </p>
        <div style="display:inline-flex; gap:12px; justify-content:center;">
            <button type="button" class="ir-btn ir-btn-primary" id="btnWizFinishClose">
                View in Integrations Workspace &rarr;
            </button>
        </div>
    `;

    const btnFinish = document.getElementById('btnWizFinishClose');
    if (btnFinish) {
        btnFinish.addEventListener('click', () => {
            closeModal(modalWizard);
            loadData();
        });
    }
}

// -------------------------------------------------------------
// WIZARD STAGE TRANSITION CONTROLLER (NEXT / BACK / CANCEL)
// -------------------------------------------------------------
async function handleWizardNext() {
    if (!currentWizardSession) return;
    clearWizardError();

    try {
        if (currentWizardStage === 1) {
            // Validate Provider selected
            if (!currentWizardProvider) {
                showWizardError('Please select a provider from the catalog to continue.');
                return;
            }
            renderWizardStage2();
            renderWizardProgress(2);

        } else if (currentWizardStage === 2) {
            // Validate Scope selected
            if (!currentWizardScope) {
                showWizardError('Please select an ownership scope to continue.');
                return;
            }

            let cId = null;
            if (currentWizardScope === 'COMPANY') {
                if (userContext.isPlatformAdmin && wizCompanyIdInput && wizCompanyIdInput.value.trim()) {
                    cId = Number(wizCompanyIdInput.value.trim());
                } else if (userContext.companyId) {
                    cId = userContext.companyId;
                }
            }

            wizBtnNext.disabled = true;
            const updated = await IntegrationCoreApi.selectWizardScope(currentWizardSession.sessionId, currentWizardScope, cId);
            currentWizardSession = updated;

            // Load requirements for Stage 3
            const req = await IntegrationCoreApi.getWizardRequirements(currentWizardSession.sessionId);
            currentWizardRequirements = req;
            renderWizardStage3();
            renderWizardProgress(3);

        } else if (currentWizardStage === 3) {
            // Transition to Configuration Form
            renderWizardStage4();
            renderWizardProgress(4);

        } else if (currentWizardStage === 4) {
            // Validate & Submit Configuration
            const nameInput = document.getElementById('wizInstanceNameInput');
            const nameVal = nameInput ? nameInput.value.trim() : '';
            if (!nameVal) {
                showWizardError('Please enter a connection name.');
                return;
            }
            currentWizardInstanceName = nameVal;

            const config = collectWizardConfig();
            wizBtnNext.disabled = true;
            const updated = await IntegrationCoreApi.submitWizardConfiguration(currentWizardSession.sessionId, config, currentWizardInstanceName);
            currentWizardSession = updated;

            renderWizardStage5();
            renderWizardProgress(5);

        } else if (currentWizardStage === 5) {
            // Transition to Validation
            renderWizardStage6();
            renderWizardProgress(6);

        } else if (currentWizardStage === 6) {
            // Transition to Review
            renderWizardStage7();
            renderWizardProgress(7);

        } else if (currentWizardStage === 7) {
            // Complete Setup
            wizBtnNext.disabled = true;
            wizBtnNext.textContent = 'Finalizing Connection...';

            const completed = await IntegrationCoreApi.completeWizardSetup(
                currentWizardSession.sessionId,
                currentWizardInstanceName,
                true
            );
            currentWizardSession = completed;

            renderWizardStage8(completed);
            renderWizardProgress(8);
            await loadData();
        }
    } catch (err) {
        showWizardError(err.message || 'Operation failed');
    } finally {
        if (wizBtnNext) wizBtnNext.disabled = false;
    }
}

function handleWizardBack() {
    if (currentWizardStage > 1 && currentWizardStage < 8) {
        const prev = currentWizardStage - 1;
        if (prev === 1) renderWizardProgress(1);
        else if (prev === 2) { renderWizardStage2(); renderWizardProgress(2); }
        else if (prev === 3) { renderWizardStage3(); renderWizardProgress(3); }
        else if (prev === 4) { renderWizardStage4(); renderWizardProgress(4); }
        else if (prev === 5) { renderWizardStage5(); renderWizardProgress(5); }
        else if (prev === 6) { renderWizardStage6(); renderWizardProgress(6); }
    }
}

async function handleWizardCancel() {
    if (currentWizardSession && currentWizardStage < 8) {
        const confirmed = await ConfirmationDialog.confirm({
            title: 'Cancel Integration Setup?',
            message: 'Are you sure you want to exit the wizard? Any unsaved configuration will be safely discarded.',
            confirmText: 'Discard & Exit',
            cancelText: 'Stay in Wizard',
            isDangerous: true
        });

        if (!confirmed) return;

        try {
            await IntegrationCoreApi.cancelWizardSession(currentWizardSession.sessionId);
        } catch (e) {
            // Ignore cancel error on teardown
        }
    }
    closeModal(modalWizard);
    currentWizardSession = null;
}

// ============================================================================
// MODULE 07 — INTEGRATION INSTANCE DETAILS & LIFECYCLE MANAGEMENT ENGINE
// ============================================================================

/**
 * Open the Integration Details drawer for a specific instance.
 */
async function openInstanceDrawer(instanceId) {
    try {
        const inst = await IntegrationCoreApi.getInstance(instanceId);
        currentActiveDrawerInstance = inst;
        renderInstanceDrawerContent(inst);
        openDrawer(drawerInstanceBackdrop);
    } catch (err) {
        showToast(err.message || 'Failed to load integration instance details', 'danger');
    }
}

function closeInstanceDrawer() {
    closeDrawer(drawerInstanceBackdrop);
    currentActiveDrawerInstance = null;
}

async function renderInstanceDrawerContent(inst) {
    if (!inst) return;

    // Header & Keys
    drawerInstanceTitle.textContent = inst.name;
    drawerInstanceKey.textContent = `${inst.instanceKey} • Provider: ${inst.providerId}`;

    // Badges
    drawerInstStatusBadge.innerHTML = renderStatusBadge(inst.status, inst.statusMessage);

    const health = inst.healthStatus || 'UNKNOWN';
    drawerInstHealthBadge.className = `ir-badge ir-badge-health-${health}`;
    drawerInstHealthBadge.textContent = `Health: ${health}`;

    drawerInstScopeBadge.innerHTML = renderOwnershipBadge(inst.scope, inst.companyName || inst.userName);

    // Provider Specs
    drawerInstProviderName.textContent = inst.providerName || inst.providerId;
    drawerInstCategory.textContent = inst.providerCategory || 'General';

    if (inst.adapterImplemented) {
        drawerInstAdapterReadiness.innerHTML = '<span style="color:var(--ir-success); font-weight:700;">● Executable Adapter Active (Module 08)</span>';
    } else {
        drawerInstAdapterReadiness.innerHTML = '<span style="color:var(--ir-text-muted); font-weight:600;">● Catalog Reference Only &bull; Adapter Planned</span>';
    }

    drawerInstTenantContext.textContent = inst.companyName || inst.userName || 'Platform-Wide';

    // Editable form
    drawerInstNameInput.value = inst.name || '';
    drawerInstConfigMetadata.value = inst.configMetadata || '';
    drawerInstSaveStatus.textContent = '';

    // Validation / Health section
    const lastValDate = inst.lastValidatedAt
        ? new Date(inst.lastValidatedAt).toLocaleString()
        : (inst.lastHealthCheckedAt ? new Date(inst.lastHealthCheckedAt).toLocaleString() : 'Not yet verified');
    drawerInstLastValidated.textContent = lastValDate;

    drawerInstValidationStatus.textContent = inst.lastValidationStatus || 'PENDING';

    if (inst.lastErrorSummary) {
        drawerInstErrorRow.style.display = 'block';
        drawerInstErrorSummary.textContent = inst.lastErrorSummary;
    } else {
        drawerInstErrorRow.style.display = 'none';
        drawerInstErrorSummary.textContent = '-';
    }

    // Timestamps
    drawerInstCreatedBy.textContent = inst.createdBy || 'System';
    drawerInstCreatedAt.textContent = inst.createdAt ? new Date(inst.createdAt).toLocaleString() : '-';
    drawerInstUpdatedBy.textContent = inst.updatedBy || 'System';
    drawerInstUpdatedAt.textContent = inst.updatedAt ? new Date(inst.updatedAt).toLocaleString() : '-';

    if (inst.decommissionedAt) {
        drawerInstDecommissionRow.style.display = 'block';
        drawerInstDecommissionedAt.textContent = new Date(inst.decommissionedAt).toLocaleString();
        drawerInstDecommissionReason.textContent = inst.decommissionReason || 'No reason provided';
    } else {
        drawerInstDecommissionRow.style.display = 'none';
    }

    // Dynamic Action Button labels
    if (inst.status === 'DISABLED') {
        btnDrawerToggleEnable.textContent = 'Enable Instance';
        btnDrawerToggleEnable.style.display = 'inline-flex';
    } else if (inst.status === 'DECOMMISSIONED') {
        btnDrawerToggleEnable.style.display = 'none';
        btnDrawerDisconnect.style.display = 'none';
        btnDrawerDecommission.style.display = 'none';
    } else {
        btnDrawerToggleEnable.textContent = 'Disable Instance';
        btnDrawerToggleEnable.style.display = 'inline-flex';
        btnDrawerDisconnect.style.display = 'inline-flex';
        btnDrawerDecommission.style.display = 'inline-flex';
    }

    // Module 15 delivery UI is intentionally limited to providers with executable delivery adapters.
    configureDrawerDeliveryPanel(inst);
    configureDrawerSyncPanel(inst);
    configureDrawerSlackPanel(inst);
    configureDrawerAiPanel(inst);

    // Module 09: Populate Credential Vault Status
    const vaultContainer = document.getElementById('drawerInstCredentialVaultContainer');
    if (vaultContainer) {
        vaultContainer.innerHTML = '<div style="font-size:0.8rem; color:var(--ir-text-muted);">Loading vault status...</div>';
        try {
            const vaultRes = await IntegrationCoreApi.getCredentialMetadata(inst.id);
            if (vaultRes && vaultRes.success && vaultRes.data) {
                vaultContainer.innerHTML = renderCredentialVaultCard(vaultRes.data);
            } else {
                vaultContainer.innerHTML = renderCredentialVaultCard({ present: false });
            }
        } catch (err) {
            vaultContainer.innerHTML = renderCredentialVaultCard({ present: false });
        }
    }

    // Module 10: Populate External OAuth Account Card
    const oauthContainer = document.getElementById('drawerInstOAuthAccountContainer');
    if (oauthContainer) {
        oauthContainer.innerHTML = '<div style="font-size:0.8rem; color:var(--ir-text-muted);">Loading external account...</div>';
        try {
            const accRes = await IntegrationCoreApi.getOAuthAccount(inst.id);
            if (accRes && accRes.success && accRes.data) {
                oauthContainer.innerHTML = renderExternalAccountCard(accRes.data);
            } else {
                oauthContainer.innerHTML = renderExternalAccountCard(null);
            }
        } catch (err) {
            oauthContainer.innerHTML = renderExternalAccountCard(null);
        }
    }
}

function configureDrawerAiPanel(inst) {
    if (!drawerInstAiContainer) return;
    const supported = inst.providerId === 'openai-screening' && inst.enabled && inst.status === 'CONNECTED';
    drawerInstAiContainer.style.display = inst.providerId === 'openai-screening' ? 'block' : 'none';
    if (!supported) { if (drawerAiResult) drawerAiResult.textContent = ''; return; }
    if (btnDrawerAiScreen) btnDrawerAiScreen.onclick = async () => {
        const prompt = drawerAiPrompt?.value?.trim() || '';
        if (!prompt) { drawerAiResult.textContent = 'Enter a screening prompt.'; return; }
        btnDrawerAiScreen.disabled = true; drawerAiResult.textContent = 'Running screening…';
        try {
            const response = await IntegrationCoreApi.runAiScreening(inst.id, prompt);
            const result = response?.data?.data || response?.data || {};
            drawerAiResult.textContent = result.content || 'Screening completed without text output.';
        } catch (err) { drawerAiResult.textContent = err.message || 'AI screening failed.'; }
        finally { btnDrawerAiScreen.disabled = false; }
    };
}

function configureDrawerSlackPanel(inst) {
    if (!drawerInstSlackContainer) return;
    const supported = inst.providerId === 'slack' && inst.enabled && inst.status === 'CONNECTED';
    drawerInstSlackContainer.style.display = inst.providerId === 'slack' ? 'block' : 'none';
    if (!supported) {
        drawerSlackActions.innerHTML = '<span style="font-size:0.78rem;color:var(--ir-text-muted);">Available after the Slack connection is operational.</span>';
        drawerSlackResult.textContent = '';
        return;
    }
    drawerSlackActions.innerHTML = '<button type="button" class="ir-btn ir-btn-secondary ir-btn-sm" data-slack-read="workspace">Load workspace</button><button type="button" class="ir-btn ir-btn-secondary ir-btn-sm" data-slack-read="channels">Load channels</button>';
    drawerSlackActions.querySelectorAll('[data-slack-read]').forEach(btn => btn.addEventListener('click', async () => {
        btn.disabled = true; drawerSlackResult.textContent = 'Loading…';
        try {
            const result = btn.dataset.slackRead === 'workspace' ? await IntegrationCoreApi.getSlackWorkspace(inst.id) : await IntegrationCoreApi.listSlackChannels(inst.id);
            const data = result?.data || result;
            const count = data?.data?.recordCount ?? data?.recordCount;
            drawerSlackResult.textContent = count === undefined ? 'Slack data retrieved.' : `${count} Slack record(s) retrieved.`;
        } catch (err) { drawerSlackResult.textContent = err.message || 'Slack request failed.'; }
        finally { btn.disabled = false; }
    }));
}

function configureDrawerSyncPanel(inst) {
    if (!drawerInstSyncContainer) return;
    const supported = inst.providerId === 'greenhouse-ats' && inst.enabled && inst.status === 'CONNECTED';
    drawerInstSyncContainer.style.display = inst.providerId === 'greenhouse-ats' ? 'block' : 'none';
    if (!supported) {
        drawerSyncActions.innerHTML = '<span style="font-size:0.78rem;color:var(--ir-text-muted);">Available after the Greenhouse connection is operational.</span>';
        drawerSyncHistory.innerHTML = '';
        return;
    }
    drawerSyncActions.innerHTML = ['READ_JOBS', 'READ_CANDIDATES', 'READ_APPLICATIONS'].map(op => `<button type="button" class="ir-btn ir-btn-primary ir-btn-sm" data-sync-operation="${op}">${op === 'READ_JOBS' ? 'IMPORT JOBS AS DRAFTS' : `INSPECT ${op.replace('READ_', '')}`}</button>`).join('');
    drawerSyncActions.querySelectorAll('[data-sync-operation]').forEach(btn => btn.addEventListener('click', () => startDrawerSync(inst.id, btn.dataset.syncOperation, btn)));
    loadDrawerSyncRuns(inst.id);
}

async function startDrawerSync(instanceId, operation, button) {
    if (!button || button.disabled) return;
    button.disabled = true;
    try { await IntegrationCoreApi.createSyncRun(instanceId, operation); await loadDrawerSyncRuns(instanceId); showToast('Synchronization run queued', 'success'); }
    catch (err) { showToast(err.message || 'Unable to queue synchronization', 'danger'); }
    finally { button.disabled = false; }
}

async function loadDrawerSyncRuns(instanceId) {
    if (!drawerSyncHistory) return;
    drawerSyncHistory.innerHTML = '<span style="font-size:0.78rem;color:var(--ir-text-muted);">Loading synchronization history…</span>';
    try {
        const page = await IntegrationCoreApi.listSyncRuns(instanceId, 0, 10);
        const runs = page?.content || [];
        drawerSyncHistory.innerHTML = runs.length ? `<table class="ir-table" style="width:100%;font-size:0.78rem;"><thead><tr><th>Operation</th><th>Status</th><th>Processed</th><th>Imported</th><th>Skipped</th><th>Failed</th><th></th></tr></thead><tbody>${runs.map(r => `<tr><td>${escapeHtml(r.operation)}</td><td>${escapeHtml(r.status)}</td><td>${Number(r.recordsProcessed || 0)}</td><td>${Number(r.recordsImported || 0)}</td><td>${Number(r.recordsSkipped || 0)}</td><td>${Number(r.recordsFailed || 0)}</td><td>${['FAILED','PARTIALLY_SUCCEEDED','RECOVERABLE'].includes(r.status) ? `<button type="button" class="ir-btn ir-btn-secondary ir-btn-sm" data-sync-retry="${r.id}">Retry</button>` : ''}</td></tr>${r.errorSummary ? `<tr><td colspan="7" style="color:var(--ir-danger);">${escapeHtml(r.errorSummary)}</td></tr>` : ''}`).join('')}</tbody></table>` : '<span style="font-size:0.78rem;color:var(--ir-text-muted);">No synchronization runs recorded.</span>';
        drawerSyncHistory.querySelectorAll('[data-sync-retry]').forEach(btn => btn.addEventListener('click', async () => { btn.disabled = true; try { await IntegrationCoreApi.retrySyncRun(instanceId, btn.dataset.syncRetry); await loadDrawerSyncRuns(instanceId); } catch (err) { showToast(err.message || 'Retry failed', 'danger'); } }));
    } catch (err) { drawerSyncHistory.innerHTML = `<span style="font-size:0.78rem;color:var(--ir-danger);">${escapeHtml(err.message || 'Synchronization history unavailable.')}</span>`; }
}

function configureDrawerDeliveryPanel(inst) {
    if (!drawerInstDeliveryContainer) return;
    const isSmtp = inst.providerId === 'smtp-relay';
    const isSlack = inst.providerId === 'slack';
    if (!isSmtp && !isSlack) {
        drawerInstDeliveryContainer.style.display = 'none';
        return;
    }

    drawerInstDeliveryContainer.style.display = 'block';
    const connected = inst.enabled && inst.status === 'CONNECTED';
    drawerDeliveryDestination.value = '';
    drawerDeliveryValidation.style.display = 'none';
    drawerDeliveryResult.style.display = 'none';
    drawerDeliveryDestinationLabel.textContent = isSmtp ? 'Recipient email' : 'Slack channel';
    drawerDeliveryDestination.placeholder = isSmtp ? 'name@example.com' : '#recruiting-alerts';
    drawerDeliveryDestination.setAttribute('inputmode', isSmtp ? 'email' : 'text');
    drawerDeliveryHint.textContent = connected
        ? (isSmtp ? 'Queues a fixed, safe SMTP test email.' : 'Queues a fixed, safe Slack test message.')
        : 'Testing becomes available after this integration is enabled and connected.';
    btnDrawerSendTestDelivery.textContent = isSmtp ? 'Queue Test Email' : 'Queue Test Message';
    btnDrawerSendTestDelivery.disabled = !connected;
    drawerDeliveryDestination.disabled = !connected;
    loadDrawerDeliveries();
}

function deliveryStatusText(status) {
    const labels = {
        QUEUED: 'Queued', PROCESSING: 'Processing', ACCEPTED: 'Provider accepted',
        RETRY_SCHEDULED: 'Retry scheduled', FAILED: 'Failed'
    };
    return labels[status] || status || 'Unknown';
}

function renderDrawerDeliveries(page) {
    const deliveries = page?.content || [];
    if (!deliveries.length) {
        drawerDeliveryHistory.innerHTML = '<p style="margin:0; font-size:0.8rem; color:var(--ir-text-muted);">No test deliveries have been recorded for this integration.</p>';
        return;
    }
    drawerDeliveryHistory.innerHTML = `<table class="ir-table" style="width:100%; font-size:0.78rem;"><thead><tr><th>Type</th><th>Status</th><th>Destination</th><th>Attempts</th><th>Created</th></tr></thead><tbody>${deliveries.map(d => `<tr title="${escapeHtml(d.failureSummary || '')}"><td>${escapeHtml(d.channel || '-')}</td><td>${escapeHtml(deliveryStatusText(d.status))}</td><td>${escapeHtml(d.destination || '-')}</td><td>${Number.isFinite(d.attemptCount) ? d.attemptCount : '-'}</td><td>${d.createdAt ? new Date(d.createdAt).toLocaleString() : '-'}</td></tr>${d.failureSummary ? `<tr><td colspan="5" style="color:var(--ir-danger);">${escapeHtml(d.failureSummary)}</td></tr>` : ''}`).join('')}</tbody></table>`;
}

async function loadDrawerDeliveries() {
    if (!currentActiveDrawerInstance || !drawerInstDeliveryContainer || drawerInstDeliveryContainer.style.display === 'none') return;
    drawerDeliveryHistory.innerHTML = '<p style="margin:0; font-size:0.8rem; color:var(--ir-text-muted);">Loading delivery history…</p>';
    try {
        const page = await IntegrationCoreApi.getDeliveryHistory(currentActiveDrawerInstance.id, 0, 10);
        // ApiResponse is unwrapped by IntegrationCoreApi; tolerate either form for older deployments.
        renderDrawerDeliveries(page?.data || page);
    } catch (err) {
        drawerDeliveryHistory.innerHTML = `<p style="margin:0; font-size:0.8rem; color:var(--ir-danger);">${escapeHtml(err.status === 403 ? 'You are not authorized to view delivery history.' : (err.message || 'Delivery history is unavailable.'))}</p>`;
    }
}

async function handleDrawerTestDelivery(event) {
    event.preventDefault();
    const inst = currentActiveDrawerInstance;
    if (!inst || btnDrawerSendTestDelivery.disabled) return;
    const destination = drawerDeliveryDestination.value.trim();
    const isSmtp = inst.providerId === 'smtp-relay';
    const valid = isSmtp
        ? /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(destination)
        : /^#?[A-Za-z0-9_-]{1,80}$/.test(destination);
    if (!valid) {
        drawerDeliveryValidation.textContent = isSmtp ? 'Enter a valid recipient email address.' : 'Enter a valid Slack channel.';
        drawerDeliveryValidation.style.display = 'block';
        return;
    }
    const confirmed = await ConfirmationDialog.confirm({
        title: isSmtp ? 'Queue test email?' : 'Queue test message?',
        message: isSmtp ? `A fixed test email will be submitted to ${destination}.` : `A fixed test message will be submitted to ${destination}.`,
        confirmText: 'Queue test', cancelText: 'Cancel', isDangerous: false
    });
    if (!confirmed) return;
    drawerDeliveryValidation.style.display = 'none';
    btnDrawerSendTestDelivery.disabled = true;
    const label = btnDrawerSendTestDelivery.textContent;
    btnDrawerSendTestDelivery.textContent = 'Queueing…';
    try {
        const result = isSmtp
            ? await IntegrationCoreApi.sendTestEmail(inst.id, destination)
            : await IntegrationCoreApi.sendTestMessage(inst.id, destination);
        const delivery = result?.data || result;
        drawerDeliveryResult.textContent = `Test delivery queued (status: ${deliveryStatusText(delivery.status)}). Provider acceptance is shown only after processing.`;
        drawerDeliveryResult.style.cssText = 'display:block; margin-top:10px; font-size:0.8rem; color:var(--ir-success);';
        drawerDeliveryDestination.value = '';
        await loadDrawerDeliveries();
    } catch (err) {
        drawerDeliveryResult.textContent = err.status === 403 ? 'You are not authorized to queue a test delivery.' : (err.message || 'Unable to queue the test delivery.');
        drawerDeliveryResult.style.cssText = 'display:block; margin-top:10px; font-size:0.8rem; color:var(--ir-danger);';
    } finally {
        btnDrawerSendTestDelivery.disabled = !(currentActiveDrawerInstance?.enabled && currentActiveDrawerInstance?.status === 'CONNECTED');
        btnDrawerSendTestDelivery.textContent = label;
    }
}

async function handleDrawerSaveSettings(e) {
    if (e) e.preventDefault();
    if (!currentActiveDrawerInstance) return;

    const newName = drawerInstNameInput.value.trim();
    const newConfig = drawerInstConfigMetadata.value.trim();

    if (!newName) {
        showToast('Instance display name cannot be blank', 'danger');
        return;
    }

    if (newConfig) {
        try {
            JSON.parse(newConfig);
        } catch (jsonErr) {
            showToast('Settings metadata must be valid JSON', 'danger');
            return;
        }
    }

    try {
        btnDrawerSaveSettings.disabled = true;
        drawerInstSaveStatus.textContent = 'Saving...';

        const updated = await IntegrationCoreApi.updateInstance(currentActiveDrawerInstance.id, {
            name: newName,
            configMetadata: newConfig || null
        });

        currentActiveDrawerInstance = updated;
        renderInstanceDrawerContent(updated);
        showToast('Integration configuration updated successfully', 'success');
        drawerInstSaveStatus.textContent = 'Saved ✓';
        await loadData();
    } catch (err) {
        showToast(err.message || 'Failed to update integration settings', 'danger');
        drawerInstSaveStatus.textContent = 'Save failed';
    } finally {
        btnDrawerSaveSettings.disabled = false;
    }
}

async function handleDrawerRevalidate() {
    if (!currentActiveDrawerInstance) return;

    try {
        btnDrawerRevalidate.disabled = true;
        btnDrawerRevalidate.textContent = 'Pinging Provider...';

        const result = await IntegrationCoreApi.validateInstance(currentActiveDrawerInstance.id);
        if (result.successful) {
            showToast('Connection validated successfully!', 'success');
        } else {
            showToast(`Validation report: ${result.statusMessage}`, 'warning');
        }

        // Reload instance details
        const updated = await IntegrationCoreApi.getInstance(currentActiveDrawerInstance.id);
        currentActiveDrawerInstance = updated;
        renderInstanceDrawerContent(updated);
        await loadData();
    } catch (err) {
        showToast(err.message || 'Connection validation failed', 'danger');
    } finally {
        btnDrawerRevalidate.disabled = false;
        btnDrawerRevalidate.textContent = '↻ Validate Connection';
    }
}

async function handleDrawerToggleEnable() {
    if (!currentActiveDrawerInstance) return;

    const isCurrentlyDisabled = currentActiveDrawerInstance.status === 'DISABLED';
    try {
        btnDrawerToggleEnable.disabled = true;
        if (isCurrentlyDisabled) {
            const updated = await IntegrationCoreApi.enableInstance(currentActiveDrawerInstance.id);
            currentActiveDrawerInstance = updated;
            renderInstanceDrawerContent(updated);
            showToast(`Integration '${updated.name}' resumed successfully`, 'success');
        } else {
            const updated = await IntegrationCoreApi.disableInstance(currentActiveDrawerInstance.id, 'Disabled via management drawer');
            currentActiveDrawerInstance = updated;
            renderInstanceDrawerContent(updated);
            showToast(`Integration '${updated.name}' paused / disabled`, 'warning');
        }
        await loadData();
    } catch (err) {
        showToast(err.message || 'Failed to update enable/disable state', 'danger');
    } finally {
        btnDrawerToggleEnable.disabled = false;
    }
}

async function handleDrawerReauthorize() {
    if (!currentActiveDrawerInstance) return;
    showToast(`Launching re-authorization workflow for ${currentActiveDrawerInstance.name}...`, 'info');
    closeInstanceDrawer();
    openWizard(currentActiveDrawerInstance.providerId);
}

async function handleDrawerDisconnect() {
    if (!currentActiveDrawerInstance) return;

    const confirmed = await ConfirmationDialog.confirm({
        title: 'Disconnect Integration?',
        message: `Are you sure you want to disconnect '${currentActiveDrawerInstance.name}'? This will terminate active sync operations and revoke stored authorization tokens.`,
        confirmText: 'Disconnect Now',
        cancelText: 'Keep Connected',
        isDangerous: true
    });

    if (!confirmed) return;

    try {
        btnDrawerDisconnect.disabled = true;
        const updated = await IntegrationCoreApi.disconnectInstance(currentActiveDrawerInstance.id, {
            reason: 'Manual disconnect requested via details drawer',
            revokeExternalTokens: true
        });
        currentActiveDrawerInstance = updated;
        renderInstanceDrawerContent(updated);
        showToast(`Integration '${updated.name}' has been disconnected.`, 'success');
        await loadData();
    } catch (err) {
        showToast(err.message || 'Failed to disconnect integration', 'danger');
    } finally {
        btnDrawerDisconnect.disabled = false;
    }
}

async function handleDrawerDecommission() {
    if (!currentActiveDrawerInstance) return;

    const confirmed = await ConfirmationDialog.confirm({
        title: 'Decommission Integration?',
        message: `Decommissioning will permanently retire '${currentActiveDrawerInstance.name}'. The integration will become read-only and historical audit records will be retained.`,
        confirmText: 'Decommission Integration',
        cancelText: 'Cancel',
        isDangerous: true
    });

    if (!confirmed) return;

    try {
        btnDrawerDecommission.disabled = true;
        const updated = await IntegrationCoreApi.decommissionInstance(currentActiveDrawerInstance.id, 'Decommissioned by administrator');
        currentActiveDrawerInstance = updated;
        renderInstanceDrawerContent(updated);
        showToast(`Integration '${updated.name}' decommissioned successfully.`, 'success');
        await loadData();
    } catch (err) {
        showToast(err.message || 'Failed to decommission integration', 'danger');
    } finally {
        btnDrawerDecommission.disabled = false;
    }
}

// =============================================================
// MODULE 11: PLATFORM API KEY MANAGEMENT UI CONTROLLER
// =============================================================
const apiKeysGridContainer = document.getElementById('apiKeysGridContainer');
const apiKeyCountLabel = document.getElementById('apiKeyCountLabel');
const btnOpenCreateApiKeyModal = document.getElementById('btnOpenCreateApiKeyModal');
const modalCreateApiKeyBackdrop = document.getElementById('modalCreateApiKeyBackdrop');
const btnCloseCreateApiKeyModal = document.getElementById('btnCloseCreateApiKeyModal');
const btnCancelCreateApiKey = document.getElementById('btnCancelCreateApiKey');
const formCreateApiKey = document.getElementById('formCreateApiKey');

const modalSecretRevealBackdrop = document.getElementById('modalSecretRevealBackdrop');
const revealedSecretInput = document.getElementById('revealedSecretInput');
const btnCopyRevealedSecret = document.getElementById('btnCopyRevealedSecret');
const btnCloseRevealModal = document.getElementById('btnCloseRevealModal');

async function loadApiKeys() {
    if (!apiKeysGridContainer) return;
    try {
        const resp = await IntegrationCoreApi.listApiKeys({ size: 50 });
        const keys = (resp && resp.data && resp.data.content) ? resp.data.content : [];
        if (apiKeyCountLabel) {
            apiKeyCountLabel.textContent = `Showing ${keys.length} keys`;
        }

        if (keys.length === 0) {
            apiKeysGridContainer.innerHTML = `
                <div style="grid-column:1/-1; padding:24px; text-align:center; background:var(--ir-surface); border:1px dashed var(--ir-border); border-radius:var(--ir-radius-md); color:var(--ir-text-muted);">
                    <p style="margin:0 0 8px 0; font-weight:600;">No API keys generated yet.</p>
                    <p style="margin:0; font-size:0.82rem;">Create a platform or company API key to authenticate machine-to-machine integrations.</p>
                </div>
            `;
            return;
        }

        apiKeysGridContainer.innerHTML = keys.map(k => renderApiKeyCard(k)).join('');
        bindApiKeyCardEvents();
    } catch (err) {
        console.error('Failed to load API keys:', err);
    }
}

function bindApiKeyCardEvents() {
    document.querySelectorAll('.btn-rotate-api-key').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const keyId = e.currentTarget.getAttribute('data-id');
            const keyName = e.currentTarget.getAttribute('data-name');
            const confirmed = await ConfirmationDialog.confirm({
                title: 'Rotate API Key?',
                message: `Are you sure you want to rotate '${keyName}'? The existing key will be immediately revoked and replaced with a newly generated secret.`,
                confirmText: 'Rotate Now',
                cancelText: 'Cancel',
                isDangerous: true
            });
            if (!confirmed) return;

            try {
                const resp = await IntegrationCoreApi.rotateApiKey(keyId, { reason: 'User requested rotation via console' });
                showToast(`API Key '${keyName}' rotated successfully!`, 'success');
                if (resp && resp.data && resp.data.rawApiKey) {
                    showSecretRevealModal(resp.data.rawApiKey);
                }
                await loadApiKeys();
            } catch (err) {
                showToast(err.message || 'Failed to rotate API key', 'danger');
            }
        });
    });

    document.querySelectorAll('.btn-revoke-api-key').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const keyId = e.currentTarget.getAttribute('data-id');
            const keyName = e.currentTarget.getAttribute('data-name');
            const confirmed = await ConfirmationDialog.confirm({
                title: 'Revoke API Key?',
                message: `Revoking '${keyName}' is irreversible. Any system using this key will immediately fail authentication.`,
                confirmText: 'Revoke Key',
                cancelText: 'Cancel',
                isDangerous: true
            });
            if (!confirmed) return;

            try {
                await IntegrationCoreApi.revokeApiKey(keyId, { reason: 'User revoked key via console' });
                showToast(`API Key '${keyName}' revoked.`, 'success');
                await loadApiKeys();
            } catch (err) {
                showToast(err.message || 'Failed to revoke API key', 'danger');
            }
        });
    });
}

function showSecretRevealModal(rawApiKey) {
    if (!modalSecretRevealBackdrop || !revealedSecretInput) return;
    revealedSecretInput.value = rawApiKey;
    modalSecretRevealBackdrop.style.display = 'flex';
}

function hideSecretRevealModal() {
    if (!modalSecretRevealBackdrop || !revealedSecretInput) return;
    revealedSecretInput.value = '';
    modalSecretRevealBackdrop.style.display = 'none';
}

if (btnOpenCreateApiKeyModal && modalCreateApiKeyBackdrop) {
    btnOpenCreateApiKeyModal.addEventListener('click', () => {
        modalCreateApiKeyBackdrop.style.display = 'flex';
    });
}

if (btnCloseCreateApiKeyModal && modalCreateApiKeyBackdrop) {
    btnCloseCreateApiKeyModal.addEventListener('click', () => {
        modalCreateApiKeyBackdrop.style.display = 'none';
    });
}

if (btnCancelCreateApiKey && modalCreateApiKeyBackdrop) {
    btnCancelCreateApiKey.addEventListener('click', () => {
        modalCreateApiKeyBackdrop.style.display = 'none';
    });
}

if (btnCloseRevealModal) {
    btnCloseRevealModal.addEventListener('click', hideSecretRevealModal);
}

if (btnCopyRevealedSecret && revealedSecretInput) {
    btnCopyRevealedSecret.addEventListener('click', async () => {
        try {
            await navigator.clipboard.writeText(revealedSecretInput.value);
            showToast('API Key copied to clipboard!', 'success');
        } catch (e) {
            revealedSecretInput.select();
            document.execCommand('copy');
            showToast('API Key copied to clipboard!', 'success');
        }
    });
}

if (formCreateApiKey) {
    formCreateApiKey.addEventListener('submit', async (e) => {
        e.preventDefault();
        const name = document.getElementById('apiKeyNameInput').value;
        const description = document.getElementById('apiKeyDescInput').value;
        const ownershipScope = document.getElementById('apiKeyScopeSelect').value;
        const environment = document.getElementById('apiKeyEnvSelect').value;
        const rateLimit = document.getElementById('apiKeyRateLimit').value;
        const expiryDays = document.getElementById('apiKeyExpiryDays').value;

        const scopes = [];
        document.querySelectorAll('input[name="apiScope"]:checked').forEach(cb => {
            scopes.push(cb.value);
        });

        if (scopes.length === 0) {
            showToast('Please select at least one permission scope', 'warning');
            return;
        }

        let expiresAt = null;
        if (expiryDays) {
            const exp = new Date();
            exp.setDate(exp.getDate() + parseInt(expiryDays, 10));
            expiresAt = exp.toISOString().slice(0, 19);
        }

        const payload = {
            name,
            description,
            ownershipScope,
            environment,
            scopes,
            rateLimitPerMinute: rateLimit ? parseInt(rateLimit, 10) : null,
            expiresAt
        };

        try {
            const resp = await IntegrationCoreApi.createApiKey(payload);
            modalCreateApiKeyBackdrop.style.display = 'none';
            formCreateApiKey.reset();
            showToast('API Key generated successfully!', 'success');

            if (resp && resp.data && resp.data.rawApiKey) {
                showSecretRevealModal(resp.data.rawApiKey);
            }
            await loadApiKeys();
        } catch (err) {
            showToast(err.message || 'Failed to create API key', 'danger');
        }
    });
}

// Initial load of API Keys alongside other platform items
document.addEventListener('DOMContentLoaded', () => {
    loadApiKeys();
    loadRolePermissions();
});

// ==========================================
// MODULE 12: ROLE-BASED INTEGRATION PERMISSIONS
// ==========================================

const rolePermissionsGridContainer = document.getElementById('rolePermissionsGridContainer');
const rolePermissionsCountLabel = document.getElementById('rolePermissionsCountLabel');
const modalRolePermissionsBackdrop = document.getElementById('modalRolePermissionsBackdrop');
const btnCloseRolePermissionsModal = document.getElementById('btnCloseRolePermissionsModal');
const btnCancelRolePermissions = document.getElementById('btnCancelRolePermissions');
const formConfigureRolePermissions = document.getElementById('formConfigureRolePermissions');
const permRoleTargetInput = document.getElementById('permRoleTargetInput');
const modalRolePermSubtitle = document.getElementById('modalRolePermSubtitle');
const rolePermCheckboxesContainer = document.getElementById('rolePermCheckboxesContainer');
const permRoleReasonInput = document.getElementById('permRoleReasonInput');

let cachedPermissionDefinitions = [];
let cachedRolePermissions = [];

async function loadRolePermissions() {
    if (!rolePermissionsGridContainer) return;

    try {
        if (cachedPermissionDefinitions.length === 0) {
            const defResp = await IntegrationCoreApi.getPermissionDefinitions();
            if (defResp && defResp.data) {
                cachedPermissionDefinitions = defResp.data;
            }
        }

        const roleResp = await IntegrationCoreApi.getRoleIntegrationPermissions(userContext.companyId);
        if (roleResp && roleResp.data) {
            cachedRolePermissions = roleResp.data;
            renderRolePermissionsList(cachedRolePermissions);
        }
    } catch (err) {
        console.error('Failed to load role integration permissions:', err);
        if (rolePermissionsGridContainer) {
            rolePermissionsGridContainer.innerHTML = `<div style="grid-column:1/-1; padding:16px; color:var(--ir-text-muted); font-size:0.85rem;">Role permissions could not be loaded: ${escapeHtml(err.message || 'Access restricted')}</div>`;
        }
    }
}

function renderRolePermissionsList(roles) {
    if (!rolePermissionsGridContainer) return;

    if (!roles || roles.length === 0) {
        rolePermissionsGridContainer.innerHTML = '<div style="grid-column:1/-1; padding:24px; text-align:center; color:var(--ir-text-muted);">No role permission mappings available.</div>';
        if (rolePermissionsCountLabel) rolePermissionsCountLabel.textContent = 'Showing 0 roles';
        return;
    }

    if (rolePermissionsCountLabel) {
        rolePermissionsCountLabel.textContent = `Showing ${roles.length} roles`;
    }

    rolePermissionsGridContainer.innerHTML = roles.map(r => renderRolePermissionCard(r, cachedPermissionDefinitions)).join('');

    // Attach click handlers to "Configure Permissions" buttons
    rolePermissionsGridContainer.querySelectorAll('.btn-edit-role-permissions').forEach(btn => {
        btn.addEventListener('click', () => {
            const role = btn.getAttribute('data-role');
            const displayName = btn.getAttribute('data-name');
            openConfigureRoleModal(role, displayName);
        });
    });
}

function openConfigureRoleModal(role, displayName) {
    if (!modalRolePermissionsBackdrop) return;

    const targetConfig = cachedRolePermissions.find(r => r.role === role);
    if (!targetConfig) return;

    permRoleTargetInput.value = role;
    modalRolePermSubtitle.textContent = `Target Role: ${displayName} (${role})`;
    if (permRoleReasonInput) permRoleReasonInput.value = '';

    const activePerms = new Set(
        Array.isArray(targetConfig.permissions)
            ? targetConfig.permissions.map(p => typeof p === 'string' ? p : p.name)
            : []
    );

    // Build checkboxes from definitions (filtering out platform-restricted if configuring company role)
    rolePermCheckboxesContainer.innerHTML = cachedPermissionDefinitions
        .filter(def => !def.platformRestricted)
        .map(def => {
            const checked = activePerms.has(def.name) ? 'checked' : '';
            return `
                <label style="display:flex; align-items:flex-start; gap:8px; cursor:pointer; padding:4px 0;">
                    <input type="checkbox" name="roleIntegPerm" value="${escapeHtml(def.name)}" ${checked} style="margin-top:3px;">
                    <div>
                        <strong style="font-family:var(--ir-font-mono); font-size:0.8rem; color:var(--ir-text-primary);">${escapeHtml(def.name)}</strong>
                        <div style="font-size:0.75rem; color:var(--ir-text-muted);">${escapeHtml(def.description || '')}</div>
                    </div>
                </label>
            `;
        }).join('');

    modalRolePermissionsBackdrop.style.display = 'flex';
}

if (btnCloseRolePermissionsModal && modalRolePermissionsBackdrop) {
    btnCloseRolePermissionsModal.addEventListener('click', () => {
        modalRolePermissionsBackdrop.style.display = 'none';
    });
}

if (btnCancelRolePermissions && modalRolePermissionsBackdrop) {
    btnCancelRolePermissions.addEventListener('click', () => {
        modalRolePermissionsBackdrop.style.display = 'none';
    });
}

if (formConfigureRolePermissions) {
    formConfigureRolePermissions.addEventListener('submit', async (e) => {
        e.preventDefault();
        const role = permRoleTargetInput.value;
        const reason = permRoleReasonInput ? permRoleReasonInput.value : '';

        const selectedPerms = [];
        document.querySelectorAll('input[name="roleIntegPerm"]:checked').forEach(cb => {
            selectedPerms.push(cb.value);
        });

        const payload = {
            role,
            permissions: selectedPerms,
            reason
        };

        try {
            await IntegrationCoreApi.updateRoleIntegrationPermissions(payload, userContext.companyId);
            modalRolePermissionsBackdrop.style.display = 'none';
            showToast(`Permissions updated for ${role}`, 'success');
            await loadRolePermissions();
        } catch (err) {
            showToast(err.message || 'Failed to update role permissions', 'danger');
        }
    });
}

// =========================================================================
// MODULE 13: INTEGRATION CONSENT & AUTHORIZATION MANAGEMENT LOGIC
// =========================================================================
const consentGridContainer = document.getElementById('consentGridContainer');
const consentCountLabel = document.getElementById('consentCountLabel');
const consentFilterStatus = document.getElementById('consentFilterStatus');

const modalConsentApprovalBackdrop = document.getElementById('modalConsentApprovalBackdrop');
const formApproveConsent = document.getElementById('formApproveConsent');
const approveConsentKeyInput = document.getElementById('approveConsentKeyInput');
const modalApproveConsentSubtitle = document.getElementById('modalApproveConsentSubtitle');
const approveConsentScopesContainer = document.getElementById('approveConsentScopesContainer');
const approveConsentNotesInput = document.getElementById('approveConsentNotesInput');
const btnCloseApproveConsentModal = document.getElementById('btnCloseApproveConsentModal');
const btnCancelApproveConsent = document.getElementById('btnCancelApproveConsent');

const modalConsentRejectBackdrop = document.getElementById('modalConsentRejectBackdrop');
const formRejectConsent = document.getElementById('formRejectConsent');
const rejectConsentKeyInput = document.getElementById('rejectConsentKeyInput');
const rejectConsentReasonInput = document.getElementById('rejectConsentReasonInput');
const btnCloseRejectConsentModal = document.getElementById('btnCloseRejectConsentModal');
const btnCancelRejectConsent = document.getElementById('btnCancelRejectConsent');

const modalConsentRevokeBackdrop = document.getElementById('modalConsentRevokeBackdrop');
const formRevokeConsent = document.getElementById('formRevokeConsent');
const revokeConsentKeyInput = document.getElementById('revokeConsentKeyInput');
const revokeConsentReasonInput = document.getElementById('revokeConsentReasonInput');
const revokeConsentRemoteProviderCheck = document.getElementById('revokeConsentRemoteProviderCheck');
const btnCloseRevokeConsentModal = document.getElementById('btnCloseRevokeConsentModal');
const btnCancelRevokeConsent = document.getElementById('btnCancelRevokeConsent');

const modalConsentHistoryBackdrop = document.getElementById('modalConsentHistoryBackdrop');
const consentHistoryTableContainer = document.getElementById('consentHistoryTableContainer');
const modalConsentHistorySubtitle = document.getElementById('modalConsentHistorySubtitle');
const btnCloseConsentHistoryModal = document.getElementById('btnCloseConsentHistoryModal');
const btnCloseConsentHistoryBtn = document.getElementById('btnCloseConsentHistoryBtn');

let cachedConsents = [];

async function loadConsents() {
    if (!consentGridContainer) return;

    try {
        consentGridContainer.innerHTML = renderLoadingSkeleton({ type: 'cards', count: 2 });
        const params = {
            scope: userContext.isPlatformAdmin ? 'PLATFORM' : (userContext.companyId ? 'COMPANY' : 'PERSONAL_USER'),
            companyId: userContext.companyId
        };
        if (consentFilterStatus && consentFilterStatus.value) {
            params.status = consentFilterStatus.value;
        }

        const resp = await IntegrationCoreApi.listConsentRequests(params);
        if (resp && resp.data && resp.data.content) {
            cachedConsents = resp.data.content;
            renderConsentsList(cachedConsents);
        } else {
            cachedConsents = [];
            renderConsentsList([]);
        }
    } catch (err) {
        console.error('Failed to load integration consents:', err);
        consentGridContainer.innerHTML = `<div style="grid-column:1/-1; padding:16px; color:var(--ir-text-muted); font-size:0.85rem;">Consents could not be loaded: ${escapeHtml(err.message || 'Access restricted')}</div>`;
    }
}

function renderConsentsList(consents) {
    if (!consentGridContainer) return;

    if (!consents || consents.length === 0) {
        consentGridContainer.innerHTML = '<div style="grid-column:1/-1; padding:24px; text-align:center; color:var(--ir-text-muted);">No integration consent records found for the current boundary.</div>';
        if (consentCountLabel) consentCountLabel.textContent = 'Showing 0 consents';
        return;
    }

    if (consentCountLabel) {
        consentCountLabel.textContent = `Showing ${consents.length} consents`;
    }

    consentGridContainer.innerHTML = consents.map(c => renderConsentCard(c)).join('');

    // Attach Action Listeners
    consentGridContainer.querySelectorAll('.btn-approve-consent').forEach(btn => {
        btn.addEventListener('click', () => {
            const key = btn.getAttribute('data-key');
            const name = btn.getAttribute('data-name');
            openApproveConsentModal(key, name);
        });
    });

    consentGridContainer.querySelectorAll('.btn-reject-consent').forEach(btn => {
        btn.addEventListener('click', () => {
            const key = btn.getAttribute('data-key');
            const name = btn.getAttribute('data-name');
            openRejectConsentModal(key, name);
        });
    });

    consentGridContainer.querySelectorAll('.btn-revoke-consent').forEach(btn => {
        btn.addEventListener('click', () => {
            const key = btn.getAttribute('data-key');
            const name = btn.getAttribute('data-name');
            openRevokeConsentModal(key, name);
        });
    });

    consentGridContainer.querySelectorAll('.btn-renew-consent').forEach(btn => {
        btn.addEventListener('click', async () => {
            const key = btn.getAttribute('data-key');
            const name = btn.getAttribute('data-name');
            try {
                await IntegrationCoreApi.renewConsent(key, { expiresInDays: 365, reason: 'Manual renewal by administrator' });
                showToast(`Consent renewed for ${name}`, 'success');
                await loadConsents();
            } catch (err) {
                showToast(err.message || 'Renewal failed', 'danger');
            }
        });
    });

    consentGridContainer.querySelectorAll('.btn-consent-history').forEach(btn => {
        btn.addEventListener('click', () => {
            const key = btn.getAttribute('data-key');
            openConsentHistoryModal(key);
        });
    });
}

function openApproveConsentModal(consentKey, instanceName) {
    if (!modalConsentApprovalBackdrop) return;
    const targetConsent = cachedConsents.find(c => c.consentKey === consentKey);
    if (!targetConsent) return;

    approveConsentKeyInput.value = consentKey;
    modalApproveConsentSubtitle.textContent = `Integration: ${instanceName} (${consentKey})`;
    if (approveConsentNotesInput) approveConsentNotesInput.value = '';

    const reqScopes = Array.isArray(targetConsent.requestedScopes) ? targetConsent.requestedScopes : (targetConsent.requestedScopes ? Array.from(targetConsent.requestedScopes) : []);

    approveConsentScopesContainer.innerHTML = reqScopes.map(scope => `
        <label style="display:flex; align-items:center; gap:8px; cursor:pointer;">
            <input type="checkbox" name="approvedScopeCheck" value="${escapeHtml(scope)}" checked>
            <strong style="font-family:var(--ir-font-mono); font-size:0.8rem; color:var(--ir-text-primary);">${escapeHtml(scope)}</strong>
        </label>
    `).join('');

    modalConsentApprovalBackdrop.style.display = 'flex';
}

function openRejectConsentModal(consentKey, instanceName) {
    if (!modalConsentRejectBackdrop) return;
    rejectConsentKeyInput.value = consentKey;
    if (rejectConsentReasonInput) rejectConsentReasonInput.value = '';
    modalConsentRejectBackdrop.style.display = 'flex';
}

function openRevokeConsentModal(consentKey, instanceName) {
    if (!modalConsentRevokeBackdrop) return;
    revokeConsentKeyInput.value = consentKey;
    if (revokeConsentReasonInput) revokeConsentReasonInput.value = '';
    if (revokeConsentRemoteProviderCheck) revokeConsentRemoteProviderCheck.checked = true;
    modalConsentRevokeBackdrop.style.display = 'flex';
}

async function openConsentHistoryModal(consentKey) {
    if (!modalConsentHistoryBackdrop) return;
    modalConsentHistorySubtitle.textContent = `Consent: ${consentKey}`;
    consentHistoryTableContainer.innerHTML = '<div style="padding:16px; text-align:center; color:var(--ir-text-muted);">Loading audit history...</div>';
    modalConsentHistoryBackdrop.style.display = 'flex';

    try {
        const resp = await IntegrationCoreApi.getConsentHistory(consentKey);
        consentHistoryTableContainer.innerHTML = renderConsentHistoryTable(resp.data || []);
    } catch (err) {
        consentHistoryTableContainer.innerHTML = `<div style="color:var(--ir-danger); padding:16px;">Failed to load history: ${escapeHtml(err.message)}</div>`;
    }
}

// Modal Close Listeners
if (btnCloseApproveConsentModal && modalConsentApprovalBackdrop) {
    btnCloseApproveConsentModal.addEventListener('click', () => modalConsentApprovalBackdrop.style.display = 'none');
}
if (btnCancelApproveConsent && modalConsentApprovalBackdrop) {
    btnCancelApproveConsent.addEventListener('click', () => modalConsentApprovalBackdrop.style.display = 'none');
}
if (btnCloseRejectConsentModal && modalConsentRejectBackdrop) {
    btnCloseRejectConsentModal.addEventListener('click', () => modalConsentRejectBackdrop.style.display = 'none');
}
if (btnCancelRejectConsent && modalConsentRejectBackdrop) {
    btnCancelRejectConsent.addEventListener('click', () => modalConsentRejectBackdrop.style.display = 'none');
}
if (btnCloseRevokeConsentModal && modalConsentRevokeBackdrop) {
    btnCloseRevokeConsentModal.addEventListener('click', () => modalConsentRevokeBackdrop.style.display = 'none');
}
if (btnCancelRevokeConsent && modalConsentRevokeBackdrop) {
    btnCancelRevokeConsent.addEventListener('click', () => modalConsentRevokeBackdrop.style.display = 'none');
}
if (btnCloseConsentHistoryModal && modalConsentHistoryBackdrop) {
    btnCloseConsentHistoryModal.addEventListener('click', () => modalConsentHistoryBackdrop.style.display = 'none');
}
if (btnCloseConsentHistoryBtn && modalConsentHistoryBackdrop) {
    btnCloseConsentHistoryBtn.addEventListener('click', () => modalConsentHistoryBackdrop.style.display = 'none');
}

// Form Submissions
if (formApproveConsent) {
    formApproveConsent.addEventListener('submit', async (e) => {
        e.preventDefault();
        const key = approveConsentKeyInput.value;
        const notes = approveConsentNotesInput ? approveConsentNotesInput.value : '';
        const approvedScopes = [];
        document.querySelectorAll('input[name="approvedScopeCheck"]:checked').forEach(cb => approvedScopes.push(cb.value));

        try {
            await IntegrationCoreApi.approveConsent(key, { approvedScopes, notes });
            modalConsentApprovalBackdrop.style.display = 'none';
            showToast('Integration consent approved successfully', 'success');
            await loadConsents();
        } catch (err) {
            showToast(err.message || 'Approval failed', 'danger');
        }
    });
}

if (formRejectConsent) {
    formRejectConsent.addEventListener('submit', async (e) => {
        e.preventDefault();
        const key = rejectConsentKeyInput.value;
        const reason = rejectConsentReasonInput ? rejectConsentReasonInput.value : '';

        try {
            await IntegrationCoreApi.rejectConsent(key, { reason });
            modalConsentRejectBackdrop.style.display = 'none';
            showToast('Consent request rejected', 'success');
            await loadConsents();
        } catch (err) {
            showToast(err.message || 'Rejection failed', 'danger');
        }
    });
}

if (formRevokeConsent) {
    formRevokeConsent.addEventListener('submit', async (e) => {
        e.preventDefault();
        const key = revokeConsentKeyInput.value;
        const reason = revokeConsentReasonInput ? revokeConsentReasonInput.value : '';
        const attemptProviderRevocation = revokeConsentRemoteProviderCheck ? revokeConsentRemoteProviderCheck.checked : true;

        try {
            await IntegrationCoreApi.revokeConsent(key, { reason, attemptProviderRevocation });
            modalConsentRevokeBackdrop.style.display = 'none';
            showToast('Integration consent revoked', 'success');
            await loadConsents();
        } catch (err) {
            showToast(err.message || 'Revocation failed', 'danger');
        }
    });
}

if (consentFilterStatus) {
    consentFilterStatus.addEventListener('change', () => loadConsents());
}
