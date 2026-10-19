package com.hyrrapp.modules.billing.seat.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReleaseSeatRequest {
    private String reason;
}
