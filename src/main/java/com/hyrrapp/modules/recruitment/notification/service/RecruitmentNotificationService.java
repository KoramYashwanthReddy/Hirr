package com.hyrrapp.modules.recruitment.notification.service;

import com.hyrrapp.modules.recruitment.notification.dto.RecruitmentNotificationDeliveryDto;
import com.hyrrapp.modules.recruitment.notification.dto.RecruitmentNotificationRequestDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface RecruitmentNotificationService {

    RecruitmentNotificationDeliveryDto dispatchNotification(RecruitmentNotificationRequestDto request);

    boolean isNotificationEligible(Long userId, String notificationType, String channel, boolean isMandatory);

    RecruitmentNotificationDeliveryDto retryDelivery(String deliveryRef);

    RecruitmentNotificationDeliveryDto cancelDelivery(String deliveryRef);

    Page<RecruitmentNotificationDeliveryDto> getDeliveries(Long tenantId, String status, Pageable pageable);

    List<RecruitmentNotificationDeliveryDto> getCandidateDeliveries(Long candidateId);
}

