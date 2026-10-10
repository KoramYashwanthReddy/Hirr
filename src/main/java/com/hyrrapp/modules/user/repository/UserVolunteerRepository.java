package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserVolunteer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserVolunteerRepository extends JpaRepository<UserVolunteer, Long> {
    List<UserVolunteer> findByUserIdOrderByIdDesc(Long userId);
}
