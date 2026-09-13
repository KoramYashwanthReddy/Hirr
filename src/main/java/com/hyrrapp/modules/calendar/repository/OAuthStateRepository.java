package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.OAuthState;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface OAuthStateRepository extends JpaRepository<OAuthState, Long> {

    Optional<OAuthState> findByState(String state);

    void deleteByExpiresAtBefore(LocalDateTime now);
}
