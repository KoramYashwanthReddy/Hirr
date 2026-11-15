package com.hyrrapp.modules.support.conversation.dto;

import java.time.Instant;

public class SupportConversationDto {
    private Long id;
    private String conversationId;
    private String ticketReference;
    private String status;
    private String companyId;
    private int messageCount;
    private Instant lastMessageAt;
    private Instant createdAt;
    private Instant updatedAt;
    private Long version;

    public SupportConversationDto() {}

    public SupportConversationDto(Long id, String conversationId, String ticketReference, String status,
                                  String companyId, int messageCount, Instant lastMessageAt,
                                  Instant createdAt, Instant updatedAt, Long version) {
        this.id = id;
        this.conversationId = conversationId;
        this.ticketReference = ticketReference;
        this.status = status;
        this.companyId = companyId;
        this.messageCount = messageCount;
        this.lastMessageAt = lastMessageAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }

    public String getTicketReference() { return ticketReference; }
    public void setTicketReference(String ticketReference) { this.ticketReference = ticketReference; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }

    public int getMessageCount() { return messageCount; }
    public void setMessageCount(int messageCount) { this.messageCount = messageCount; }

    public Instant getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(Instant lastMessageAt) { this.lastMessageAt = lastMessageAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}

