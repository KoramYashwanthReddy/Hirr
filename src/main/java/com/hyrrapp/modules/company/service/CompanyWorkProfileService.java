package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.CompanyWorkProfileResponse;
import com.hyrrapp.modules.company.dto.UpdateMemberWorkProfileAdminRequest;
import com.hyrrapp.modules.company.dto.UpdateMyCompanyWorkProfileRequest;

import java.util.List;

public interface CompanyWorkProfileService {

    CompanyWorkProfileResponse getMyWorkProfile(Long companyId, User currentUser);

    CompanyWorkProfileResponse updateMyWorkProfile(Long companyId, UpdateMyCompanyWorkProfileRequest request, User currentUser);

    CompanyWorkProfileResponse getMemberWorkProfile(Long companyId, Long memberId, User currentUser);

    CompanyWorkProfileResponse updateMemberWorkProfileByAdmin(Long companyId, Long memberId, UpdateMemberWorkProfileAdminRequest request, User currentUser);

    List<CompanyWorkProfileResponse> getAllMyWorkProfiles(User currentUser);

    CompanyWorkProfileResponse getRecruiterDefaultWorkProfile(User currentUser);

    CompanyWorkProfileResponse getInterviewerDefaultWorkProfile(User currentUser);

    CompanyWorkProfileResponse getHiringManagerDefaultWorkProfile(User currentUser);
}
