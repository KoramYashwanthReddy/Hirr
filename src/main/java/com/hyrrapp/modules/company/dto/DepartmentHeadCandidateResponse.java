package com.hyrrapp.modules.company.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DepartmentHeadCandidateResponse {

    private Long userId;
    private String name;
    private String email;
    private String role;
    private String title;
    private String avatar;
}
