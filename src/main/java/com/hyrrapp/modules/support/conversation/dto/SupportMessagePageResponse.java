package com.hyrrapp.modules.support.conversation.dto;

import java.util.List;

public class SupportMessagePageResponse {
    private String conversationId;
    private String ticketReference;
    private List<SupportMessageDto> messages;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
    private boolean hasNext;
    private boolean hasPrevious;

    public SupportMessagePageResponse() {}

    public SupportMessagePageResponse(String conversationId, String ticketReference,
                                      List<SupportMessageDto> messages, int page, int size,
                                      long totalElements, int totalPages, boolean hasNext, boolean hasPrevious) {
        this.conversationId = conversationId;
        this.ticketReference = ticketReference;
        this.messages = messages;
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
        this.totalPages = totalPages;
        this.hasNext = hasNext;
        this.hasPrevious = hasPrevious;
    }

    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }

    public String getTicketReference() { return ticketReference; }
    public void setTicketReference(String ticketReference) { this.ticketReference = ticketReference; }

    public List<SupportMessageDto> getMessages() { return messages; }
    public void setMessages(List<SupportMessageDto> messages) { this.messages = messages; }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }

    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }

    public long getTotalElements() { return totalElements; }
    public void setTotalElements(long totalElements) { this.totalElements = totalElements; }

    public int getTotalPages() { return totalPages; }
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }

    public boolean isHasNext() { return hasNext; }
    public void setHasNext(boolean hasNext) { this.hasNext = hasNext; }

    public boolean isHasPrevious() { return hasPrevious; }
    public void setHasPrevious(boolean hasPrevious) { this.hasPrevious = hasPrevious; }
}

