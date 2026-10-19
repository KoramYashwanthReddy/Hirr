package com.hyrrapp.modules.user.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.privacy.ProfilePrivacyResponse;
import com.hyrrapp.modules.user.dto.privacy.UpdateProfilePrivacyRequest;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.entity.UserProfilePrivacy;

public interface ProfilePrivacyService {

    ProfilePrivacyResponse getPrivacySettings(String email);

    ProfilePrivacyResponse getPrivacySettingsByUserId(Long userId);

    ProfilePrivacyResponse updatePrivacySettings(String email, UpdateProfilePrivacyRequest request);

    UserProfilePrivacy getOrCreatePrivacy(User user);

    boolean canViewProfile(User targetUser, UserPrincipal viewerPrincipal);

    FullProfileResponse filterProfileResponse(FullProfileResponse rawResponse, User targetUser, UserPrincipal viewerPrincipal);
}
