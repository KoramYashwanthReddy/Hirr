package com.hyrrapp.modules.support.experience.repository;

import com.hyrrapp.modules.support.experience.entity.RepeatContactCorrectionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RepeatContactCorrectionRepository extends JpaRepository<RepeatContactCorrectionEntity, Long> {
    List<RepeatContactCorrectionEntity> findByRepeatContact_RepeatIdOrderByCorrectedAtDesc(String repeatId);
}

