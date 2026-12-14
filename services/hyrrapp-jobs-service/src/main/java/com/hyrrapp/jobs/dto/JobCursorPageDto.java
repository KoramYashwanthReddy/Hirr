package com.hyrrapp.jobs.dto;

import java.time.Instant;
import java.util.List;

public record JobCursorPageDto(
        List<JobPostingCardDto> items,
        Instant nextCursorCreatedAt,
        Long nextCursorId,
        boolean hasMore
) { }
