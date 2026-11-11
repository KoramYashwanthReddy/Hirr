package com.hyrrapp.modules.referral.privacy.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.referral.privacy.enums.ReferralLegalHoldScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReferralLegalHoldDto {

    private Long id;
    private String holdRef;
    private ReferralLegalHoldScope scope;
    private Long targetId;
    private String reason;
    private boolean active;
    private Long placedByUserId;
    private String placedByEmail;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime placedAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime releasedAt;

    private String releaseReason;
}

