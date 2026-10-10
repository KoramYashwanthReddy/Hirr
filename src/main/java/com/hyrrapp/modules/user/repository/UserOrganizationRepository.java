package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserOrganization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserOrganizationRepository extends JpaRepository<UserOrganization, Long> {
    List<UserOrganization> findByUserIdOrderByIdDesc(Long userId);
}
