package com.smartpark.domain.inventory.service;

import com.smartpark.domain.inventory.config.InventoryProperties;
import com.smartpark.domain.inventory.repository.TicketInventoryReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class InventoryExpirationScheduler {
    private final TicketInventoryReservationRepository repository;
    private final InventoryReservationService service;
    private final InventoryProperties properties;

    @Scheduled(fixedDelayString = "${smartpark.inventory.expiration-scan-delay-ms:30000}")
    @SchedulerLock(name = "InventoryExpirationScheduler_expireReservations", lockAtLeastFor = "5s", lockAtMostFor = "2m")
    public void expireReservations() {
        expireReservationsNow();
    }

    /** Same batch logic without scheduler lease; exposed only through the e2e-profile controller. */
    public void expireReservationsNow() {
        for (Long id : repository.findExpiredIds(LocalDateTime.now(), PageRequest.of(0, properties.getExpirationBatchSize()))) {
            try {
                service.expireOne(id);
            } catch (RuntimeException ex) {
                log.error("[INVENTORY EXPIRATION] reservationId={} category={}", id, ex.getClass().getSimpleName());
            }
        }
    }
}
