package com.hyrrapp.modules.search.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.search.criteria.ApplicationSearchCriteria;

public interface ApplicationSearchService {

    PageResponse<JobApplicationResponse> searchApplications(ApplicationSearchCriteria criteria, String userEmail);
}
