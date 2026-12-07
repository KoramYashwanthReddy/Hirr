package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillingOwnershipCanonicalIdentityTest {
    @Mock UserRepository users;
    @Mock CompanyMemberRepository members;
    @Mock BillingAccountRepository accounts;
    @Mock SubscriptionRepository subscriptions;
    @Mock InvoiceRepository invoices;
    @Mock BillingAuditLogRepository audits;
    @InjectMocks BillingOwnershipGuard guard;

    @Test
    void missingCanonicalUserCannotBecomePlatformAdminFromCompanyAuthority() {
        var auth = authentication("member@example.test", "ROLE_COMPANY_ADMIN");
        when(users.findByEmail("member@example.test")).thenReturn(Optional.empty());

        assertThrows(TenantAccessViolationException.class, () -> guard.assertPlatformAdmin(auth));
        verifyNoInteractions(members, accounts, subscriptions, invoices);
    }

    @Test
    void companyAuthorityDoesNotChangePersistedGlobalRole() {
        var auth = authentication("member@example.test", "ROLE_COMPANY_ADMIN");
        var user = User.builder().id(12L).email("member@example.test").role(Role.USER).build();
        when(users.findByEmail("member@example.test")).thenReturn(Optional.of(user));

        assertSame(user, guard.resolvePrincipal(auth));
        assertThrows(TenantAccessViolationException.class, () -> guard.assertPlatformAdmin(auth));
    }

    @Test
    void inactiveCanonicalAdministratorCannotUseBillingAdminPrivileges() {
        var auth = authentication("admin@example.test", "ROLE_SUPER_ADMIN");
        var user = User.builder().id(1L).email("admin@example.test")
                .role(Role.SUPER_ADMIN).active(false).build();
        when(users.findByEmail("admin@example.test")).thenReturn(Optional.of(user));

        assertThrows(TenantAccessViolationException.class, () -> guard.assertSuperAdmin(auth));
    }

    private UsernamePasswordAuthenticationToken authentication(String email, String role) {
        return new UsernamePasswordAuthenticationToken(email, "ignored",
                List.of(new SimpleGrantedAuthority(role)));
    }
}
