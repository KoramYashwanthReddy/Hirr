package com.hyrrapp.modules.support.queue.dto;

import java.time.Instant;

public class QueueMembershipDto {
    private String membershipId;
    private String queueId;
    private Long userId;
    private String userEmail;
    private String userName;
    private String role;
    private boolean active;
    private Long assignedBy;
    private Instant createdAt;

    public QueueMembershipDto() {}

    public QueueMembershipDto(String membershipId, String queueId, Long userId, String userEmail,
                              String userName, String role, boolean active, Long assignedBy, Instant createdAt) {
        this.membershipId = membershipId;
        this.queueId = queueId;
        this.userId = userId;
        this.userEmail = userEmail;
        this.userName = userName;
        this.role = role;
        this.active = active;
        this.assignedBy = assignedBy;
        this.createdAt = createdAt;
    }

    public String getMembershipId() { return membershipId; }
    public void setMembershipId(String membershipId) { this.membershipId = membershipId; }

    public String getQueueId() { return queueId; }
    public void setQueueId(String queueId) { this.queueId = queueId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Long getAssignedBy() { return assignedBy; }
    public void setAssignedBy(Long assignedBy) { this.assignedBy = assignedBy; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

