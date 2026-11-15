package com.hyrrapp.modules.support.notification.service.impl;

import com.hyrrapp.modules.support.notification.dto.NotificationDashboardDto;
import com.hyrrapp.modules.support.notification.entity.NotificationDeliveryEntity;
import com.hyrrapp.modules.support.notification.entity.NotificationRecordEntity;
import com.hyrrapp.modules.support.notification.repository.NotificationDeliveryRepository;
import com.hyrrapp.modules.support.notification.repository.NotificationRecordRepository;
import com.hyrrapp.modules.support.notification.service.NotificationDashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationDashboardServiceImpl implements NotificationDashboardService {

    private final NotificationRecordRepository recordRepository;
    private final NotificationDeliveryRepository deliveryRepository;

    @Override
    @Transactional(readOnly = true)
    public NotificationDashboardDto getDashboardMetrics() {
        long totalNotifications = recordRepository.count();
        long totalDeliveries = deliveryRepository.count();
        long deliveredCount = deliveryRepository.countByStatus("DELIVERED");
        long failedCount = deliveryRepository.countByStatus("FAILED");
        long suppressedCount = deliveryRepository.countByStatus("SUPPRESSED");

        double successRate = totalDeliveries > 0 ? ((double) deliveredCount / totalDeliveries) * 100.0 : 100.0;
        // round to 1 decimal place
        successRate = Math.round(successRate * 10.0) / 10.0;

        List<NotificationRecordEntity> records = recordRepository.findTop100ByOrderByCreatedAtDesc();
        Map<String, Long> byCategory = records.stream()
                .collect(Collectors.groupingBy(NotificationRecordEntity::getCategory, Collectors.counting()));

        List<NotificationDeliveryEntity> deliveries = deliveryRepository.findAll();
        Map<String, Long> byChannel = deliveries.stream()
                .collect(Collectors.groupingBy(NotificationDeliveryEntity::getChannel, Collectors.counting()));

        Map<String, Long> failuresByCategory = deliveries.stream()
                .filter(d -> !"NONE".equals(d.getFailureCategory()))
                .collect(Collectors.groupingBy(NotificationDeliveryEntity::getFailureCategory, Collectors.counting()));

        return NotificationDashboardDto.builder()
                .totalNotifications(totalNotifications)
                .totalDeliveries(totalDeliveries)
                .deliveredCount(deliveredCount)
                .failedCount(failedCount)
                .suppressedCount(suppressedCount)
                .deliverySuccessRatePercent(successRate)
                .notificationsByCategory(byCategory)
                .deliveriesByChannel(byChannel)
                .failuresByCategory(failuresByCategory)
                .build();
    }
}

