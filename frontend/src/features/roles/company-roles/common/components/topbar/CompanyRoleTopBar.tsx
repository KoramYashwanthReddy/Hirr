import React from 'react';
import { Building2, Menu, PanelLeftClose, PanelLeftOpen } from 'lucide-react';
import { CompanyContextInfo } from '../../types/company-common.types';
import { TopBarGlobalSearch } from './TopBarGlobalSearch';
import { TopBarNotifications } from './TopBarNotifications';

export interface CompanyRoleTopBarProps {
  pageTitle: string;
  company: CompanyContextInfo | null;
  onOpenMobile: () => void;
  sidebarCollapsed?: boolean;
  onToggleSidebar?: () => void;
}

export const CompanyRoleTopBar: React.FC<CompanyRoleTopBarProps> = ({
  pageTitle,
  company,
  onOpenMobile,
  sidebarCollapsed = false,
  onToggleSidebar,
}) => (
  <header className="sticky top-0 z-30 h-14 bg-[#FFFFFF] dark:bg-[#121215] border-b border-[#E4E4E7] dark:border-[#27272A] px-4 sm:px-6 flex items-center justify-between gap-3">
    <div className="flex items-center gap-2.5 min-w-0">
      <button
        type="button"
        onClick={onOpenMobile}
        className="md:hidden p-2 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] text-[#52525B]"
        aria-label="Open navigation menu"
      >
        <Menu className="w-4 h-4" />
      </button>
      {onToggleSidebar && (
        <button
          type="button"
          onClick={onToggleSidebar}
          className="hidden md:inline-flex p-2 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] text-[#52525B] dark:text-[#A1A1AA] hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] transition-colors cursor-pointer"
          aria-label={sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
          title={sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
        >
          {sidebarCollapsed ? <PanelLeftOpen className="w-4 h-4" /> : <PanelLeftClose className="w-4 h-4" />}
        </button>
      )}
      <h1 className="font-display text-sm sm:text-base font-semibold tracking-tight truncate">
        {pageTitle}
      </h1>
    </div>

    <TopBarGlobalSearch />

    <div className="flex items-center gap-2.5 shrink-0">
      <TopBarNotifications />
      {company && (
        <span className="hidden lg:inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-medium bg-[#F4F4F5] dark:bg-[#18181B] border border-[#E4E4E7] dark:border-[#27272A] text-[#52525B] dark:text-[#A1A1AA]">
          <Building2 className="w-3.5 h-3.5 text-[#2563EB]" />
          <span className="truncate max-w-[160px]">{company.name}</span>
        </span>
      )}
    </div>
  </header>
);
