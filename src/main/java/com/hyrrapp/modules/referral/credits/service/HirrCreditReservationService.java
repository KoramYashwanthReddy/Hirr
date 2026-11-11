package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Service managing credit holds (reservations), consumption, releases,
 * and compensating transaction reversals (Module 64).
 */
public interface HirrCreditReservationService {

    /**
     * Atomically reserves available Hirr Credits for a specified business operation.
     */
    CreditReservationDto createReservation(
            CreateCreditReservationRequest request,
            Authentication authentication
    );

    /**
     * Consumes an active credit reservation upon successful completion of the operation.
     */
    CreditConsumptionResultDto consumeReservation(
            ConsumeCreditReservationRequest request,
            Authentication authentication
    );

    /**
     * Executes atomic direct consumption without requiring a prior separate reservation.
     */
    CreditConsumptionResultDto directConsume(
            DirectCreditConsumptionRequest request,
            Authentication authentication
    );

    /**
     * Releases an active or partially-consumed reservation, returning unconsumed credits to available balance.
     */
    CreditReservationReleaseResultDto releaseReservation(
            ReleaseCreditReservationRequest request,
            Authentication authentication
    );

    /**
     * Reverses an eligible historical credit transaction via a linked compensating ledger entry.
     */
    CreditTransactionReversalDto reverseTransaction(
            ReverseCreditTransactionRequest request,
            Authentication authentication
    );

    /**
     * Retrieves an existing reservation by its unique reference.
     */
    CreditReservationDto getReservationByReference(
            String reservationReference,
            Authentication authentication
    );

    /**
     * Lists paginated reservations for a wallet or company.
     */
    Page<CreditReservationDto> listReservations(
            Long accountPositionId,
            Long companyId,
            Long ownerUserId,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Executes a batch sweep across timed-out reservations, automatically releasing expired holds.
     */
    ReservationExpirationSweepResultDto sweepExpiredReservations(
            Integer batchSize,
            Authentication authentication
    );
}

