import React from 'react';
import { Link, useLocation } from 'react-router-dom';
import {
  LayoutDashboard, Sparkles, BarChart3, Briefcase, FileText, Clock, Calendar,
  Users, Layers, LayoutGrid, Shield, Building2, User, Key, CreditCard, Gauge,
  Receipt, Wallet, RefreshCw, AlertTriangle, Lock, Plug, LifeBuoy, Settings, X,
  PanelLeftClose, PanelLeftOpen,
} from 'lucide-react';
import { CompanyNavGroup } from '../../types/company-common.types';
import { CompanySidebarProfileMenu } from './CompanySidebarProfileMenu';

export interface CompanyRoleSidebarProps {
  groups: CompanyNavGroup[];
  roleLabel: string;
  brandName?: string;
  homePath?: string;
  mobileOpen: boolean;
  onCloseMobile: () => void;
  collapsed?: boolean;
  onToggleCollapse?: () => void;
}

const ICONS: Record<string, React.ReactNode> = {
  dashboard: <LayoutDashboard className="w-4 h-4 shrink-0" />,
  sparkles: <Sparkles className="w-4 h-4 shrink-0" />,
  chart: <BarChart3 className="w-4 h-4 shrink-0" />,
  briefcase: <Briefcase className="w-4 h-4 shrink-0" />,
  file: <FileText className="w-4 h-4 shrink-0" />,
  clock: <Clock className="w-4 h-4 shrink-0" />,
  calendar: <Calendar className="w-4 h-4 shrink-0" />,
  users: <Users className="w-4 h-4 shrink-0" />,
  layers: <Layers className="w-4 h-4 shrink-0" />,
  grid: <LayoutGrid className="w-4 h-4 shrink-0" />,
  shield: <Shield className="w-4 h-4 shrink-0" />,
  building: <Building2 className="w-4 h-4 shrink-0" />,
  user: <User className="w-4 h-4 shrink-0" />,
  key: <Key className="w-4 h-4 shrink-0" />,
  card: <CreditCard className="w-4 h-4 shrink-0" />,
  gauge: <Gauge className="w-4 h-4 shrink-0" />,
  receipt: <Receipt className="w-4 h-4 shrink-0" />,
  wallet: <Wallet className="w-4 h-4 shrink-0" />,
  refresh: <RefreshCw className="w-4 h-4 shrink-0" />,
  alert: <AlertTriangle className="w-4 h-4 shrink-0" />,
  lock: <Lock className="w-4 h-4 shrink-0" />,
  plug: <Plug className="w-4 h-4 shrink-0" />,
  lifeBuoy: <LifeBuoy className="w-4 h-4 shrink-0" />,
  settings: <Settings className="w-4 h-4 shrink-0" />,
};

export const CompanyRoleSidebar: React.FC<CompanyRoleSidebarProps> = ({
  groups,
  roleLabel,
  brandName = 'HirrApp',
  homePath = '/app/company-owner/dashboard/',
  mobileOpen,
  onCloseMobile,
  collapsed = false,
  onToggleCollapse,
}) => {
  const { pathname } = useLocation();

  return (
    <>
      {mobileOpen && (
        <div className="fixed inset-0 z-40 bg-black/40 md:hidden" onClick={onCloseMobile} aria-hidden="true" />
      )}
      <aside
        aria-label="Company Workspace Navigation"
        className={`fixed md:sticky top-0 left-0 z-50 md:z-auto h-screen shrink-0 bg-[#FFFFFF] dark:bg-[#121215] border-r border-[#E4E4E7] dark:border-[#27272A] flex flex-col transition-all duration-200 ${
          collapsed ? 'w-64 md:w-16' : 'w-64'
        } ${mobileOpen ? 'translate-x-0' : '-translate-x-full md:translate-x-0'}`}
      >
        <div className={`h-14 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center ${collapsed ? 'md:justify-center px-3' : 'justify-between px-4'}`}>
          <Link to={homePath} className="flex items-center gap-2.5 min-w-0" title={brandName}>
            <span className="w-7 h-7 shrink-0 rounded-lg bg-[#09090B] dark:bg-[#FAFAFA] text-white dark:text-[#09090B] font-display font-bold text-sm flex items-center justify-center">
              {brandName.charAt(0).toUpperCase()}
            </span>
            {!collapsed && (
              <div className="leading-tight min-w-0">
                <div className="font-display font-bold text-sm tracking-tight truncate">{brandName}</div>
                <div className="text-[10px] font-semibold uppercase tracking-wider text-[#2563EB] truncate">{roleLabel}</div>
              </div>
            )}
          </Link>
          {onToggleCollapse && !collapsed && (
            <button
              type="button"
              onClick={onToggleCollapse}
              className="hidden md:inline-flex p-1.5 rounded-lg text-[#52525B] hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] cursor-pointer"
              aria-label="Collapse navigation"
              title="Collapse navigation"
            >
              <PanelLeftClose className="w-4 h-4" />
            </button>
          )}
          <button
            type="button"
            onClick={onCloseMobile}
            className="md:hidden p-1.5 rounded-lg text-[#52525B] hover:bg-[#F4F4F5]"
            aria-label="Close navigation menu"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <nav className="flex-1 overflow-y-auto px-2.5 py-4 space-y-5">
          {groups.map((group) => (
            <div key={group.title}>
              {!collapsed && (
                <div className="px-2.5 mb-1.5 text-[10px] font-semibold uppercase tracking-wider text-[#71717A]">
                  {group.title}
                </div>
              )}
              <ul className="space-y-0.5">
                {group.items.map((item) => {
                  const normPath = item.path.replace(/\/+$/, '');
                  const normCurrent = pathname.replace(/\/+$/, '');
                  const active = normCurrent === normPath || normCurrent.endsWith(`/${item.id}`);
                  return (
                    <li key={item.id}>
                      <Link
                        to={item.path}
                        onClick={onCloseMobile}
                        title={collapsed ? item.label : undefined}
                        aria-label={item.label}
                        className={`flex items-center ${collapsed ? 'md:justify-center px-2' : 'gap-2.5 px-2.5'} py-2 rounded-lg text-xs font-medium transition-colors ${
                          active
                            ? 'bg-[#EFF6FF] dark:bg-blue-950/40 text-[#2563EB] dark:text-[#3B82F6] font-semibold'
                            : 'text-[#52525B] dark:text-[#A1A1AA] hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] hover:text-[#09090B] dark:hover:text-[#FAFAFA]'
                        }`}
                      >
                        {ICONS[item.iconKey] || <LayoutDashboard className="w-4 h-4 shrink-0" />}
                        <span className={`truncate ${collapsed ? 'md:hidden' : ''}`}>{item.label}</span>
                      </Link>
                    </li>
                  );
                })}
              </ul>
            </div>
          ))}
        </nav>

        <CompanySidebarProfileMenu roleLabel={roleLabel} collapsed={collapsed} onNavigate={onCloseMobile} />
      </aside>
    </>
  );
};
