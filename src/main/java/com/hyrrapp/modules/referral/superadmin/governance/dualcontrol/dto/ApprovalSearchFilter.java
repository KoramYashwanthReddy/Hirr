package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto;

import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionScope;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * Filter criteria for searching and paginating approval requests.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApprovalSearchFilter {

    private PrivilegedActionType actionType;
    private ApprovalRequestStatus status;
    private PrivilegedActionScope scope;
    private Long companyId;
    private Long requesterUserId;
    private Long approverUserId;
    private String search;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime toDate;
}

