import React from 'react';
import type {
  MappingProposalItem,
  MatrixCellState,
  RolePermissionMatrixData,
} from '../../../types/iam-matrix.types';

interface Props {
  matrix: RolePermissionMatrixData;
  proposals: MappingProposalItem[];
  readOnly: boolean;
  onToggleProposal: (item: MappingProposalItem) => void;
  onPageChange: (p: number) => void;
}

function cellBadge(state: MatrixCellState): { label: string; cls: string } {
  switch (state) {
    case 'DIRECT_ALLOW':
      return { label: 'DIRECT', cls: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300' };
    case 'INHERITED_ALLOW':
      return { label: 'INHERITED', cls: 'bg-blue-100 text-blue-800 dark:bg-blue-950/60 dark:text-blue-300' };
    case 'EXPLICIT_DENY':
      return { label: 'DENY', cls: 'bg-rose-100 text-rose-800 dark:bg-rose-950/60 dark:text-rose-300' };
    case 'PROTECTED_BLOCKED':
      return { label: 'PROTECTED', cls: 'bg-slate-200 text-slate-800 dark:bg-slate-800 dark:text-slate-200' };
    case 'CONDITIONAL':
      return { label: 'CONDITIONAL', cls: 'bg-amber-100 text-amber-800 dark:bg-amber-950/60 dark:text-amber-300' };
    case 'UNRESOLVED':
      return { label: 'UNRESOLVED', cls: 'bg-purple-100 text-purple-800' };
    default:
      return { label: '—', cls: 'text-slate-400' };
  }
}

export const RolePermissionMatrixGrid: React.FC<Props> = ({
  matrix,
  proposals,
  readOnly,
  onToggleProposal,
  onPageChange,
}) => {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs dark:border-slate-800 dark:bg-slate-900">
      <div className="overflow-x-auto max-h-[540px]">
        <table className="w-full border-collapse text-left text-xs">
          <thead className="sticky top-0 z-10 bg-white dark:bg-slate-900">
            <tr className="border-b border-slate-200 text-slate-600 dark:border-slate-800 dark:text-slate-300">
              <th className="sticky left-0 z-20 bg-white py-2.5 pr-4 font-semibold dark:bg-slate-900">
                Permission (Domain)
              </th>
              {matrix.roles.map((role) => (
                <th key={role} className="px-2 py-2.5 text-center font-mono text-[11px] font-semibold">
                  {role}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {matrix.rows.map((row) => (
              <tr key={row.permissionKey} className="border-b border-slate-100 last:border-0 dark:border-slate-800/60">
                <td className="sticky left-0 z-10 bg-white py-2 pr-4 dark:bg-slate-900">
                  <div className="font-mono font-semibold text-slate-900 dark:text-white">{row.permissionKey}</div>
                  <div className="text-[10px] text-slate-500">
                    {row.domain} {row.protectedPermission ? '· PROTECTED' : ''}
                  </div>
                </td>
                {matrix.roles.map((role) => {
                  const cell = row.cellsByRole[role];
                  const badge = cellBadge(cell?.state ?? 'UNASSIGNED');
                  const isProposed = proposals.some(
                    (p) => p.canonicalRoleId === role && p.permissionKey === row.permissionKey,
                  );
                  return (
                    <td key={`${row.permissionKey}-${role}`} className="px-2 py-2 text-center">
                      <button
                        type="button"
                        disabled={readOnly || row.protectedPermission}
                        title={cell?.note ?? ''}
                        aria-label={`${role} ${row.permissionKey} ${badge.label}`}
                        onClick={() =>
                          onToggleProposal({
                            canonicalRoleId: role,
                            permissionKey: row.permissionKey,
                            mappingEffect: cell?.state === 'DIRECT_ALLOW' ? 'EXPLICIT_DENY' : 'ALLOW',
                          })
                        }
                        className={`inline-flex rounded-full px-2 py-0.5 text-[10px] font-bold transition-all ${badge.cls} ${
                          isProposed ? 'ring-2 ring-blue-600 ring-offset-1' : ''
                        } disabled:cursor-not-allowed`}
                      >
                        {isProposed ? 'PROPOSED' : badge.label}
                      </button>
                    </td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {matrix.totalPages > 1 && (
        <div className="mt-3 flex items-center justify-between text-xs text-slate-500">
          <span>
            Page {matrix.page + 1} of {matrix.totalPages} ({matrix.totalPermissions} permissions)
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={matrix.page === 0}
              onClick={() => onPageChange(Math.max(0, matrix.page - 1))}
              className="rounded-lg border border-slate-200 px-2.5 py-1 disabled:opacity-40 dark:border-slate-700"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={matrix.page + 1 >= matrix.totalPages}
              onClick={() => onPageChange(matrix.page + 1)}
              className="rounded-lg border border-slate-200 px-2.5 py-1 disabled:opacity-40 dark:border-slate-700"
            >
              Next
            </button>
          </div>
        </div>
      )}
    </div>
  );
};
