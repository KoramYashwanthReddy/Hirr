import React from 'react';
import { useSystemAdminSupport } from '../../hooks/useSystemAdminSupport';
import { SupportTabId } from '../../types/system-admin-support.types';
import { SupportNavTabs } from './SupportNavTabs';
import { SupportHeader } from './SupportHeader';
import { SupportKpiCards } from './SupportKpiCards';
import { SupportCommandCenterTab } from './SupportCommandCenterTab';
import { SupportTicketDeskTab } from './SupportTicketDeskTab';
import { SupportTicketDetailModal } from './SupportTicketDetailModal';
import { SupportTriageTab } from './SupportTriageTab';
import { SupportEscalationsTab } from './SupportEscalationsTab';
import { SupportSlaTab } from './SupportSlaTab';
import { SupportTeamsTab } from './SupportTeamsTab';
import { SupportKnowledgeTab } from './SupportKnowledgeTab';
import { SupportCopilotTab } from './SupportCopilotTab';
import { SupportAuditTab } from './SupportAuditTab';
import { NewTicketModal } from './NewTicketModal';
import { DeclareIncidentModal } from './DeclareIncidentModal';

export interface SupportWorkspaceCoordinatorProps {
  initialTab?: SupportTabId;
}

export const SupportWorkspaceCoordinator: React.FC<SupportWorkspaceCoordinatorProps> = ({
  initialTab = 'command-center',
}) => {
  const {
    activeTab, setActiveTab, kpis, tickets, rawTickets, slaPolicies, triageRules,
    incidents, agents, macros, auditLogs, isLoading, isMutating, feedback,
    searchQuery, setSearchQuery, priorityFilter, setPriorityFilter, statusFilter, setStatusFilter,
    tierFilter, setTierFilter, selectedTicket, setSelectedTicket, isNewTicketOpen, setIsNewTicketOpen,
    isDeclareIncidentOpen, setIsDeclareIncidentOpen, handleCreateTicket, handleUpdateStatus,
    handleAssignTicket, handleDeclareIncident, handleToggleTriageRule, handleToggleAgentStatus, refreshData,
  } = useSystemAdminSupport(initialTab);

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 animate-in fade-in duration-150">
      {feedback && (
        <div
          role="status"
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

      <SupportNavTabs
        activeTab={activeTab}
        onTabChange={setActiveTab}
        openTicketsCount={tickets.filter((t) => t.status !== 'CLOSED' && t.status !== 'RESOLVED').length}
        criticalIncidentsCount={incidents.filter((i) => i.severity === 'P1_CRITICAL').length}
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

      {activeTab === 'triage' && <SupportTriageTab rules={triageRules} onToggleRule={handleToggleTriageRule} />}
      {activeTab === 'escalations' && <SupportEscalationsTab incidents={incidents} />}
      {activeTab === 'sla' && <SupportSlaTab policies={slaPolicies} />}
      {activeTab === 'teams' && <SupportTeamsTab agents={agents} onToggleStatus={handleToggleAgentStatus} />}
      {activeTab === 'knowledge' && <SupportKnowledgeTab macros={macros} />}
      {activeTab === 'copilot' && <SupportCopilotTab />}
      {activeTab === 'audit' && <SupportAuditTab logs={auditLogs} />}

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
  );
};
