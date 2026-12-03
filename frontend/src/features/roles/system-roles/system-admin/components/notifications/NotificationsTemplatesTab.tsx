import React, { useState } from 'react';
import { Mail, Radio, Tag, CheckCircle2, Pencil, Eye, Plus, FileText, Search } from 'lucide-react';
import { NotificationTemplateItem, UpdateTemplatePayload, CreateTemplatePayload } from '../../types/system-admin-notifications.types';
import { EditNotificationTemplateModal } from './EditNotificationTemplateModal';
import { CreateNotificationTemplateModal } from './CreateNotificationTemplateModal';
import { PreviewNotificationTemplateModal } from './PreviewNotificationTemplateModal';

export interface NotificationsTemplatesTabProps {
  templates: NotificationTemplateItem[];
  onUpdateTemplate: (id: string, payload: UpdateTemplatePayload) => Promise<boolean>;
  onCreateTemplate: (payload: CreateTemplatePayload) => Promise<boolean>;
}

export const NotificationsTemplatesTab: React.FC<NotificationsTemplatesTabProps> = ({
  templates, onUpdateTemplate, onCreateTemplate,
}) => {
  const [editingTemplate, setEditingTemplate] = useState<NotificationTemplateItem | null>(null);
  const [previewingTemplate, setPreviewingTemplate] = useState<NotificationTemplateItem | null>(null);
  const [isCreateOpen, setIsCreateOpen] = useState(false);
  const [search, setSearch] = useState('');

  const filtered = templates.filter((t) =>
    !search.trim() ||
    t.name.toLowerCase().includes(search.toLowerCase()) ||
    t.subject.toLowerCase().includes(search.toLowerCase()) ||
    t.category.toLowerCase().includes(search.toLowerCase())
  );

  return (
    <div className="space-y-4">
      <div className="p-6 bg-white rounded-3xl border border-slate-200/90 shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold font-display text-slate-900">
            Notification Templates & Layout Catalog
          </h2>
          <p className="text-xs text-slate-500 mt-0.5">
            Production-grade responsive email, SMS, and in-app templates with dynamic variable interpolation.
          </p>
        </div>
        <div className="flex items-center gap-3">
          <div className="relative">
            <Search className="w-3.5 h-3.5 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text" value={search} onChange={(e) => setSearch(e.target.value)}
              placeholder="Search templates..."
              className="pl-8 pr-3 py-1.5 rounded-xl border border-slate-200 text-xs focus:ring-2 focus:ring-blue-500 focus:outline-hidden"
            />
          </div>
          <button
            type="button" onClick={() => setIsCreateOpen(true)}
            className="inline-flex items-center gap-1.5 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold rounded-xl shadow-xs transition-colors shrink-0"
          >
            <Plus className="w-3.5 h-3.5" />
            Create Template
          </button>
        </div>
      </div>

      {filtered.length === 0 ? (
        <div className="p-12 text-center bg-white rounded-3xl border border-slate-200/90 shadow-xs space-y-3">
          <div className="w-12 h-12 rounded-2xl bg-blue-50 text-blue-600 border border-blue-200 flex items-center justify-center mx-auto">
            <FileText className="w-6 h-6" />
          </div>
          <h3 className="text-sm font-bold text-slate-900 font-display">No Templates Found</h3>
          <p className="text-xs text-slate-500 max-w-md mx-auto">
            {search.trim() ? `No templates match "${search}". Try adjusting your search query.` : 'No notification templates configured yet. Register your first production layout to route automated alerts.'}
          </p>
          {!search.trim() && (
            <button
              type="button" onClick={() => setIsCreateOpen(true)}
              className="mt-2 inline-flex items-center gap-1.5 px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold rounded-xl transition-colors shadow-xs"
            >
              <Plus className="w-3.5 h-3.5" />
              Register New Template
            </button>
          )}
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {filtered.map((tpl) => (
            <div
              key={tpl.id}
              className="rounded-2xl border border-slate-200/90 bg-white p-5 shadow-xs hover:border-blue-200 transition-colors space-y-3"
            >
              <div className="flex items-start justify-between gap-3">
                <div className="flex items-center gap-2.5">
                  <div className="p-2 rounded-xl bg-blue-50 text-blue-600 border border-blue-200/70">
                    {tpl.channel === 'EMAIL' ? <Mail className="w-4 h-4" /> : <Radio className="w-4 h-4" />}
                  </div>
                  <div>
                    <h3 className="text-xs font-bold text-slate-900 font-display">{tpl.name}</h3>
                    <span className="text-[10px] font-mono text-slate-400">
                      Category: {tpl.category} • Channel: {tpl.channel}
                    </span>
                  </div>
                </div>

                <span className={`inline-flex items-center gap-1 text-[10px] font-mono font-bold px-2 py-0.5 rounded border ${
                  tpl.active ? 'text-emerald-700 bg-emerald-50 border-emerald-200' : 'text-slate-500 bg-slate-100 border-slate-200'
                }`}>
                  <CheckCircle2 className="w-3 h-3" />
                  {tpl.active ? 'Active' : 'Draft'}
                </span>
              </div>

              <div className="p-2.5 bg-slate-50 rounded-xl border border-slate-100 text-xs font-medium text-slate-700 truncate">
                <span className="text-[10px] font-mono text-slate-400 uppercase tracking-wider block">Subject</span>
                {tpl.subject}
              </div>

              <div className="space-y-1.5 pt-1">
                <span className="text-[10px] font-mono uppercase text-slate-400 font-semibold flex items-center gap-1">
                  <Tag className="w-3 h-3" />
                  Template Variables
                </span>
                <div className="flex flex-wrap gap-1.5">
                  {tpl.variables.map((v) => (
                    <span key={v} className="px-2 py-0.5 rounded bg-slate-100 text-slate-700 font-mono text-[10px] font-medium">
                      {`{{${v}}}`}
                    </span>
                  ))}
                </div>
              </div>

              <div className="pt-2 border-t border-slate-100 flex items-center justify-between text-[11px] font-mono text-slate-400">
                <span>Updated: {tpl.updatedAt}</span>
                <div className="flex items-center gap-2">
                  <button
                    type="button" onClick={() => setPreviewingTemplate(tpl)}
                    className="inline-flex items-center gap-1 text-slate-600 hover:text-slate-900 font-semibold px-2 py-1 rounded-lg hover:bg-slate-100 transition-colors"
                  >
                    <Eye className="w-3 h-3" />
                    Preview
                  </button>
                  <button
                    type="button" onClick={() => setEditingTemplate(tpl)}
                    className="inline-flex items-center gap-1 text-blue-600 hover:text-blue-700 font-semibold px-2 py-1 rounded-lg bg-blue-50 hover:bg-blue-100 border border-blue-200/60 transition-colors"
                  >
                    <Pencil className="w-3 h-3" />
                    Edit Template
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      {editingTemplate && (
        <EditNotificationTemplateModal
          template={editingTemplate} isOpen={Boolean(editingTemplate)}
          onClose={() => setEditingTemplate(null)} onSave={onUpdateTemplate}
        />
      )}

      {isCreateOpen && (
        <CreateNotificationTemplateModal
          isOpen={isCreateOpen} onClose={() => setIsCreateOpen(false)}
          onCreate={onCreateTemplate}
        />
      )}

      {previewingTemplate && (
        <PreviewNotificationTemplateModal
          template={previewingTemplate} isOpen={Boolean(previewingTemplate)}
          onClose={() => setPreviewingTemplate(null)}
          onEdit={() => {
            const current = previewingTemplate;
            setPreviewingTemplate(null);
            setEditingTemplate(current);
          }}
        />
      )}
    </div>
  );
};
