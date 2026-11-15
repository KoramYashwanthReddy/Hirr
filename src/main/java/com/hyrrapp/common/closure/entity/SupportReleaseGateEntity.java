package com.hyrrapp.common.closure.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_release_gates")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportReleaseGateEntity {

    @Id
    @Column(name = "gate_id", length = 64)
    private String gateId;

    @Column(name = "gate_name", length = 128, nullable = false)
    private String gateName;

    @Column(name = "category", length = 64, nullable = false)
    private String category;

    @Column(name = "mandatory", nullable = false)
    private Boolean mandatory;

    @Column(name = "passed", nullable = false)
    private Boolean passed;

    @Column(name = "evidence", columnDefinition = "TEXT", nullable = false)
    private String evidence;

    @Column(name = "evaluated_by", length = 64, nullable = false)
    private String evaluatedBy;

    @Column(name = "evaluated_at")
    private Instant evaluatedAt;

    @PrePersist
    public void onPrePersist() {
        if (evaluatedAt == null) {
            evaluatedAt = Instant.now();
        }
        if (mandatory == null) {
            mandatory = true;
        }
        if (passed == null) {
            passed = true;
        }
    }
}

