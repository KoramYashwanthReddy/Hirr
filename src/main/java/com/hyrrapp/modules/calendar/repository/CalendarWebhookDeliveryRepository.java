package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.entity.CalendarWebhookDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CalendarWebhookDeliveryRepository extends JpaRepository<CalendarWebhookDelivery, Long> {

    Optional<CalendarWebhookDelivery> findByProviderAndDeliveryId(CalendarProvider provider, String deliveryId);

    boolean existsByProviderAndDeliveryId(CalendarProvider provider, String deliveryId);
}

