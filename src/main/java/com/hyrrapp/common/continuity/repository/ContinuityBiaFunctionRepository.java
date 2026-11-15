package com.hyrrapp.common.continuity.repository;

import com.hyrrapp.common.continuity.entity.ContinuityBiaFunctionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContinuityBiaFunctionRepository extends JpaRepository<ContinuityBiaFunctionEntity, Long> {

    Optional<ContinuityBiaFunctionEntity> findByFunctionKey(String functionKey);

    List<ContinuityBiaFunctionEntity> findByTierOrderByFunctionKeyAsc(String tier);

    List<ContinuityBiaFunctionEntity> findAllByOrderByTierAscFunctionKeyAsc();
}
