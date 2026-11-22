-- Durable agent state; existing catalog profiles are intentionally not copied as live presence.
CREATE TABLE IF NOT EXISTS support_agent_availabilities (
    agent_user_id BIGINT PRIMARY KEY,
    display_name VARCHAR(200) NOT NULL,
    email VARCHAR(255) NOT NULL,
    role VARCHAR(80) NOT NULL,
    company_scope VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    status_reason VARCHAR(500),
    max_capacity INTEGER NOT NULL,
    last_updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_by_user_id BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_agent_availability_status CHECK (status IN ('AVAILABLE', 'BUSY', 'AWAY', 'OFFLINE')),
    CONSTRAINT chk_agent_availability_capacity CHECK (max_capacity BETWEEN 1 AND 50)
);
CREATE INDEX IF NOT EXISTS idx_agent_availability_company_status
    ON support_agent_availabilities(company_scope, status);

CREATE TABLE IF NOT EXISTS support_agent_availability_history (
    id BIGSERIAL PRIMARY KEY,
    agent_user_id BIGINT NOT NULL,
    previous_status VARCHAR(20),
    new_status VARCHAR(20) NOT NULL,
    reason VARCHAR(500),
    actor_user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_agent_availability_history_agent_created
    ON support_agent_availability_history(agent_user_id, created_at, id);
