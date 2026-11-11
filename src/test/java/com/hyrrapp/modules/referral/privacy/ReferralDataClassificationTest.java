package com.hyrrapp.modules.referral.privacy;

import com.hyrrapp.common.event.catalog.DataSensitivity;
import com.hyrrapp.modules.referral.privacy.classification.ReferralDataClassification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Referral Data Classification & Sensitive Inventory Test")
class ReferralDataClassificationTest {

    @Test
    @DisplayName("Catalog contains all 6 authoritative referral data classification categories")
    void shouldContainAllDataClassificationCategories() {
        List<ReferralDataClassification> categories = ReferralDataClassification.getAllCategories();
        assertThat(categories).hasSize(6);

        assertThat(ReferralDataClassification.valueOf("CANDIDATE_SUBMISSION_PII"))
                .satisfies(c -> {
                    assertThat(c.getSensitivity()).isEqualTo(DataSensitivity.RESTRICTED_PII);
                    assertThat(c.getStorageLocation()).contains("referral_submissions");
                    assertThat(c.getDeletionBehavior()).contains("pseudonymization");
                    assertThat(c.getFinancialAuditConstraints()).isNotEmpty();
                });

        assertThat(ReferralDataClassification.valueOf("FINANCIAL_LEDGER_TRANSACTIONS"))
                .satisfies(c -> {
                    assertThat(c.getSensitivity()).isEqualTo(DataSensitivity.CONFIDENTIAL);
                    assertThat(c.getStorageLocation()).contains("hirr_credit_ledger_transactions");
                    assertThat(c.getDeletionBehavior()).contains("NEVER deleted");
                    assertThat(c.getFinancialAuditConstraints()).contains("immutability");
                });

        assertThat(ReferralDataClassification.valueOf("VERIFICATION_EVIDENCE"))
                .satisfies(c -> {
                    assertThat(c.getSensitivity()).isEqualTo(DataSensitivity.RESTRICTED_PII);
                    assertThat(c.getDeletionBehavior()).contains("Physical file deletion");
                });
    }
}

