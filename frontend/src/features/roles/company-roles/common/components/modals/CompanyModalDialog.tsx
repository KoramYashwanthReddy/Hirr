import React, { useEffect } from 'react';
import { X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';

export interface CompanyModalDialogProps {
  open: boolean;
  title: string;
  subtitle?: string;
  maxWidthClass?: string;
  onClose: () => void;
  children: React.ReactNode;
}

export const CompanyModalDialog: React.FC<CompanyModalDialogProps> = ({
  open,
  title,
  subtitle,
  maxWidthClass = 'max-w-lg',
  onClose,
  children,
}) => {
  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onClose]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 backdrop-blur-[1px] p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="company-modal-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div
        className={`w-full ${maxWidthClass} rounded-2xl border border-[#E4E4E7] dark:border-[#27272A] bg-white dark:bg-[#121215] shadow-2xl p-6 space-y-4 max-h-[90vh] overflow-y-auto`}
      >
        <div className="flex items-start justify-between gap-3">
          <div>
            <h2 id="company-modal-title" className={companyRoleStyles.sectionTitle}>
              {title}
            </h2>
            {subtitle && <p className="text-xs text-[#71717A] mt-0.5">{subtitle}</p>}
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="p-1.5 rounded-lg text-[#71717A] hover:text-[#09090B] dark:hover:text-[#FAFAFA] hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
        {children}
      </div>
    </div>
  );
};
