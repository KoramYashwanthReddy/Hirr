package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserPublication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserPublicationRepository extends JpaRepository<UserPublication, Long> {
    List<UserPublication> findByUserIdOrderByIdDesc(Long userId);
}
