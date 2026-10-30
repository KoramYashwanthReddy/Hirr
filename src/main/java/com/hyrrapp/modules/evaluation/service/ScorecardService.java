package com.hyrrapp.modules.evaluation.service;

import com.hyrrapp.modules.evaluation.dto.ScorecardRequest;
import com.hyrrapp.modules.evaluation.dto.ScorecardResponse;
import com.hyrrapp.modules.evaluation.entity.Scorecard;
import com.hyrrapp.modules.evaluation.entity.ScorecardStatus;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;

import java.util.List;

public interface ScorecardService {

    ScorecardResponse createDraftScorecard(ScorecardRequest request, Long companyId, Long userId);

    ScorecardResponse updateDraftScorecard(Long scorecardId, ScorecardRequest request, Long companyId, Long userId);

    ScorecardResponse publishScorecard(Long scorecardId, Long companyId, Long userId);

    ScorecardResponse archiveScorecard(Long scorecardId, Long companyId, Long userId);

    ScorecardResponse getScorecardById(Long scorecardId, Long companyId);

    List<ScorecardResponse> listScorecards(Long companyId, ScorecardStatus status, InterviewRoundType roundType);

    Scorecard getApplicableScorecardForInterview(Interview interview);
}

