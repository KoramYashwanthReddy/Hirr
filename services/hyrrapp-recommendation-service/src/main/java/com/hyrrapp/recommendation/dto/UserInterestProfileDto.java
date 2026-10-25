package com.hyrrapp.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.recommendation.enums.BehavioralIntent;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UserInterestProfileDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    private BehavioralIntent primaryIntent;
    private BehavioralIntent secondaryIntent;
    private Integer intentConfidence;
    private String intentExplanation;
    private List<String> topSkills;
    private List<String> topJobTitles;
    private List<String> topIndustries;
    private LocalDateTime lastCalculatedAt;
}
