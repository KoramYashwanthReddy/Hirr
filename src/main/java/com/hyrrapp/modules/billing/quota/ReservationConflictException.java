package com.hyrrapp.modules.billing.quota;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@Getter
@ResponseStatus(HttpStatus.CONFLICT)
public class ReservationConflictException extends RuntimeException {

    private final String reservationKey;

    public ReservationConflictException(String reservationKey, String message) {
        super(String.format("Reservation conflict on key '%s': %s", reservationKey, message));
        this.reservationKey = reservationKey;
    }
}
