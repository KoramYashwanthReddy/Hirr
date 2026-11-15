package com.hyrrapp.modules.auth.security;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.support.identity.entity.SupportRoleAssignmentEntity;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAssignmentRepository;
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

    @Autowired(required = false)
    private SupportRoleAssignmentRepository supportRoleAssignmentRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        if (identifier == null || identifier.isBlank()) {
            throw new UsernameNotFoundException("Identifier cannot be empty");
        }
        String trimmed = identifier.trim();
        User user = userRepository.findByEmail(trimmed.toLowerCase())
                .or(() -> resolveRoleOrAlias(trimmed))
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email or identifier: " + trimmed));

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        List<SupportRoleAssignmentEntity> supportRoles = (supportRoleAssignmentRepository != null)
                ? supportRoleAssignmentRepository.findActiveAssignmentsForUser(user.getId())
                : Collections.emptyList();

        return UserPrincipal.create(user, memberships, supportRoles);
    }

    private java.util.Optional<User> resolveRoleOrAlias(String input) {
        String normalized = input.toLowerCase().replaceAll("[\\s_-]+", "");
        if (normalized.equals("companyowner") || normalized.equals("owner")) {
            return userRepository.findFirstByRole(com.hyrrapp.modules.auth.entity.Role.COMPANY_OWNER);
        }
        if (normalized.equals("companyadmin")) {
            return userRepository.findFirstByRole(com.hyrrapp.modules.auth.entity.Role.COMPANY_ADMIN);
        }
        if (normalized.equals("superadmin") || normalized.equals("systemadmin")) {
            return userRepository.findFirstByRole(com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN);
        }
        if (normalized.equals("admin")) {
            return userRepository.findFirstByRole(com.hyrrapp.modules.auth.entity.Role.ADMIN);
        }
        if (normalized.equals("recruiter")) {
            return userRepository.findFirstByRole(com.hyrrapp.modules.auth.entity.Role.RECRUITER);
        }
        if (normalized.equals("hiringmanager")) {
            return userRepository.findFirstByRole(com.hyrrapp.modules.auth.entity.Role.HIRING_MANAGER);
        }
        if (normalized.equals("interviewer")) {
            return userRepository.findFirstByRole(com.hyrrapp.modules.auth.entity.Role.INTERVIEWER);
        }
        return userRepository.findByNameIgnoreCase(input);
    }
}
