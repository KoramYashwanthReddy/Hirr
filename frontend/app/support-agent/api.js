// Support Agent Shared API Client
export {
    fetchAgentInbox,
    fetchAgentInboxCounts,
    fetchAgentTicketDetail,
    fetchTicketMessages,
    postTicketMessage,
    fetchInternalNotes,
    createInternalNote,
    fetchTicketAttachments,
    uploadTicketAttachment,
    fetchSavedReplies,
    fetchMyAvailability,
    updateMyAvailability,
    transitionTicketStatus,
    fetchAvailableTransitions,
    updateTicketClassification,
    manualRerouteTicket,
    fetchTicketRoutingHistory,
    fetchTicketAttachmentsEvidence,
    fetchQueues,
    agentApi
} from './dashboard.api.js';

export * from './dashboard.api.js';
