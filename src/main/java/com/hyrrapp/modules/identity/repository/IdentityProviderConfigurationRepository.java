package com.hyrrapp.modules.identity.repository;
import com.hyrrapp.modules.identity.entity.IdentityProviderConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface IdentityProviderConfigurationRepository extends JpaRepository<IdentityProviderConfiguration, Long> {
    List<IdentityProviderConfiguration> findByEnabledTrue();
    List<IdentityProviderConfiguration> findByCompanyId(Long companyId);
}
