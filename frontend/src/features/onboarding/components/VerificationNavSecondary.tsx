import React from 'react';
import {
  ChevronRight,
  FileText,
  Building,
  FolderOpen,
  AlertTriangle,
  MessageSquare,
  BarChart3,
} from 'lucide-react';
import { VerificationTabKey } from '../types/onboarding.types';
import { SECONDARY_NAV_ITEMS } from '../data/verificationStages.data';

interface SecondaryNavProps {
  activeTab: VerificationTabKey;
  onTabChange: (tab: VerificationTabKey) => void;
  pendingCorrectionsCount: number;
  isOpen: boolean;
  onToggle: () => void;
}

const SECONDARY_ICON_MAP: Record<string, React.ElementType> = {
  overview: FileText,
  'company-info': Building,
  documents: FolderOpen,
  corrections: AlertTriangle,
  communication: MessageSquare,
  analytics: BarChart3,
};

export const VerificationNavSecondary: React.FC<SecondaryNavProps> = ({
  activeTab,
  onTabChange,
  pendingCorrectionsCount,
  isOpen,
  onToggle,
}) => {
  return (
    <div className="pt-2 border-t border-zinc-100 space-y-1">
      <button
        type="button"
        onClick={onToggle}
        className="w-full text-left px-1 py-1 text-[10px] font-bold text-zinc-400 hover:text-zinc-600 uppercase tracking-wider flex items-center justify-between cursor-pointer"
      >
        <span>More Workspace Pages</span>
        <ChevronRight size={12} className={`transition-transform ${isOpen ? 'rotate-90' : ''}`} />
      </button>

      {isOpen && (
        <div className="space-y-1 pt-1 animate-in fade-in duration-100">
          {SECONDARY_NAV_ITEMS.map((item) => {
            const Icon = SECONDARY_ICON_MAP[item.key] || FileText;
            const isActive = activeTab === item.key;
            return (
              <button
                key={item.key}
                type="button"
                onClick={() => onTabChange(item.key as VerificationTabKey)}
                className={`w-full text-left px-2.5 py-1.5 rounded-lg text-xs font-medium flex items-center justify-between transition-colors cursor-pointer ${
                  isActive ? 'bg-blue-50 text-blue-700 font-bold' : 'text-zinc-600 hover:bg-zinc-50 hover:text-zinc-900'
                }`}
              >
                <div className="flex items-center gap-2">
                  <Icon size={13} className={isActive ? 'text-blue-600' : 'text-zinc-400'} />
                  <span>{item.label}</span>
                </div>
                {item.key === 'corrections' && pendingCorrectionsCount > 0 && (
                  <span className="w-4 h-4 rounded-full bg-amber-500 text-white text-[10px] font-bold flex items-center justify-center">
                    {pendingCorrectionsCount}
                  </span>
                )}
              </button>
            );
          })}
        </div>
      )}
    </div>
  );
};
