package com.hyrrapp.modules.billing.domain.model;

import com.hyrrapp.modules.billing.domain.exception.InvalidDomainInvariantException;
import com.hyrrapp.modules.billing.entity.PlanAudience;

import java.io.Serializable;
import java.util.Objects;

/**
 * Immutable Value Object representing customer identity and tenancy reference.
 */
public final class CustomerReference implements Serializable {

    private static final long serialVersionUID = 1L;

    private final PlanAudience audience;
    private final Long customerId;
    private final String name;
    private final String email;

    private CustomerReference(PlanAudience audience, Long customerId, String name, String email) {
        if (audience == null) {
            throw new InvalidDomainInvariantException("Customer audience cannot be null");
        }
        if (customerId == null || customerId <= 0) {
            throw new InvalidDomainInvariantException("Customer ID must be a positive non-null number: " + customerId);
        }
        this.audience = audience;
        this.customerId = customerId;
        this.name = name != null ? name.trim() : null;
        this.email = email != null ? email.trim() : null;
    }

    public static CustomerReference company(Long companyId, String companyName, String billingEmail) {
        return new CustomerReference(PlanAudience.COMPANY, companyId, companyName, billingEmail);
    }

    public static CustomerReference company(Long companyId) {
        return new CustomerReference(PlanAudience.COMPANY, companyId, null, null);
    }

    public static CustomerReference forCompany(Long companyId) {
        return company(companyId);
    }

    public static CustomerReference individual(Long userId, String userName, String email) {
        return new CustomerReference(PlanAudience.INDIVIDUAL_USER, userId, userName, email);
    }

    public static CustomerReference individual(Long userId) {
        return new CustomerReference(PlanAudience.INDIVIDUAL_USER, userId, null, null);
    }

    public static CustomerReference forUser(Long userId) {
        return individual(userId);
    }

    public static CustomerReference of(PlanAudience audience, Long id) {
        return new CustomerReference(audience, id, null, null);
    }

    public boolean matches(Long tenantId, PlanAudience audience) {
        return this.audience == audience && Objects.equals(this.customerId, tenantId);
    }

    public PlanAudience getAudience() {
        return audience;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public boolean isCompany() {
        return audience == PlanAudience.COMPANY;
    }

    public boolean isIndividualUser() {
        return audience == PlanAudience.INDIVIDUAL_USER;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CustomerReference that = (CustomerReference) o;
        return audience == that.audience && Objects.equals(customerId, that.customerId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(audience, customerId);
    }

    @Override
    public String toString() {
        return audience + ":" + customerId + (name != null ? " (" + name + ")" : "");
    }
}
