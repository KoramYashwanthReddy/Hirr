package com.hyrrapp.modules.billing.cache;

import lombok.*;

import java.io.Serializable;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CachePolicy implements Serializable {
    private static final long serialVersionUID = 1L;

    private CacheCategory category;
    private String keyPrefix;
    private long ttlSeconds;
    private boolean staleWriteProtected;
    private boolean failoverToAuthoritative;
    private boolean tenantScoped;
    private String invalidationTrigger;
    private String consistencyRequirement;
    private String purpose;
}
