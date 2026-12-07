package com.hyrrapp.modules.referral.compensation;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.referral.compensation.controller.ReferralRewardCompensationController;
import com.hyrrapp.modules.referral.credits.controller.HirrCreditRedemptionRecoveryAndReconciliationController;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ReferralFinancialRoleContractTest {

    private static final Pattern ROLE_LITERAL = Pattern.compile("'([A-Z][A-Z0-9_]*)'");

    @Test
    void financialControllerRoleExpressionsUseIssuableRoles() {
        Set<String> validRoles = new TreeSet<>();
        Arrays.stream(Role.values()).map(Enum::name).forEach(validRoles::add);
        Arrays.stream(CompanyRole.values()).map(Enum::name).forEach(validRoles::add);

        for (Class<?> controller : List.of(
                ReferralRewardCompensationController.class,
                HirrCreditRedemptionRecoveryAndReconciliationController.class)) {
            for (Method method : controller.getDeclaredMethods()) {
                PreAuthorize guard = method.getAnnotation(PreAuthorize.class);
                if (guard == null) continue;
                var matcher = ROLE_LITERAL.matcher(guard.value());
                while (matcher.find()) {
                    String role = matcher.group(1);
                    assertTrue(validRoles.contains(role),
                            () -> controller.getSimpleName() + "." + method.getName()
                                    + " references a role no principal can receive: " + role);
                }
            }
        }
    }

}
