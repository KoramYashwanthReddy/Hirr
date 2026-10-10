package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserPatent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserPatentRepository extends JpaRepository<UserPatent, Long> {
    List<UserPatent> findByUserIdOrderByIdDesc(Long userId);
}
