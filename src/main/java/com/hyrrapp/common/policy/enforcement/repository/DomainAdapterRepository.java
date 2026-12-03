package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.DomainAdapterEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DomainAdapterRepository extends JpaRepository<DomainAdapterEntity, String> {
    Optional<DomainAdapterEntity> findByDomainIdAndAdapterVersion(String domainId, String adapterVersion);
    List<DomainAdapterEntity> findByDomainIdOrderByUpdatedAtDesc(String domainId);
    List<DomainAdapterEntity> findAllByOrderByDomainIdAsc();
}
