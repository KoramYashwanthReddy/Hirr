package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserDocumentRepository extends JpaRepository<UserDocument, Long> {

    List<UserDocument> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<UserDocument> findByUserIdAndCategoryOrderByCreatedAtDesc(Long userId, String category);

    Optional<UserDocument> findByUserIdAndPrimaryTrue(Long userId);

    Optional<UserDocument> findByIdAndUserId(Long id, Long userId);

    List<UserDocument> findByUserIdAndActiveTrueOrderByCreatedAtDesc(Long userId);

    List<UserDocument> findByUserIdAndCategoryAndActiveTrueOrderByCreatedAtDesc(Long userId, String category);

    Optional<UserDocument> findByUserIdAndPrimaryTrueAndActiveTrue(Long userId);

    Optional<UserDocument> findByIdAndUserIdAndActiveTrue(Long id, Long userId);

    List<UserDocument> findByParentDocumentIdOrIdOrderByVersionAsc(Long parentDocumentId, Long id);

    boolean existsByUserIdAndPrimaryTrue(Long userId);

    long countByUserIdAndActiveTrueAndCategory(Long userId, String category);

    Optional<UserDocument> findByUserIdAndCategoryAndFileChecksumAndActiveTrue(Long userId, String category, String fileChecksum);

    Optional<UserDocument> findByUserIdAndFileChecksumAndActiveTrue(Long userId, String fileChecksum);

    List<UserDocument> findByFileChecksumAndActiveTrue(String fileChecksum);

    List<UserDocument> findByFileChecksum(String fileChecksum);

    void deleteByUserId(Long userId);
}
