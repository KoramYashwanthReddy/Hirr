import React, { useMemo } from 'react';
import { Check, Minus, Shield } from 'lucide-react';
import { RolePermissionConfig } from '../../types/company-team.types';

export function formatPermissionLabel(key: string): string {
  return key
    .toLowerCase()
    .split('_')
    .filter(Boolean)
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(' ');
}

export interface RolePermissionMatrixProps {
  roleConfigs: RolePermissionConfig[];
  onConfigure: (cfg: RolePermissionConfig) => void;
}

export const RolePermissionMatrix: React.FC<RolePermissionMatrixProps> = ({ roleConfigs, onConfigure }) => {
  const allPermissions = useMemo(
    () => Array.from(new Set(roleConfigs.flatMap((r) => r.permissions || []))).sort(),
    [roleConfigs],
  );

  if (roleConfigs.length === 0) return null;

  return (
    <div className="rounded-xl border border-[#E4E4E7] dark:border-[#27272A] bg-white dark:bg-[#121215] overflow-hidden">
      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse text-xs">
          <thead>
            <tr className="border-b border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#18181B]">
              <th className="py-3 px-4 font-semibold text-[#52525B] dark:text-[#A1A1AA] min-w-[220px]">
                Capability
              </th>
              {roleConfigs.map((cfg) => (
                <th key={cfg.role} className="py-3 px-4 text-center min-w-[140px]">
                  <div className="inline-flex flex-col items-center gap-1">
                    <span className="inline-flex items-center gap-1.5 font-display font-semibold text-[#09090B] dark:text-[#FAFAFA]">
                      <Shield className="w-3.5 h-3.5 text-[#2563EB]" />
                      {cfg.roleNameFormatted}
                    </span>
                    <button
                      type="button"
                      onClick={() => onConfigure(cfg)}
                      className="text-[11px] font-medium text-[#2563EB] hover:underline cursor-pointer"
                    >
                      Configure ({cfg.permissions.length})
                    </button>
                  </div>
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-[#E4E4E7] dark:divide-[#27272A]">
            {allPermissions.map((perm) => (
              <tr key={perm} className="hover:bg-[#FAFAFA] dark:hover:bg-[#18181B]/60">
                <td className="py-2.5 px-4">
                  <div className="font-medium text-[#09090B] dark:text-[#FAFAFA]">{formatPermissionLabel(perm)}</div>
                  <div className="font-mono text-[10px] text-[#71717A]">{perm}</div>
                </td>
                {roleConfigs.map((cfg) => {
                  const granted = cfg.permissions.includes(perm);
                  return (
                    <td key={`${cfg.role}-${perm}`} className="py-2.5 px-4 text-center">
                      {granted ? (
                        <span
                          className="inline-flex items-center justify-center w-6 h-6 rounded-full bg-blue-50 text-[#2563EB] dark:bg-blue-950/50 dark:text-blue-400"
                          title={`${cfg.roleNameFormatted}: Granted`}
                        >
                          <Check className="w-3.5 h-3.5" />
                        </span>
                      ) : (
                        <span className="inline-flex items-center justify-center w-6 h-6 text-[#A1A1AA]" title="Not granted">
                          <Minus className="w-3.5 h-3.5" />
                        </span>
                      )}
                    </td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
