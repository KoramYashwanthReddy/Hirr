package com.hyrrapp.modules.recruitment.talentpool.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TalentPoolMemberResponse {

    private Long id;
    private Long poolId;
    private Long candidateUserId;
    private String candidateName;
    private String candidateHeadline;
    private String candidateLocation;
    private String email;
    private String phone;
    private boolean contactMasked;
    private boolean hasResume;
    private String resumeUrl;
    private String status;
    private String inclusionReason;
    private String source;
    private List<String> tags;
    private int notesCount;
    private Long addedByUserId;
    private String addedByName;
    private LocalDateTime addedAt;
}

