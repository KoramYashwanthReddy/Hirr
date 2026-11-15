package com.hyrrapp.modules.support.queue.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class AddQueueMemberRequest {
    @NotNull(message = "User ID is required")
    private Long userId;

    private String userEmail;

    private String userName;

    @Size(max = 64, message = "Role must not exceed 64 characters")
    private String role;

    public AddQueueMemberRequest() {}

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
}

