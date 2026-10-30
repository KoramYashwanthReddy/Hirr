package com.hyrrapp.common.event.catalog.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Canonical payload contract for recruitment job offer lifecycle events:
 * - "job.offer.generated"
 * - "job.offer.approved"
 * - "job.offer.delivered"
 * - "job.offer.accepted"
 * - "job.offer.rejected"
 * - "job.offer.expired"
 * - "job.offer.revision.requested"
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobOfferEventPayload {
    private Long offerId;
    private Long applicationId;
    private Long companyId;
    private Long candidateUserId;
    private String offerStatus;
    private Integer offerVersion;
    private String currency;
    private Instant expiryDate;
    private Long actorUserId;
    private Instant occurredAt;
}

