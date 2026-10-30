package com.hyrrapp.modules.recruitment.talentpool.dto;

import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TalentPoolDetailResponse {

    private TalentPoolResponse pool;
    private List<TalentPoolMemberResponse> members;
    private List<TalentPoolActivityLogResponse> recentActivity;
}

