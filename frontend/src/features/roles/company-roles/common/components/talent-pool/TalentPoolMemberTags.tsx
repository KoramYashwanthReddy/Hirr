import React, { useState } from 'react';
import { Tag, X } from 'lucide-react';

export interface TalentPoolMemberTagsProps {
  tags: string[];
  onAdd: (tag: string) => Promise<void>;
  onRemove: (tag: string) => Promise<void>;
}

export const TalentPoolMemberTags: React.FC<TalentPoolMemberTagsProps> = ({ tags, onAdd, onRemove }) => {
  const [draft, setDraft] = useState('');

  const handleAdd = async () => {
    if (!draft.trim()) return;
    await onAdd(draft.trim());
    setDraft('');
  };

  return (
    <div className="space-y-1.5">
      <div className="flex flex-wrap gap-1">
        {tags.map((t) => (
          <span key={t} className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] bg-[#F4F4F5] dark:bg-[#27272A]">
            {t}
            <button type="button" onClick={() => void onRemove(t)} aria-label={`Remove tag ${t}`}><X className="w-3 h-3" /></button>
          </span>
        ))}
      </div>
      <div className="flex items-center gap-1">
        <input
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          placeholder="+ tag"
          className="w-24 px-2 py-0.5 text-[11px] rounded border border-[#E4E4E7] dark:border-[#27272A] bg-transparent"
        />
        <button type="button" onClick={() => void handleAdd()} className="text-[#2563EB]" aria-label="Add tag"><Tag className="w-3.5 h-3.5" /></button>
      </div>
    </div>
  );
};
