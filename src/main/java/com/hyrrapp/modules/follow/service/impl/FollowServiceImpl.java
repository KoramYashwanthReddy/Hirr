package com.hyrrapp.modules.follow.service.impl;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.follow.dto.FollowCountsResponse;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.dto.FollowerUserResponse;
import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import com.hyrrapp.modules.follow.service.FollowService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class FollowServiceImpl implements FollowService {

    private final FollowRepository followRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public FollowStatusResponse follow(Long followerId, TargetType targetType, Long targetId) {
        if (followerId == null || targetType == null || targetId == null) {
            throw new IllegalArgumentException("followerId, targetType, and targetId must not be null");
        }

        // Prevent self-following
        if (targetType == TargetType.USER && followerId.equals(targetId)) {
            throw new IllegalArgumentException("Users cannot follow themselves");
        }

        boolean alreadyFollowing = followRepository.existsByFollowerIdAndTargetTypeAndTargetId(followerId, targetType, targetId);
        if (!alreadyFollowing) {
            Follow follow = Follow.builder()
                    .followerId(followerId)
                    .targetType(targetType)
                    .targetId(targetId)
                    .createdAt(LocalDateTime.now())
                    .build();
            followRepository.save(follow);
            log.info("User {} followed {} {}", followerId, targetType, targetId);

            // Send notification if following another user
            if (targetType == TargetType.USER) {
                try {
                    User follower = userRepository.findById(followerId).orElse(null);
                    String followerName = (follower != null && follower.getName() != null) ? follower.getName() : "A user";
                    notificationService.createNotification(CreateNotificationCommand.builder()
                            .userId(targetId)
                            .type(NotificationType.GENERAL)
                            .title("New Follower")
                            .message(followerName + " started following your profile on HirrApp.")
                            .relatedResourceType(RelatedResourceType.GENERAL)
                            .relatedResourceId(followerId)
                            .build());
                } catch (Exception e) {
                    log.warn("Failed to send follow notification to user {}: {}", targetId, e.getMessage());
                }
            }
        }

        return getFollowStatus(followerId, targetType, targetId);
    }

    @Override
    @Transactional
    public FollowStatusResponse unfollow(Long followerId, TargetType targetType, Long targetId) {
        if (followerId == null || targetType == null || targetId == null) {
            throw new IllegalArgumentException("followerId, targetType, and targetId must not be null");
        }

        Optional<Follow> existingFollow = followRepository.findByFollowerIdAndTargetTypeAndTargetId(followerId, targetType, targetId);
        existingFollow.ifPresent(follow -> {
            followRepository.delete(follow);
            log.info("User {} unfollowed {} {}", followerId, targetType, targetId);
        });

        return getFollowStatus(followerId, targetType, targetId);
    }

    @Override
    @Transactional
    public FollowStatusResponse toggleFollow(Long followerId, TargetType targetType, Long targetId) {
        boolean isFollowing = followRepository.existsByFollowerIdAndTargetTypeAndTargetId(followerId, targetType, targetId);
        if (isFollowing) {
            return unfollow(followerId, targetType, targetId);
        } else {
            return follow(followerId, targetType, targetId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public FollowStatusResponse getFollowStatus(Long followerId, TargetType targetType, Long targetId) {
        boolean isFollowing = followerId != null && followRepository.existsByFollowerIdAndTargetTypeAndTargetId(followerId, targetType, targetId);
        long followerCount = followRepository.countByTargetTypeAndTargetId(targetType, targetId);
        long followingCount = followerId != null ? followRepository.countByFollowerId(followerId) : 0;

        return FollowStatusResponse.builder()
                .isFollowing(isFollowing)
                .followerCount(followerCount)
                .followingCount(followingCount)
                .targetType(targetType)
                .targetId(targetId)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FollowerUserResponse> getFollowers(TargetType targetType, Long targetId) {
        List<Follow> follows = followRepository.findByTargetTypeAndTargetId(targetType, targetId);
        List<FollowerUserResponse> responseList = new ArrayList<>();

        for (Follow f : follows) {
            User follower = userRepository.findById(f.getFollowerId()).orElse(null);
            if (follower != null) {
                Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(follower.getId());
                String headline = profileOpt.map(UserProfile::getHeadline).orElse("HirrApp Member");
                String avatarUrl = profileOpt.map(UserProfile::getProfilePhotoUrl).orElse(null);
                String location = profileOpt.map(p -> formatLocation(p.getCity(), p.getState(), p.getCountry())).orElse("Global");

                responseList.add(FollowerUserResponse.builder()
                        .id(follower.getId())
                        .name(follower.getName() != null ? follower.getName() : follower.getFirstName() + " " + follower.getLastName())
                        .headline(headline)
                        .avatarUrl(avatarUrl)
                        .location(location)
                        .targetType(targetType)
                        .followedAt(f.getCreatedAt())
                        .build());
            }
        }
        return responseList;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FollowerUserResponse> getFollowing(Long followerId, TargetType targetType) {
        List<Follow> follows = targetType != null ?
                followRepository.findByFollowerIdAndTargetType(followerId, targetType) :
                followRepository.findByFollowerId(followerId);

        List<FollowerUserResponse> responseList = new ArrayList<>();
        for (Follow f : follows) {
            if (f.getTargetType() == TargetType.USER) {
                User targetUser = userRepository.findById(f.getTargetId()).orElse(null);
                if (targetUser != null) {
                    Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(targetUser.getId());
                    String headline = profileOpt.map(UserProfile::getHeadline).orElse("HirrApp Member");
                    String avatarUrl = profileOpt.map(UserProfile::getProfilePhotoUrl).orElse(null);
                    String location = profileOpt.map(p -> formatLocation(p.getCity(), p.getState(), p.getCountry())).orElse("Global");

                    responseList.add(FollowerUserResponse.builder()
                            .id(targetUser.getId())
                            .name(targetUser.getName() != null ? targetUser.getName() : targetUser.getFirstName() + " " + targetUser.getLastName())
                            .headline(headline)
                            .avatarUrl(avatarUrl)
                            .location(location)
                            .targetType(TargetType.USER)
                            .followedAt(f.getCreatedAt())
                            .build());
                }
            } else {
                responseList.add(FollowerUserResponse.builder()
                        .id(f.getTargetId())
                        .name(f.getTargetType() + " #" + f.getTargetId())
                        .headline(f.getTargetType().name() + " Entity")
                        .targetType(f.getTargetType())
                        .followedAt(f.getCreatedAt())
                        .build());
            }
        }
        return responseList;
    }

    @Override
    @Transactional(readOnly = true)
    public FollowCountsResponse getCounts(Long userId) {
        long followers = followRepository.countByTargetTypeAndTargetId(TargetType.USER, userId);
        long following = followRepository.countByFollowerId(userId);

        return FollowCountsResponse.builder()
                .userId(userId)
                .followerCount(followers)
                .followingCount(following)
                .build();
    }

    private String formatLocation(String city, String state, String country) {
        StringBuilder sb = new StringBuilder();
        if (city != null && !city.isBlank()) sb.append(city);
        if (state != null && !state.isBlank()) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(state);
        }
        if (country != null && !country.isBlank()) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(country);
        }
        return sb.isEmpty() ? "Global" : sb.toString();
    }
}
