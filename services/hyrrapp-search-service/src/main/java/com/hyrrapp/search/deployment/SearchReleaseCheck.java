package com.hyrrapp.search.deployment;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Individual pre-release or post-deployment gate check result (Module 50).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchReleaseCheck {

    private String name;
    private String category;
    private boolean mandatory;
    private boolean passed;
    private String status;
    private String message;
}

