import React from 'react';
import { LegalSectionItem } from '../types/landing.types';

interface LegalDocumentSidebarProps {
  sections: LegalSectionItem[];
  activeSectionId?: string;
  onSelectSection?: (id: string) => void;
}

export const LegalDocumentSidebar: React.FC<LegalDocumentSidebarProps> = ({
  sections,
  activeSectionId,
  onSelectSection,
}) => {
  return (
    <nav
      aria-label="Document table of contents"
      className="sticky top-24 hidden lg:block rounded-2xl border border-slate-200/80 bg-white p-5 shadow-xs"
    >
      <div className="mb-3 text-[11px] font-bold font-mono uppercase tracking-wider text-slate-400">
        Table of Contents
      </div>
      <ul className="space-y-1 text-xs">
        {sections.map((section) => {
          const isActive = activeSectionId === section.id;
          return (
            <li key={section.id}>
              <a
                href={`#${section.id}`}
                onClick={(e) => {
                  if (onSelectSection) {
                    e.preventDefault();
                    onSelectSection(section.id);
                  }
                }}
                className={`block rounded-lg px-2.5 py-2 font-medium transition-colors duration-150 ${
                  isActive
                    ? 'bg-blue-50 text-blue-700 font-semibold'
                    : 'text-slate-600 hover:bg-slate-50 hover:text-slate-900'
                }`}
              >
                {section.title}
              </a>
            </li>
          );
        })}
      </ul>
    </nav>
  );
};
