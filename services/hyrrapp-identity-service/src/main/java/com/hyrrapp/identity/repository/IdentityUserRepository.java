package com.hyrrapp.identity.repository;

import com.hyrrapp.identity.entity.IdentityUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IdentityUserRepository extends JpaRepository<IdentityUser, Long> {

    Optional<IdentityUser> findByEmail(String email);

    boolean existsByEmail(String email);
}
