package com.hyrrapp.modules.support.trustsafety.appeals.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TrustSafetyAppealService {

    AppealResponse submitAppeal(SubmitAppealRequest request, UserPrincipal principal);

    Page<UserVisibleAppealResponse> getMyAppeals(UserPrincipal principal, Pageable pageable);

    AppealResponse getAppealById(Long appealId, UserPrincipal principal);

    UserVisibleAppealResponse getMyAppealDetail(Long appealId, UserPrincipal principal);

    AppealResponse withdrawAppeal(Long appealId, WithdrawAppealRequest request, UserPrincipal principal);

    AppealResponse respondToInformationRequest(Long appealId, RespondAdditionalAppealInfoRequest request, UserPrincipal principal);
}

