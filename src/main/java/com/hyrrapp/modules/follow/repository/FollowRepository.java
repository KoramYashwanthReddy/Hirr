package com.hyrrapp.modules.follow.repository;

import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.entity.TargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FollowRepository extends JpaRepository<Follow, Long> {

    boolean existsByFollowerIdAndTargetTypeAndTargetId(Long followerId, TargetType targetType, Long targetId);

    Optional<Follow> findByFollowerIdAndTargetTypeAndTargetId(Long followerId, TargetType targetType, Long targetId);

    long countByTargetTypeAndTargetId(TargetType targetType, Long targetId);

    long countByFollowerId(Long followerId);

    long countByFollowerIdAndTargetType(Long followerId, TargetType targetType);

    List<Follow> findByTargetTypeAndTargetId(TargetType targetType, Long targetId);

    List<Follow> findByFollowerId(Long followerId);

    List<Follow> findByFollowerIdAndTargetType(Long followerId, TargetType targetType);

    void deleteByFollowerIdAndTargetTypeAndTargetId(Long followerId, TargetType targetType, Long targetId);
}
