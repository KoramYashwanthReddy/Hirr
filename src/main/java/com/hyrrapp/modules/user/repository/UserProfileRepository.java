package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {

    @Query("SELECT u FROM UserProfile u WHERE u.user.id = :userId")
    Optional<UserProfile> findByUserId(@Param("userId") Long userId);

    @Query("SELECT u FROM UserProfile u WHERE u.user.id IN :userIds")
    List<UserProfile> findByUserIdIn(@Param("userIds") Collection<Long> userIds);

    @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END FROM UserProfile u WHERE u.user.id = :userId")
    boolean existsByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM UserProfile u WHERE u.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
