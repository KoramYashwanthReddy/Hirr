package com.hyrrapp.modules.recruitment.talentpool.repository;

import com.hyrrapp.modules.recruitment.talentpool.entity.TalentPoolMemberTag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TalentPoolMemberTagRepository extends JpaRepository<TalentPoolMemberTag, Long> {

    List<TalentPoolMemberTag> findByPoolMemberId(Long poolMemberId);

    List<TalentPoolMemberTag> findByCompanyIdAndTagNameIgnoreCase(Long companyId, String tagName);

    Optional<TalentPoolMemberTag> findByPoolMemberIdAndTagNameIgnoreCase(Long poolMemberId, String tagName);

    void deleteByPoolMemberIdAndTagNameIgnoreCase(Long poolMemberId, String tagName);
}

