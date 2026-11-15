package com.hyrrapp.modules.support.conversation.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

public class SupportMessageDto {
    private Long id;
    private String messageId;
    private String conversationId;
    private String ticketReference;
    private Long senderUserId;
    private String senderEmail;
    private String senderName;
    private String senderRole;
    private String senderType; // CUSTOMER, AGENT, SYSTEM
    private String content;
    private String visibility; // always PUBLIC
    private String companyId;
    @JsonProperty("isEdited")
    private boolean isEdited;
    private Instant editedAt;
    private String clientIdempotencyKey;
    private Instant createdAt;
    private Instant updatedAt;
    private Long version;

    public SupportMessageDto() {}

    public SupportMessageDto(Long id, String messageId, String conversationId, String ticketReference,
                             Long senderUserId, String senderEmail, String senderName, String senderRole,
                             String senderType, String content, String visibility, String companyId,
                             boolean isEdited, Instant editedAt, String clientIdempotencyKey,
                             Instant createdAt, Instant updatedAt, Long version) {
        this.id = id;
        this.messageId = messageId;
        this.conversationId = conversationId;
        this.ticketReference = ticketReference;
        this.senderUserId = senderUserId;
        this.senderEmail = senderEmail;
        this.senderName = senderName;
        this.senderRole = senderRole;
        this.senderType = senderType;
        this.content = content;
        this.visibility = visibility;
        this.companyId = companyId;
        this.isEdited = isEdited;
        this.editedAt = editedAt;
        this.clientIdempotencyKey = clientIdempotencyKey;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getMessageId() { return messageId; }
    public void setMessageId(String messageId) { this.messageId = messageId; }

    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }

    public String getTicketReference() { return ticketReference; }
    public void setTicketReference(String ticketReference) { this.ticketReference = ticketReference; }

    public Long getSenderUserId() { return senderUserId; }
    public void setSenderUserId(Long senderUserId) { this.senderUserId = senderUserId; }

    public String getSenderEmail() { return senderEmail; }
    public void setSenderEmail(String senderEmail) { this.senderEmail = senderEmail; }

    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }

    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }

    public String getSenderType() { return senderType; }
    public void setSenderType(String senderType) { this.senderType = senderType; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getVisibility() { return visibility; }
    public void setVisibility(String visibility) { this.visibility = visibility; }

    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }

    @JsonProperty("isEdited")
    public boolean isEdited() { return isEdited; }
    public void setEdited(boolean edited) { isEdited = edited; }

    public Instant getEditedAt() { return editedAt; }
    public void setEditedAt(Instant editedAt) { this.editedAt = editedAt; }

    public String getClientIdempotencyKey() { return clientIdempotencyKey; }
    public void setClientIdempotencyKey(String clientIdempotencyKey) { this.clientIdempotencyKey = clientIdempotencyKey; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
