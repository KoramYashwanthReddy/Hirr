export interface CompanyNavItem {
  id: string;
  label: string;
  path: string;
  iconKey: string;
  badge?: string | number;
}

export interface CompanyNavGroup {
  title: string;
  items: CompanyNavItem[];
}

export interface KpiMetricItem {
  label: string;
  value: string | number;
  subtext?: string;
  tone?: 'default' | 'blue' | 'green' | 'amber' | 'red';
}

export interface TableColumn<T> {
  key: string;
  header: string;
  render: (row: T) => React.ReactNode;
  className?: string;
}

export interface CompanyContextInfo {
  id: number;
  name: string;
  role?: string;
  status?: string;
}

export interface CompanyApiError {
  status: number;
  message: string;
  correlationId?: string;
}
