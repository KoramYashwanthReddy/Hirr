import React from 'react';
import { AdminConsoleLayout } from '../../../system-admin/../components/AdminConsoleLayout';
import { useSystemAdminSupport } from '../../../system-admin/hooks/useSystemAdminSupport';
import {
  SupportNavTabs,
  SupportHeader,
  SupportKpiCards,
  SupportCommandCenterTab,
  SupportTicketDeskTab,
  SupportTicketDetailModal,
  SupportTriageTab,
  SupportEscalationsTab,
  SupportSlaTab,
  SupportTeamsTab,
  SupportKnowledgeTab,
  SupportCopilotTab,
  SupportAuditTab,
  NewTicketModal,
  DeclareIncidentModal,
} from '../../../system-admin/components/support';
import { SupportTabId } from '../../../system-admin/types/system-admin-support.types';

export interface SystemAdminSupportPageProps {
  activeRole?: string;
  initialTab?: SupportTabId;
}

export const SystemAdminSupportPage: React.FC<SystemAdminSupportPageProps> = ({
  activeRole = 'SYSTEM_ADMIN',
  initialTab = 'command-center',
}) => {
  const {
    activeTab,
    setActiveTab,
    kpis,
    tickets,
    rawTickets,
    slaPolicies,
    triageRules,
    incidents,
    agents,
    macros,
    auditLogs,
    isLoading,
    isMutating,
    feedback,
    searchQuery,
    setSearchQuery,
    priorityFilter,
    setPriorityFilter,
    statusFilter,
    setStatusFilter,
    tierFilter,
    setTierFilter,
    selectedTicket,
    setSelectedTicket,
    isNewTicketOpen,
    setIsNewTicketOpen,
    isDeclareIncidentOpen,
    setIsDeclareIncidentOpen,
    handleCreateTicket,
    handleUpdateStatus,
    handleAssignTicket,
    handleDeclareIncident,
    handleToggleTriageRule,
    handleToggleAgentStatus,
    refreshData,
  } = useSystemAdminSupport(initialTab);

  return (
    <AdminConsoleLayout activeRole={activeRole} pageTitle="Enterprise Support">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 animate-in fade-in duration-150">
        {feedback && (
          <div
            className={`mb-6 p-4 rounded-2xl border text-xs font-semibold flex items-center justify-between ${
              feedback.type === 'success'
                ? 'bg-emerald-50 text-emerald-800 border-emerald-200'
                : 'bg-rose-50 text-rose-800 border-rose-200'
            }`}
          >
            <span>{feedback.message}</span>
          </div>
        )}

        <SupportHeader
          activeTab={activeTab}
          isLoading={isLoading}
          onRefresh={refreshData}
          onOpenNewTicket={() => setIsNewTicketOpen(true)}
          onOpenDeclareIncident={() => setIsDeclareIncidentOpen(true)}
        />

        <SupportKpiCards metrics={kpis} />

        {activeTab === 'command-center' && (
          <SupportCommandCenterTab
            tickets={rawTickets}
            incidents={incidents}
            agents={agents}
            onSelectTicket={setSelectedTicket}
            onNavigateTab={setActiveTab}
          />
        )}

        {activeTab === 'tickets' && (
          <SupportTicketDeskTab
            tickets={tickets}
            searchQuery={searchQuery}
            onSearchChange={setSearchQuery}
            priorityFilter={priorityFilter}
            onPriorityFilterChange={setPriorityFilter}
            statusFilter={statusFilter}
            onStatusFilterChange={setStatusFilter}
            tierFilter={tierFilter}
            onTierFilterChange={setTierFilter}
            onSelectTicket={setSelectedTicket}
          />
        )}

        {activeTab === 'triage' && (
          <SupportTriageTab rules={triageRules} onToggleRule={handleToggleTriageRule} />
        )}

        {activeTab === 'escalations' && (
          <SupportEscalationsTab incidents={incidents} />
        )}

        {activeTab === 'sla' && <SupportSlaTab policies={slaPolicies} />}

        {activeTab === 'teams' && (
          <SupportTeamsTab agents={agents} onToggleStatus={handleToggleAgentStatus} />
        )}

        {activeTab === 'knowledge' && <SupportKnowledgeTab macros={macros} />}

        {activeTab === 'copilot' && <SupportCopilotTab />}

        {activeTab === 'audit' && <SupportAuditTab logs={auditLogs} />}

        {/* Modals */}
        <SupportTicketDetailModal
          ticket={selectedTicket}
          agents={agents}
          macros={macros}
          onClose={() => setSelectedTicket(null)}
          onUpdateStatus={handleUpdateStatus}
          onAssignTicket={handleAssignTicket}
        />

        <NewTicketModal
          isOpen={isNewTicketOpen}
          onClose={() => setIsNewTicketOpen(false)}
          onSubmit={handleCreateTicket}
          isSubmitting={isMutating}
        />

        <DeclareIncidentModal
          isOpen={isDeclareIncidentOpen}
          onClose={() => setIsDeclareIncidentOpen(false)}
          onSubmit={handleDeclareIncident}
          isSubmitting={isMutating}
        />
      </div>
    </AdminConsoleLayout>
  );
};

export default SystemAdminSupportPage;

export const SystemSupportPage = SystemAdminSupportPage;
