-- Keep ticket queue pages stable when multiple tickets share a creation timestamp.
CREATE INDEX IF NOT EXISTS idx_st_requester_created_id
    ON support_tickets(requester_user_id, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_st_company_status_created_id
    ON support_tickets(company_id, status, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_st_created_id
    ON support_tickets(created_at DESC, id DESC);
