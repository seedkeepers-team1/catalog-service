package com.seedkeepers.catalogservice.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ReservationEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(ReservationEventPublisher.class);

    private final StreamBridge streamBridge;

    public ReservationEventPublisher(StreamBridge streamBridge) {
        this.streamBridge = streamBridge;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(SeedPacketsReserved event) {
        if (streamBridge.send("seedPacketsReserved-out-0", event)) {
            log.info("Published SeedPacketsReserved: {}", event);
        } else {
            log.error("Failed to send event {} after commit", event.eventId());
        }
    }
}