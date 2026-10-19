package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Company discovery recommendation DTO.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CompanyRecommendationDto extends BaseRecommendationDto {

    private Long companyId;
    private String name;
    private String logoUrl;
    private String industry;
    private String location;
    private String description;
    private Long openRolesCount;
    private Boolean isFollowing;
    private Long followerCount;
}
