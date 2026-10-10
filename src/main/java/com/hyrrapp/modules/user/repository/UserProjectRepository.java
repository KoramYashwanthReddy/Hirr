package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserProject;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserProjectRepository extends JpaRepository<UserProject, Long> {
    List<UserProject> findByUserIdOrderByIdDesc(Long userId);
}
