package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Professional network and peer recommendation DTO.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PeopleRecommendationDto extends BaseRecommendationDto {

    private Long userId;
    private String name;
    private String headline;
    private String avatarUrl;
    private String location;
    private String industry;

    @Builder.Default
    private List<String> sharedSkills = new ArrayList<>();

    private Long followerCount;
    private Boolean isFollowing;
    private String role;
    private String companyName;
}
