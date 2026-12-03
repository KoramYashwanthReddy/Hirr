package com.hyrrapp.common.iam.accessrequest;

import jakarta.persistence.*;
import lombok.*;
import static com.hyrrapp.common.iam.accessrequest.AccessRequestModels.*;

@Entity
@Table(name = "iam_access_request_items", uniqueConstraints = @UniqueConstraint(name = "uk_iam_access_request_item", columnNames = {"request_id", "item_type", "canonical_identifier", "scope_id"}))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AccessRequestItemEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "request_id", nullable = false) private Long requestId;
    @Enumerated(EnumType.STRING) @Column(name = "item_type", nullable = false, length = 20) private ItemType itemType;
    @Column(name = "canonical_identifier", nullable = false, length = 180) private String canonicalIdentifier;
    @Column(name = "scope_id", nullable = false, length = 120) private String scopeId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ItemStatus status;
}
