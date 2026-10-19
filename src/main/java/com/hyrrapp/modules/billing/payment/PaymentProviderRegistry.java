package com.hyrrapp.modules.billing.payment;

import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central registry for payment provider adapters.
 * Manages provider lifecycle, resolution, capability verification, and multi-provider readiness.
 */
@Component
@Slf4j
public class PaymentProviderRegistry {

    private final Map<PaymentProviderType, PaymentProviderAdapter> adapters = new ConcurrentHashMap<>();
    private final BillingSettingRepository settingRepository;

    public PaymentProviderRegistry(List<PaymentProviderAdapter> adapterList, BillingSettingRepository settingRepository) {
        this.settingRepository = settingRepository;
        for (PaymentProviderAdapter adapter : adapterList) {
            registerAdapter(adapter);
        }
        log.info("Initialized PaymentProviderRegistry with {} adapters: {}", adapters.size(), adapters.keySet());
    }

    public synchronized void registerAdapter(PaymentProviderAdapter adapter) {
        if (adapter == null) {
            throw new IllegalArgumentException("PaymentProviderAdapter cannot be null");
        }
        PaymentProviderType type = adapter.getProviderType();
        if (type == null) {
            throw new IllegalArgumentException("Adapter provider type cannot be null");
        }
        adapters.put(type, adapter);
        log.debug("Registered payment provider adapter for {}", type);
    }

    public PaymentProviderAdapter getAdapter(PaymentProviderType type) {
        if (type == null) {
            throw new PaymentProviderException(null, PaymentErrorCategory.INVALID_REQUEST, "Payment provider type must not be null");
        }
        PaymentProviderAdapter adapter = adapters.get(type);
        if (adapter == null) {
            log.error("Unknown or unregistered payment provider: {}", type);
            throw new PaymentProviderException(type, PaymentErrorCategory.INVALID_CONFIGURATION,
                    "Payment provider " + type + " is not registered or supported in this deployment");
        }
        if (!adapter.isEnabled()) {
            log.warn("Attempted to access disabled payment provider: {}", type);
            throw new PaymentProviderException(type, PaymentErrorCategory.INVALID_CONFIGURATION,
                    "Payment provider " + type + " is currently disabled");
        }
        return adapter;
    }

    public PaymentProviderAdapter getDefaultAdapter() {
        String defaultKey = settingRepository.findBySettingKey("default_payment_provider")
                .map(BillingSettingEntity::getSettingValue)
                .filter(s -> !s.isBlank())
                .orElse("RAZORPAY");

        try {
            PaymentProviderType defaultType = PaymentProviderType.valueOf(defaultKey.toUpperCase());
            return getAdapter(defaultType);
        } catch (Exception e) {
            log.warn("Configured default provider '{}' invalid or unavailable, falling back to RAZORPAY", defaultKey);
            return getAdapter(PaymentProviderType.RAZORPAY);
        }
    }

    public void setDefaultProvider(PaymentProviderType type) {
        if (type == null || !adapters.containsKey(type)) {
            throw new PaymentProviderException(type, PaymentErrorCategory.INVALID_CONFIGURATION,
                    "Cannot set default provider to unregistered provider: " + type);
        }
        BillingSettingEntity setting = settingRepository.findBySettingKey("default_payment_provider")
                .orElse(BillingSettingEntity.builder()
                        .settingKey("default_payment_provider")
                        .category("PAYMENT")
                        .isSecret(false)
                        .build());
        setting.setSettingValue(type.name());
        settingRepository.save(setting);
        log.info("Updated default payment provider to {}", type);
    }

    public boolean isProviderRegistered(PaymentProviderType type) {
        return type != null && adapters.containsKey(type);
    }

    public List<PaymentProviderConfig> getSafeProviderConfigurations() {
        List<PaymentProviderConfig> configs = new ArrayList<>();
        PaymentProviderAdapter defaultAdapter = null;
        try {
            defaultAdapter = getDefaultAdapter();
        } catch (Exception ignored) {}

        for (PaymentProviderAdapter adapter : adapters.values()) {
            PaymentProviderConfig cfg = adapter.getSafeConfiguration();
            if (defaultAdapter != null && defaultAdapter.getProviderType() == adapter.getProviderType()) {
                cfg.setDefault(true);
            }
            configs.add(cfg);
        }
        return configs;
    }

    public Collection<PaymentProviderAdapter> getAllAdapters() {
        return Collections.unmodifiableCollection(adapters.values());
    }
}
