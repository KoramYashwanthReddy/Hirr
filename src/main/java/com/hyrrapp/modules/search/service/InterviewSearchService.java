package com.hyrrapp.modules.search.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.search.criteria.InterviewSearchCriteria;

public interface InterviewSearchService {

    PageResponse<InterviewResponse> searchInterviews(InterviewSearchCriteria criteria, String userEmail);
}
