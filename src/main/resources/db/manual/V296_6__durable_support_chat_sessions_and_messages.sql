-- Additive durable live chat state; safe to run more than once.
CREATE TABLE IF NOT EXISTS support_chat_sessions (
    id BIGSERIAL PRIMARY KEY,
    session_id VARCHAR(40) NOT NULL,
    customer_user_id BIGINT NOT NULL,
    customer_email VARCHAR(255) NOT NULL,
    customer_name VARCHAR(200),
    company_id VARCHAR(100),
    assigned_agent_id BIGINT,
    assigned_agent_email VARCHAR(255),
    assigned_agent_name VARCHAR(200),
    queue_id VARCHAR(100) NOT NULL,
    queue_name VARCHAR(200),
    status VARCHAR(40) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    initial_message TEXT NOT NULL,
    message_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE,
    last_activity_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ended_at TIMESTAMP WITH TIME ZONE,
    end_reason VARCHAR(100),
    converted_ticket_reference VARCHAR(80),
    converted_at TIMESTAMP WITH TIME ZONE,
    client_idempotency_key VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_chat_session_public_id UNIQUE (session_id),
    CONSTRAINT uk_chat_session_customer_idempotency UNIQUE (customer_user_id, client_idempotency_key)
);
CREATE INDEX IF NOT EXISTS idx_chat_session_customer_created ON support_chat_sessions(customer_user_id, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_chat_session_queue_status_created ON support_chat_sessions(queue_id, status, created_at, id);
CREATE INDEX IF NOT EXISTS idx_chat_session_agent_status_activity ON support_chat_sessions(assigned_agent_id, status, last_activity_at DESC);

CREATE TABLE IF NOT EXISTS support_chat_messages (
    id BIGSERIAL PRIMARY KEY,
    message_id VARCHAR(80) NOT NULL,
    chat_session_id BIGINT NOT NULL,
    sender_user_id BIGINT,
    sender_email VARCHAR(255),
    sender_name VARCHAR(200),
    sender_role VARCHAR(80),
    sender_type VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    delivery_status VARCHAR(20) NOT NULL,
    client_idempotency_key VARCHAR(128),
    sent_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_chat_message_public_id UNIQUE (message_id),
    CONSTRAINT uk_chat_message_idempotency UNIQUE (chat_session_id, client_idempotency_key),
    CONSTRAINT fk_chat_message_session FOREIGN KEY (chat_session_id) REFERENCES support_chat_sessions(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_chat_message_session_sent ON support_chat_messages(chat_session_id, sent_at, id);
