-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V244.1
-- DOMAIN: SUPPORT_AGENT_WORKSPACE_AND_UNIFIED_TICKET_INBOX
-- MODULE: 31 - Support Agent Workspace & Unified Ticket Inbox
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- Operational indexes for agent inbox queries, sorting, and tenant filtering
CREATE INDEX IF NOT EXISTS idx_st_status_updated ON support_tickets (status, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_st_company_status ON support_tickets (company_id, status);
CREATE INDEX IF NOT EXISTS idx_st_priority_updated ON support_tickets (priority, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_st_updated_at ON support_tickets (updated_at DESC);

