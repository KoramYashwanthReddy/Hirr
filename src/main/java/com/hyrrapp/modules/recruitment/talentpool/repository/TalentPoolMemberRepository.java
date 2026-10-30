package com.hyrrapp.modules.recruitment.talentpool.repository;

import com.hyrrapp.modules.recruitment.talentpool.entity.MemberStatus;
import com.hyrrapp.modules.recruitment.talentpool.entity.TalentPoolMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TalentPoolMemberRepository extends JpaRepository<TalentPoolMember, Long> {

    List<TalentPoolMember> findByPoolIdAndStatusOrderByAddedAtDesc(Long poolId, MemberStatus status);

    long countByPoolIdAndStatus(Long poolId, MemberStatus status);

    Optional<TalentPoolMember> findByPoolIdAndCandidateUserIdAndStatus(Long poolId, Long candidateUserId, MemberStatus status);

    List<TalentPoolMember> findByCompanyIdAndCandidateUserIdAndStatus(Long companyId, Long candidateUserId, MemberStatus status);

    Optional<TalentPoolMember> findByIdAndCompanyId(Long id, Long companyId);
}

