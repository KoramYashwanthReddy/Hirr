import React from 'react';
import { Link } from 'react-router-dom';
import { RefreshCw, ShieldAlert } from 'lucide-react';
import { usePermissionCatalog } from '../../hooks/usePermissionCatalog';
import { PermissionCatalogTable } from '../../components/security/iam/PermissionCatalogTable';
import { PermissionDetailPanel } from '../../components/security/iam/PermissionDetailPanel';

interface Props {
  activeRole: string;
}

export const PermissionCatalogSection: React.FC<Props> = ({ activeRole }) => {
  const {
    summary,
    permissions,
    bundles,
    selectedDetail,
    setSelectedDetail,
    search,
    setSearch,
    domain,
    setDomain,
    sensitivity,
    setSensitivity,
    lifecycleStatus,
    setLifecycleStatus,
    protectedOnly,
    setProtectedOnly,
    nonDelegableOnly,
    setNonDelegableOnly,
    page,
    setPage,
    loading,
    submitting,
    error,
    message,
    refresh,
    selectPermission,
    submitMetadataRequest,
  } = usePermissionCatalog();

  const readOnly = activeRole === 'AUDIT_ADMIN' || activeRole === 'COMPLIANCE_ADMIN';
  const matrixPath =
    activeRole === 'SECURITY_ADMIN'
      ? '/security-admin/role-permission-matrix'
      : activeRole === 'SUPER_ADMIN'
        ? '/super-admin/role-permission-matrix'
        : '/system-admin/security/role-permission-matrix';

  return (
    <section aria-labelledby="permission-catalog-heading" className="space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 id="permission-catalog-heading" className="text-xl font-bold font-space-grotesk text-slate-900 dark:text-white">
            Enterprise Permission Catalog
          </h1>
          <p className="mt-1 text-xs text-slate-500">
            Canonical permissions, classification, non-delegable protections, dependencies, and bundles (Module 52)
          </p>
        </div>
        <div className="flex gap-2">
          <Link to={matrixPath} className="rounded-xl bg-blue-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-blue-700">
            Open Role-Permission Matrix
          </Link>
          <button
            type="button"
            onClick={() => void refresh()}
            disabled={loading}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>
      </div>

      {readOnly && (
        <div className="flex items-center gap-2 rounded-xl border border-blue-200 bg-blue-50 px-4 py-2 text-xs text-blue-900">
          <ShieldAlert className="h-4 w-4" />
          Read-only catalog inspection active for {activeRole}.
        </div>
      )}

      {error && <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-xs text-rose-800">{error}</div>}
      {message && <div role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs text-emerald-800">{message}</div>}

      {summary && (
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4 text-xs">
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <span className="text-slate-500">Total Canonical Permissions</span>
            <p className="mt-1 text-2xl font-bold">{summary.totalPermissions}</p>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <span className="text-slate-500">Protected / Non-Delegable</span>
            <p className="mt-1 text-2xl font-bold">
              {summary.protectedPermissions} / {summary.nonDelegablePermissions}
            </p>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <span className="text-slate-500">Conditional / Bundles</span>
            <p className="mt-1 text-2xl font-bold">
              {summary.conditionalPermissions} / {summary.bundlesCount}
            </p>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <span className="text-slate-500">Authority Status</span>
            <p className="mt-1 text-lg font-bold text-amber-700">{summary.authorityStatus}</p>
          </div>
        </div>
      )}

      <PermissionCatalogTable
        permissions={permissions}
        domains={summary ? Object.keys(summary.byDomain) : []}
        search={search}
        onSearchChange={(v) => {
          setPage(0);
          setSearch(v);
        }}
        domain={domain}
        onDomainChange={(v) => {
          setPage(0);
          setDomain(v);
        }}
        sensitivity={sensitivity}
        onSensitivityChange={(v) => {
          setPage(0);
          setSensitivity(v);
        }}
        lifecycleStatus={lifecycleStatus}
        onLifecycleChange={(v) => {
          setPage(0);
          setLifecycleStatus(v);
        }}
        protectedOnly={protectedOnly}
        onProtectedOnlyChange={(v) => {
          setPage(0);
          setProtectedOnly(v);
        }}
        nonDelegableOnly={nonDelegableOnly}
        onNonDelegableOnlyChange={(v) => {
          setPage(0);
          setNonDelegableOnly(v);
        }}
        page={page}
        onPageChange={setPage}
        onSelectPermission={(k) => void selectPermission(k)}
      />

      {selectedDetail && (
        <PermissionDetailPanel
          detail={selectedDetail}
          readOnly={readOnly}
          submitting={submitting}
          onClose={() => setSelectedDetail(null)}
          onRequestMetadataChange={(p) => void submitMetadataRequest(p)}
        />
      )}

      {bundles.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-white p-4 text-xs dark:border-slate-800 dark:bg-slate-900">
          <h2 className="font-semibold text-slate-900 dark:text-white">Permission Bundles &amp; Templates</h2>
          <div className="mt-2 grid gap-2 sm:grid-cols-2">
            {bundles.map((b) => (
              <div key={b.id} className="rounded-xl border border-slate-100 p-3 dark:border-slate-800">
                <div className="font-semibold">{b.name} ({b.bundleCode})</div>
                <div className="text-slate-500">{b.bundleType} · {b.status} · {b.permissionKeys.length} permissions</div>
              </div>
            ))}
          </div>
        </div>
      )}
    </section>
  );
};
