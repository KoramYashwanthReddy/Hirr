package com.hyrrapp.modules.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationPipelineResponse {

    @Builder.Default
    private List<JobApplicationResponse> applied = new ArrayList<>();

    @Builder.Default
    private List<JobApplicationResponse> screening = new ArrayList<>();

    @Builder.Default
    private List<JobApplicationResponse> interview = new ArrayList<>();

    @Builder.Default
    private List<JobApplicationResponse> offer = new ArrayList<>();

    @Builder.Default
    private List<JobApplicationResponse> rejected = new ArrayList<>();

    @Builder.Default
    private List<JobApplicationResponse> withdrawn = new ArrayList<>();
}
