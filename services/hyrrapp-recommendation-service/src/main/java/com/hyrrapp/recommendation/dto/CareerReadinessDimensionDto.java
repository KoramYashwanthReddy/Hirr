package com.hyrrapp.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CareerReadinessDimensionDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String dimensionName;
    private Double score;
    private Double maxScore;
    private String description;
}
