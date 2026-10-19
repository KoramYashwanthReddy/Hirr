package com.hyrrapp.modules.billing.risk;

import com.hyrrapp.modules.billing.risk.dto.CreateRiskPolicyRequest;
import com.hyrrapp.modules.billing.risk.dto.RiskPolicyDto;
import com.hyrrapp.modules.billing.risk.dto.UpdateRiskPolicyRequest;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RiskPolicyServiceImpl implements RiskPolicyService {

    private final RiskPolicyRepository riskPolicyRepository;

    @PostConstruct
    @Transactional
    public void initDefaultPolicy() {
        if (riskPolicyRepository.count() == 0) {
            RiskPolicyEntity defaultPolicy = RiskPolicyEntity.builder()
                    .policyId("DEFAULT_ENTERPRISE_RISK_POLICY")
                    .policyName("Default Enterprise Risk Policy")
                    .description("Standard fraud signals, attempt velocities, decline frequencies, and consistency thresholds.")
                    .version(1)
                    .status(RiskPolicyStatus.PUBLISHED)
                    .enabled(true)
                    .applicableOperations("ALL")
                    .lowThreshold(25)
                    .mediumThreshold(50)
                    .highThreshold(75)
                    .rulesConfigJson("{\"velocity_window_minutes\":15,\"max_attempts\":5,\"max_declines\":3}")
                    .createdBy("SYSTEM")
                    .publishedBy("SYSTEM")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
            riskPolicyRepository.save(defaultPolicy);
            log.info("Initialized default risk policy: {}", defaultPolicy.getPolicyId());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public RiskPolicyDto getActivePolicy() {
        return riskPolicyRepository.findFirstByStatusAndEnabledTrueOrderByVersionDesc(RiskPolicyStatus.PUBLISHED)
                .map(this::mapToDto)
                .orElseGet(() -> {
                    // Fallback default in memory
                    return RiskPolicyDto.builder()
                            .policyId("FALLBACK_POLICY")
                            .policyName("In-Memory Fallback Policy")
                            .lowThreshold(25)
                            .mediumThreshold(50)
                            .highThreshold(75)
                            .status(RiskPolicyStatus.PUBLISHED)
                            .enabled(true)
                            .version(1)
                            .build();
                });
    }

    @Override
    @Transactional(readOnly = true)
    public List<RiskPolicyDto> getAllPolicies() {
        return riskPolicyRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public RiskPolicyDto getPolicyById(String policyId) {
        return riskPolicyRepository.findByPolicyId(policyId)
                .map(this::mapToDto)
                .orElseThrow(() -> new IllegalArgumentException("Risk policy not found: " + policyId));
    }

    @Override
    @Transactional
    public RiskPolicyDto createPolicy(CreateRiskPolicyRequest request, Authentication auth) {
        if (riskPolicyRepository.existsByPolicyId(request.getPolicyId())) {
            throw new IllegalArgumentException("Risk policy with ID " + request.getPolicyId() + " already exists");
        }
        validateThresholds(request.getLowThreshold(), request.getMediumThreshold(), request.getHighThreshold());

        String actor = auth != null ? auth.getName() : "ADMIN";

        RiskPolicyEntity policy = RiskPolicyEntity.builder()
                .policyId(request.getPolicyId())
                .policyName(request.getPolicyName())
                .description(request.getDescription())
                .version(1)
                .status(RiskPolicyStatus.DRAFT)
                .enabled(true)
                .applicableOperations(request.getApplicableOperations() != null ? request.getApplicableOperations() : "ALL")
                .lowThreshold(request.getLowThreshold() != null ? request.getLowThreshold() : 25)
                .mediumThreshold(request.getMediumThreshold() != null ? request.getMediumThreshold() : 50)
                .highThreshold(request.getHighThreshold() != null ? request.getHighThreshold() : 75)
                .rulesConfigJson(request.getRulesConfigJson())
                .createdBy(actor)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        return mapToDto(riskPolicyRepository.save(policy));
    }

    @Override
    @Transactional
    public RiskPolicyDto updatePolicy(String policyId, UpdateRiskPolicyRequest request, Authentication auth) {
        RiskPolicyEntity policy = riskPolicyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Risk policy not found: " + policyId));

        if (policy.getStatus() == RiskPolicyStatus.RETIRED) {
            throw new IllegalStateException("Cannot update a retired policy");
        }

        if (request.getPolicyName() != null) policy.setPolicyName(request.getPolicyName());
        if (request.getDescription() != null) policy.setDescription(request.getDescription());
        if (request.getApplicableOperations() != null) policy.setApplicableOperations(request.getApplicableOperations());
        if (request.getRulesConfigJson() != null) policy.setRulesConfigJson(request.getRulesConfigJson());

        int low = request.getLowThreshold() != null ? request.getLowThreshold() : policy.getLowThreshold();
        int med = request.getMediumThreshold() != null ? request.getMediumThreshold() : policy.getMediumThreshold();
        int high = request.getHighThreshold() != null ? request.getHighThreshold() : policy.getHighThreshold();
        validateThresholds(low, med, high);

        policy.setLowThreshold(low);
        policy.setMediumThreshold(med);
        policy.setHighThreshold(high);
        policy.setUpdatedAt(LocalDateTime.now());

        return mapToDto(riskPolicyRepository.save(policy));
    }

    @Override
    @Transactional
    public RiskPolicyDto publishPolicy(String policyId, Authentication auth) {
        RiskPolicyEntity policy = riskPolicyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Risk policy not found: " + policyId));

        validateThresholds(policy.getLowThreshold(), policy.getMediumThreshold(), policy.getHighThreshold());

        String actor = auth != null ? auth.getName() : "ADMIN";
        policy.setStatus(RiskPolicyStatus.PUBLISHED);
        policy.setEnabled(true);
        policy.setPublishedBy(actor);
        policy.setUpdatedAt(LocalDateTime.now());

        return mapToDto(riskPolicyRepository.save(policy));
    }

    @Override
    @Transactional
    public RiskPolicyDto retirePolicy(String policyId, Authentication auth) {
        RiskPolicyEntity policy = riskPolicyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Risk policy not found: " + policyId));

        policy.setStatus(RiskPolicyStatus.RETIRED);
        policy.setEnabled(false);
        policy.setUpdatedAt(LocalDateTime.now());

        return mapToDto(riskPolicyRepository.save(policy));
    }

    @Override
    @Transactional(readOnly = true)
    public RiskPolicyDto validatePolicy(String policyId) {
        RiskPolicyEntity policy = riskPolicyRepository.findByPolicyId(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Risk policy not found: " + policyId));

        validateThresholds(policy.getLowThreshold(), policy.getMediumThreshold(), policy.getHighThreshold());
        return mapToDto(policy);
    }

    private void validateThresholds(Integer low, Integer med, Integer high) {
        if (low == null || med == null || high == null) {
            throw new IllegalArgumentException("Threshold values cannot be null");
        }
        if (low < 0 || low > 100 || med < 0 || med > 100 || high < 0 || high > 100) {
            throw new IllegalArgumentException("Thresholds must be bounded between 0 and 100");
        }
        if (low >= med || med >= high) {
            throw new IllegalArgumentException("Thresholds must be strictly ordered: low < medium < high");
        }
    }

    private RiskPolicyDto mapToDto(RiskPolicyEntity entity) {
        return RiskPolicyDto.builder()
                .policyId(entity.getPolicyId())
                .policyName(entity.getPolicyName())
                .description(entity.getDescription())
                .version(entity.getVersion())
                .status(entity.getStatus())
                .enabled(entity.getEnabled())
                .applicableOperations(entity.getApplicableOperations())
                .lowThreshold(entity.getLowThreshold())
                .mediumThreshold(entity.getMediumThreshold())
                .highThreshold(entity.getHighThreshold())
                .rulesConfigJson(entity.getRulesConfigJson())
                .createdBy(entity.getCreatedBy())
                .publishedBy(entity.getPublishedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
