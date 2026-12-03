import { useState, useEffect, useMemo, useCallback } from 'react';
import {
  SupportTicket, SupportKpis, SlaPolicy, TriageRule, MajorIncident, SupportAgent,
  KnowledgeMacro, SupportAuditRecord, SupportTabId, TicketPriority, TicketStatus, SupportTier,
} from '../types/system-admin-support.types';
import { useSystemAdminSupportActions } from './useSystemAdminSupportActions';

export interface FeedbackState { type: 'success' | 'error'; message: string; }

export const useSystemAdminSupport = (initialTab: SupportTabId = 'command-center') => {
  const [activeTab, setActiveTab] = useState<SupportTabId>(initialTab);
  const [kpis, setKpis] = useState<SupportKpis | null>(null);
  const [tickets, setTickets] = useState<SupportTicket[]>([]);
  const [slaPolicies, setSlaPolicies] = useState<SlaPolicy[]>([]);
  const [triageRules, setTriageRules] = useState<TriageRule[]>([]);
  const [incidents, setIncidents] = useState<MajorIncident[]>([]);
  const [agents, setAgents] = useState<SupportAgent[]>([]);
  const [macros, setMacros] = useState<KnowledgeMacro[]>([]);
  const [auditLogs, setAuditLogs] = useState<SupportAuditRecord[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isMutating, setIsMutating] = useState(false);
  const [feedback, setFeedback] = useState<FeedbackState | null>(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [priorityFilter, setPriorityFilter] = useState<TicketPriority | 'ALL'>('ALL');
  const [statusFilter, setStatusFilter] = useState<TicketStatus | 'ALL'>('ALL');
  const [tierFilter, setTierFilter] = useState<SupportTier | 'ALL'>('ALL');
  const [selectedTicket, setSelectedTicket] = useState<SupportTicket | null>(null);
  const [isNewTicketOpen, setIsNewTicketOpen] = useState(false);
  const [isDeclareIncidentOpen, setIsDeclareIncidentOpen] = useState(false);

  const showFeedback = useCallback((type: FeedbackState['type'], message: string) => {
    setFeedback({ type, message }); window.setTimeout(() => setFeedback(null), 5000);
  }, []);
  const actions = useSystemAdminSupportActions({
    showFeedback, setIsLoading, setIsMutating, setKpis, setTickets, setSlaPolicies,
    setTriageRules, setIncidents, setAgents, setMacros, setAuditLogs, selectedTicket,
    setSelectedTicket, setIsNewTicketOpen, setIsDeclareIncidentOpen,
  });

  useEffect(() => { void actions.loadAllData(); }, [actions.loadAllData]);

  const filteredTickets = useMemo(() => tickets.filter(t => {
    const q = searchQuery.toLowerCase();
    return (!q || [t.referenceNumber, t.subject, t.customerName, t.companyName]
      .some(value => value.toLowerCase().includes(q)))
      && (priorityFilter === 'ALL' || t.priority === priorityFilter)
      && (statusFilter === 'ALL' || t.status === statusFilter)
      && (tierFilter === 'ALL' || t.tier === tierFilter);
  }), [tickets, searchQuery, priorityFilter, statusFilter, tierFilter]);

  return {
    activeTab, setActiveTab, kpis, tickets: filteredTickets, rawTickets: tickets, slaPolicies,
    triageRules, incidents, agents, macros, auditLogs, isLoading, isMutating, feedback,
    searchQuery, setSearchQuery, priorityFilter, setPriorityFilter, statusFilter, setStatusFilter,
    tierFilter, setTierFilter, selectedTicket, setSelectedTicket, isNewTicketOpen,
    setIsNewTicketOpen, isDeclareIncidentOpen, setIsDeclareIncidentOpen,
    handleCreateTicket: actions.handleCreateTicket, handleUpdateStatus: actions.handleUpdateStatus,
    handleAssignTicket: actions.handleAssignTicket, handleDeclareIncident: actions.handleDeclareIncident,
    handleToggleTriageRule: actions.handleToggleTriageRule,
    handleToggleAgentStatus: actions.handleToggleAgentStatus, refreshData: actions.loadAllData,
  };
};

