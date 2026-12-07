import React, { useEffect, useState } from 'react';
import { Lock, Send, Trash2, Users, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyTalentPoolApi } from '../../api/company-talent-pool.api';
import { RecruiterCandidateNote } from '../../types/company-talent-pool.types';
import { CompanyApiError } from '../../types/company-common.types';

export interface TalentPoolNotesModalProps {
  open: boolean;
  candidateUserId: number;
  candidateName: string;
  poolId?: number;
  onClose: () => void;
  onChanged: () => void;
}

export const TalentPoolNotesModal: React.FC<TalentPoolNotesModalProps> = ({
  open,
  candidateUserId,
  candidateName,
  poolId,
  onClose,
  onChanged,
}) => {
  const [notes, setNotes] = useState<RecruiterCandidateNote[]>([]);
  const [content, setContent] = useState('');
  const [visibility, setVisibility] = useState<'TEAM' | 'PRIVATE'>('TEAM');
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadNotes = async () => {
    setLoading(true);
    setError(null);
    try {
      setNotes(await companyTalentPoolApi.getNotes(candidateUserId));
    } catch (err) {
      setError((err as CompanyApiError)?.message || 'Unable to load notes.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (open) void loadNotes();
  }, [open, candidateUserId]);

  if (!open) return null;

  const handleAdd = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!content.trim()) return;
    setBusy(true);
    try {
      await companyTalentPoolApi.addNote(candidateUserId, { noteContent: content.trim(), visibility, poolId });
      setContent('');
      await loadNotes();
      onChanged();
    } catch (err) {
      setError((err as CompanyApiError)?.message || 'Unable to add note.');
    } finally {
      setBusy(false);
    }
  };

  const handleDelete = async (noteId: number) => {
    setBusy(true);
    try {
      await companyTalentPoolApi.deleteNote(noteId);
      await loadNotes();
      onChanged();
    } catch (err) {
      setError((err as CompanyApiError)?.message || 'Unable to delete note.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div role="dialog" aria-modal="true" className="fixed inset-0 z-50 bg-black/50 backdrop-blur-[2px] flex items-center justify-center p-4">
      <div className="w-full max-w-xl max-h-[85vh] bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl flex flex-col overflow-hidden">
        <div className="px-5 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between">
          <div>
            <h3 className="font-display text-base font-semibold">Recruiter Notes — {candidateName}</h3>
            <p className="text-xs text-[#71717A]">Shared team intelligence and private sourcing observations.</p>
          </div>
          <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn}><X className="w-4 h-4" /> Close</button>
        </div>

        <div className="flex-1 overflow-y-auto p-5 space-y-3">
          {error && <div className="p-2.5 rounded-lg bg-red-50 dark:bg-red-950/30 text-xs text-red-600">{error}</div>}
          {loading ? (
            <div className="text-xs text-[#71717A]">Loading notes...</div>
          ) : notes.length === 0 ? (
            <div className="text-xs text-[#71717A] py-4 text-center">No recruiter notes recorded yet.</div>
          ) : (
            notes.map((n) => (
              <div key={n.id} className="p-3 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#18181B] space-y-1.5">
                <div className="flex items-center justify-between text-[11px] text-[#71717A]">
                  <span className="font-medium text-[#09090B] dark:text-[#FAFAFA]">{n.authorName || 'Recruiter'}</span>
                  <div className="flex items-center gap-2">
                    <span className="inline-flex items-center gap-1">{n.visibility === 'PRIVATE' ? <Lock className="w-3 h-3" /> : <Users className="w-3 h-3" />} {n.visibility}</span>
                    {n.canEdit && (
                      <button type="button" disabled={busy} onClick={() => handleDelete(n.id)} className="text-red-500 hover:text-red-700" aria-label="Delete note">
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    )}
                  </div>
                </div>
                <p className="text-xs whitespace-pre-wrap">{n.noteContent}</p>
              </div>
            ))
          )}
        </div>

        <form onSubmit={handleAdd} className="p-4 border-t border-[#E4E4E7] dark:border-[#27272A] space-y-2.5">
          <textarea rows={2} required value={content} onChange={(e) => setContent(e.target.value)} placeholder="Add sourcing note..." className={companyRoleStyles.input} />
          <div className="flex items-center justify-between gap-2">
            <select value={visibility} onChange={(e) => setVisibility(e.target.value as 'TEAM' | 'PRIVATE')} className={`${companyRoleStyles.input} w-40`}>
              <option value="TEAM">Team Visible</option>
              <option value="PRIVATE">Private Note</option>
            </select>
            <button type="submit" disabled={busy} className={companyRoleStyles.primaryBtn}><Send className="w-3.5 h-3.5" /> Add Note</button>
          </div>
        </form>
      </div>
    </div>
  );
};
