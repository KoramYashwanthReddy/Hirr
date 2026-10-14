package com.hyrrapp.modules.identity.repository;
import com.hyrrapp.modules.identity.entity.IdentityLoginState;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface IdentityLoginStateRepository extends JpaRepository<IdentityLoginState, Long> { Optional<IdentityLoginState> findByState(String state); }
