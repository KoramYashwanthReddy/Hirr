import { ComponentType, SVGProps } from 'react';

export interface AdminNavSubItem {
  id: string;
  label: string;
  path: string;
  badge?: string;
  isExternal?: boolean;
}

export interface AdminNavItem {
  id: string;
  label: string;
  path: string;
  icon: ComponentType<SVGProps<SVGSVGElement>>;
  badge?: string;
  badgeVariant?: 'live' | 'audit' | 'kyb' | 'ledger' | 'radar' | 'sla' | 'neutral';
  isExternal?: boolean;
  subItems?: AdminNavSubItem[];
}

export interface AdminSidebarProps {
  isCollapsed: boolean;
  onToggleCollapse: () => void;
  activeRole?: string;
  mobileOpen?: boolean;
  onCloseMobile?: () => void;
}

export interface AdminConsoleLayoutProps {
  children: React.ReactNode;
  activeRole?: string;
  pageTitle?: string;
}
