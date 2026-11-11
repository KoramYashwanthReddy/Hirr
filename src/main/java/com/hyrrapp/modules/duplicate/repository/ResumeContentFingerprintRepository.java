package com.hyrrapp.modules.duplicate.repository;

import com.hyrrapp.modules.duplicate.entity.ResumeContentFingerprintEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ResumeContentFingerprintRepository extends JpaRepository<ResumeContentFingerprintEntity, Long> {

    Optional<ResumeContentFingerprintEntity> findByDocumentId(Long documentId);

    List<ResumeContentFingerprintEntity> findByNormalizedTextSha256(String normalizedTextSha256);

    List<ResumeContentFingerprintEntity> findByBinarySha256(String binarySha256);

    List<ResumeContentFingerprintEntity> findByCandidateId(Long candidateId);

    List<ResumeContentFingerprintEntity> findByNormalizedTextSha256AndCandidateIdNot(
            String normalizedTextSha256, Long candidateId);

    List<ResumeContentFingerprintEntity> findByBinarySha256AndCandidateIdNot(
            String binarySha256, Long candidateId);
}

