package com.hyrrapp.modules.support.queue.dto;

public class QueueSummaryDto {
    private String queueId;
    private String name;
    private String scopeType;
    private String companyId;
    private boolean enabled;
    private boolean isDefault;
    private int memberCount;
    private int activeTicketCount;

    public QueueSummaryDto() {}

    public QueueSummaryDto(String queueId, String name, String scopeType, String companyId,
                           boolean enabled, boolean isDefault, int memberCount, int activeTicketCount) {
        this.queueId = queueId;
        this.name = name;
        this.scopeType = scopeType;
        this.companyId = companyId;
        this.enabled = enabled;
        this.isDefault = isDefault;
        this.memberCount = memberCount;
        this.activeTicketCount = activeTicketCount;
    }

    public String getQueueId() { return queueId; }
    public void setQueueId(String queueId) { this.queueId = queueId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }

    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public boolean isDefault() { return isDefault; }
    public void setDefault(boolean aDefault) { isDefault = aDefault; }

    public int getMemberCount() { return memberCount; }
    public void setMemberCount(int memberCount) { this.memberCount = memberCount; }

    public int getActiveTicketCount() { return activeTicketCount; }
    public void setActiveTicketCount(int activeTicketCount) { this.activeTicketCount = activeTicketCount; }
}

