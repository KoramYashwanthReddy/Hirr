package com.hyrrapp.modules.follow.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.follow.domain.ProfileIdentity;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProfileIdentityServiceImpl implements ProfileIdentityService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final FollowRepository followRepository;

    @Override
    @Transactional(readOnly = true)
    public ProfileIdentity resolveActorIdentity(UserPrincipal principal, Long actingAsCompanyId) {
        if (principal == null || principal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform follow actions");
        }

        if (actingAsCompanyId != null) {
            if (actingAsCompanyId <= 0) {
                throw new BadRequestException("Company ID must be a positive number: " + actingAsCompanyId);
            }

            Company company = companyRepository.findById(actingAsCompanyId)
                    .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + actingAsCompanyId));

            if (Boolean.TRUE.equals(company.getDeleted())) {
                throw new BadRequestException("Company profile is deleted and cannot perform follow actions");
            }

            Optional<CompanyMember> memberOpt = companyMemberRepository.findByUserIdAndCompanyId(principal.getId(), actingAsCompanyId);
            if (memberOpt.isEmpty()) {
                throw new AccessDeniedException("User " + principal.getId() + " is not a member of company " + actingAsCompanyId);
            }

            CompanyMember member = memberOpt.get();
            if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
                throw new AccessDeniedException("User membership in company " + actingAsCompanyId + " is not active");
            }

            CompanyRole role = member.getRole();
            if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN && role != CompanyRole.RECRUITER) {
                throw new AccessDeniedException("User role " + role + " does not permit acting on behalf of company " + actingAsCompanyId);
            }

            return ProfileIdentity.company(actingAsCompanyId);
        }

        // Resolving Personal Profile identity
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + principal.getId()));

        if (user.isDeleted() || !user.isActive()) {
            throw new BadRequestException("User account is inactive or deleted");
        }

        return ProfileIdentity.user(principal.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileIdentity validateTargetProfile(ProfileType targetType, Long targetId) {
        if (targetType == null) {
            throw new BadRequestException("Target profile type is required");
        }
        if (targetId == null || targetId <= 0) {
            throw new BadRequestException("Target profile ID must be a positive number: " + targetId);
        }

        if (targetType == ProfileType.USER) {
            User user = userRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Target user not found with id: " + targetId));
            if (user.isDeleted() || !user.isActive()) {
                throw new BadRequestException("Target user account is inactive or deleted");
            }
            return ProfileIdentity.user(targetId);
        } else if (targetType == ProfileType.COMPANY) {
            Company company = companyRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Target company not found with id: " + targetId));
            if (Boolean.TRUE.equals(company.getDeleted())) {
                throw new BadRequestException("Target company profile is not active");
            }
            return ProfileIdentity.company(targetId);
        } else {
            throw new BadRequestException("Unsupported profile type for follow action: " + targetType);
        }
    }

    @Override
    public void validateNotSelfFollow(ProfileIdentity actor, ProfileIdentity target) {
        if (actor != null && target != null
                && actor.getType() == target.getType()
                && actor.getId().equals(target.getId())) {
            throw new IllegalArgumentException("Users cannot follow themselves: " + actor.getType() + ":" + actor.getId() + " cannot follow itself");
        }
    }

    @Override
    public ProfileType toProfileType(TargetType targetType) {
        if (targetType == null) {
            throw new BadRequestException("TargetType must not be null");
        }
        try {
            return ProfileType.valueOf(targetType.name());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Target type " + targetType + " is not an eligible profile type for following");
        }
    }

    @Override
    public TargetType toTargetType(ProfileType profileType) {
        if (profileType == null) {
            throw new BadRequestException("ProfileType must not be null");
        }
        return TargetType.valueOf(profileType.name());
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileIdentity resolveCanonicalIdentity(ProfileType profileType, Long profileId) {
        return validateTargetProfile(profileType, profileId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isProfileEligible(ProfileType profileType, Long profileId) {
        if (profileType == null || profileId == null || profileId <= 0) {
            return false;
        }
        if (profileType == ProfileType.USER) {
            return userRepository.findById(profileId)
                    .map(u -> u.isActive() && !u.isDeleted())
                    .orElse(false);
        } else if (profileType == ProfileType.COMPANY) {
            return companyRepository.findById(profileId)
                    .map(c -> !Boolean.TRUE.equals(c.getDeleted()))
                    .orElse(false);
        }
        return false;
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileIdentity validateActorProfile(ProfileType actorType, Long actorId) {
        if (actorType == null) {
            throw new BadRequestException("Actor profile type is required");
        }
        if (actorId == null || actorId <= 0) {
            throw new BadRequestException("Actor profile ID must be a positive number: " + actorId);
        }

        if (actorType == ProfileType.USER) {
            User user = userRepository.findById(actorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Actor user not found with id: " + actorId));
            if (user.isDeleted() || !user.isActive()) {
                throw new BadRequestException("Actor user account is inactive or deleted");
            }
            return ProfileIdentity.user(actorId);
        } else if (actorType == ProfileType.COMPANY) {
            Company company = companyRepository.findById(actorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Actor company not found with id: " + actorId));
            if (Boolean.TRUE.equals(company.getDeleted())) {
                throw new BadRequestException("Actor company profile is not active");
            }
            return ProfileIdentity.company(actorId);
        } else {
            throw new BadRequestException("Unsupported profile type for actor: " + actorType);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void validateProfileListAccess(UserPrincipal viewerPrincipal, ProfileType profileType, Long profileId) {
        if (profileType == null) {
            throw new BadRequestException("Profile type is required");
        }
        if (profileId == null || profileId <= 0) {
            throw new BadRequestException("Profile ID must be a positive number: " + profileId);
        }

        if (profileType == ProfileType.USER) {
            User targetUser = userRepository.findById(profileId)
                    .orElseThrow(() -> new ResourceNotFoundException("Target user not found with id: " + profileId));
            if (targetUser.isDeleted() || !targetUser.isActive()) {
                throw new BadRequestException("Target user account is inactive or deleted");
            }

            Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(profileId);
            if (profileOpt.isPresent()) {
                UserProfile profile = profileOpt.get();
                if (Boolean.FALSE.equals(profile.getPublicVisibility())) {
                    boolean isOwner = viewerPrincipal != null && viewerPrincipal.getId() != null
                            && viewerPrincipal.getId().equals(profileId);
                    boolean isAdmin = viewerPrincipal != null && (viewerPrincipal.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN
                            || viewerPrincipal.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN);

                    if (!isOwner && !isAdmin) {
                        throw new AccessDeniedException("User profile is private: followers and following lists are restricted to the account owner");
                    }
                }
            }
        } else if (profileType == ProfileType.COMPANY) {
            Company company = companyRepository.findById(profileId)
                    .orElseThrow(() -> new ResourceNotFoundException("Target company not found with id: " + profileId));
            if (Boolean.TRUE.equals(company.getDeleted())) {
                throw new BadRequestException("Target company profile is not active");
            }
        } else {
            throw new BadRequestException("Unsupported profile type for relationship list access: " + profileType);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public FollowStatusResponse resolveViewerStatus(
            UserPrincipal viewerPrincipal, ProfileType targetType, Long targetId) {
        if (targetType == null || targetId == null) {
            return FollowStatusResponse.builder().isFollowing(false).build();
        }

        TargetType entityTargetType = toTargetType(targetType);
        long followerCount = followRepository.countByTargetTypeAndTargetId(entityTargetType, targetId);
        long followingCount = 0;
        boolean isFollowing = false;
        Long followerId = null;
        ProfileType followerType = null;

        if (viewerPrincipal != null && viewerPrincipal.getId() != null) {
            followerId = viewerPrincipal.getId();
            followerType = ProfileType.USER;
            isFollowing = followRepository.existsByFollowerTypeAndFollowerIdAndTargetTypeAndTargetId(
                    ProfileType.USER, followerId, entityTargetType, targetId);
            followingCount = followRepository.countByFollowerTypeAndFollowerId(ProfileType.USER, followerId);
        }

        return FollowStatusResponse.builder()
                .isFollowing(isFollowing)
                .followerCount(followerCount)
                .followingCount(followingCount)
                .targetType(entityTargetType)
                .targetId(targetId)
                .followerType(followerType)
                .followerId(followerId)
                .build();
    }
}
