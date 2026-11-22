-- Persist support ticket conversations and imported live-chat transcripts.
CREATE TABLE IF NOT EXISTS support_conversations (
    id BIGSERIAL PRIMARY KEY,
    conversation_id VARCHAR(100) NOT NULL,
    ticket_reference VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL,
    company_id VARCHAR(100),
    message_count INTEGER NOT NULL DEFAULT 0,
    last_message_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_support_conversation_public_id UNIQUE (conversation_id),
    CONSTRAINT uk_support_conversation_ticket UNIQUE (ticket_reference)
);
CREATE INDEX IF NOT EXISTS idx_support_conversation_company_updated
    ON support_conversations(company_id, updated_at);

CREATE TABLE IF NOT EXISTS support_messages (
    id BIGSERIAL PRIMARY KEY,
    message_id VARCHAR(80) NOT NULL,
    conversation_id BIGINT NOT NULL,
    ticket_reference VARCHAR(40) NOT NULL,
    sender_user_id BIGINT,
    sender_email VARCHAR(255),
    sender_name VARCHAR(200),
    sender_role VARCHAR(80),
    sender_type VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    visibility VARCHAR(20) NOT NULL,
    company_id VARCHAR(100),
    is_edited BOOLEAN NOT NULL DEFAULT FALSE,
    edited_at TIMESTAMP WITH TIME ZONE,
    client_idempotency_key VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_support_message_public_id UNIQUE (message_id),
    CONSTRAINT uk_support_message_idempotency UNIQUE (conversation_id, client_idempotency_key),
    CONSTRAINT fk_support_message_conversation FOREIGN KEY (conversation_id)
        REFERENCES support_conversations(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_support_message_conversation_created
    ON support_messages(conversation_id, created_at, id);
