import React from 'react';
import { TableColumn } from '../../types/company-common.types';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStateBanner } from '../feedback/CompanyStateBanner';

export interface CompanyDataTableProps<T> {
  columns: TableColumn<T>[];
  rows: T[];
  getRowKey: (row: T, index: number) => string | number;
  emptyTitle?: string;
  emptyMessage?: string;
  onEmptyAction?: () => void;
  emptyActionLabel?: string;
}

export function CompanyDataTable<T>({
  columns,
  rows,
  getRowKey,
  emptyTitle = 'No records found',
  emptyMessage = 'There are no items to display yet.',
  onEmptyAction,
  emptyActionLabel,
}: CompanyDataTableProps<T>): React.ReactElement {
  if (!rows.length) {
    return (
      <CompanyStateBanner
        variant="empty"
        title={emptyTitle}
        message={emptyMessage}
        actionLabel={emptyActionLabel}
        onAction={onEmptyAction}
      />
    );
  }

  return (
    <div className={companyRoleStyles.tableWrap}>
      <table className={companyRoleStyles.table}>
        <thead>
          <tr>
            {columns.map((col) => (
              <th key={col.key} className={`${companyRoleStyles.th} ${col.className || ''}`}>
                {col.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row, idx) => (
            <tr key={getRowKey(row, idx)} className="hover:bg-[#FAFAFA] dark:hover:bg-[#18181B]/60">
              {columns.map((col) => (
                <td key={col.key} className={`${companyRoleStyles.td} ${col.className || ''}`}>
                  {col.render(row)}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
