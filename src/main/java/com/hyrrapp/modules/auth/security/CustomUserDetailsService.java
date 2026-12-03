package com.hyrrapp.modules.auth.security;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.support.identity.entity.SupportRoleAssignmentEntity;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAssignmentRepository;
import com.hyrrapp.common.iam.entity.UserSecurityProfileEntity;
import com.hyrrapp.common.iam.repository.UserSecurityProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserSecurityProfileRepository userSecurityProfileRepository;

    @Autowired(required = false)
    private SupportRoleAssignmentRepository supportRoleAssignmentRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        if (identifier == null || identifier.isBlank()) {
            throw new UsernameNotFoundException("Identifier cannot be empty");
        }
        String trimmed = identifier.trim();
        User user = userRepository.findByEmail(trimmed.toLowerCase(java.util.Locale.ROOT))
                .or(() -> userRepository.findByNameIgnoreCase(trimmed))
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email or identifier: " + trimmed));

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        List<SupportRoleAssignmentEntity> supportRoles = (supportRoleAssignmentRepository != null)
                ? supportRoleAssignmentRepository.findActiveAssignmentsForUser(user.getId())
                : Collections.emptyList();

        boolean securityProfileNonLocked = userSecurityProfileRepository.findByUserId(user.getId())
                .map(profile -> !profile.isLocked())
                .orElse(true);
        return UserPrincipal.create(user, memberships, supportRoles, securityProfileNonLocked);
    }

}
