package com.hyrrapp.modules.follow.repository;

import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.entity.Block;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BlockRepository extends JpaRepository<Block, Long> {

    boolean existsByBlockerTypeAndBlockerIdAndBlockedTypeAndBlockedId(
            ProfileType blockerType, Long blockerId, ProfileType blockedType, Long blockedId);

    Optional<Block> findByBlockerTypeAndBlockerIdAndBlockedTypeAndBlockedId(
            ProfileType blockerType, Long blockerId, ProfileType blockedType, Long blockedId);

    void deleteByBlockerTypeAndBlockerIdAndBlockedTypeAndBlockedId(
            ProfileType blockerType, Long blockerId, ProfileType blockedType, Long blockedId);

    Page<Block> findByBlockerTypeAndBlockerId(ProfileType blockerType, Long blockerId, Pageable pageable);

    List<Block> findByBlockerTypeAndBlockerId(ProfileType blockerType, Long blockerId);

    /**
     * Checks if any block exists between entity A and entity B in either direction.
     */
    @Query("SELECT CASE WHEN COUNT(b) > 0 THEN true ELSE false END FROM Block b WHERE " +
           "(b.blockerType = :typeA AND b.blockerId = :idA AND b.blockedType = :typeB AND b.blockedId = :idB) OR " +
           "(b.blockerType = :typeB AND b.blockerId = :idB AND b.blockedType = :typeA AND b.blockedId = :idA)")
    boolean isBlockedBidirectional(
            @Param("typeA") ProfileType typeA, @Param("idA") Long idA,
            @Param("typeB") ProfileType typeB, @Param("idB") Long idB);

    /**
     * Finds IDs of users blocked by or who blocked a given user.
     */
    @Query("SELECT b.blockedId FROM Block b WHERE b.blockerType = :type AND b.blockerId = :id AND b.blockedType = :targetType")
    List<Long> findBlockedTargetIds(
            @Param("type") ProfileType type, @Param("id") Long id, @Param("targetType") ProfileType targetType);

    @Query("SELECT b.blockerId FROM Block b WHERE b.blockedType = :type AND b.blockedId = :id AND b.blockerType = :actorType")
    List<Long> findBlockerActorIds(
            @Param("type") ProfileType type, @Param("id") Long id, @Param("actorType") ProfileType actorType);
}
