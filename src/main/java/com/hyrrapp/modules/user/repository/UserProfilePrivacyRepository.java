package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserProfilePrivacy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserProfilePrivacyRepository extends JpaRepository<UserProfilePrivacy, Long> {

    @org.springframework.data.jpa.repository.Query("SELECT p FROM UserProfilePrivacy p WHERE p.user.id = :userId")
    Optional<UserProfilePrivacy> findByUserId(@org.springframework.data.repository.query.Param("userId") Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT p FROM UserProfilePrivacy p WHERE p.user.id IN :userIds")
    java.util.List<UserProfilePrivacy> findByUserIdIn(@org.springframework.data.repository.query.Param("userIds") java.util.Collection<Long> userIds);

    boolean existsByUserId(Long userId);

    void deleteByUserId(Long userId);
}
