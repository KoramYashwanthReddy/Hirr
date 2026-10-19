package com.hyrrapp.modules.billing.checkout;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CancelCheckoutRequest {

    private String reason;
}
