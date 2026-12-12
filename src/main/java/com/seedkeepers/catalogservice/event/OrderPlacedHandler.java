package com.seedkeepers.catalogservice.event;

import java.time.Instant;
import java.util.UUID;
import com.seedkeepers.catalogservice.lot.AllocationMismatchException;
import com.seedkeepers.catalogservice.lot.InsufficientStockException;
import com.seedkeepers.catalogservice.lot.InventoryAllocation;
import com.seedkeepers.catalogservice.lot.InventoryAllocationService;
import com.seedkeepers.catalogservice.lot.LotNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.stereotype.Component;

@Component
public class OrderPlacedHandler {

    private static final Logger log = LoggerFactory.getLogger(OrderPlacedHandler.class);

    private final InventoryAllocationService allocations;
    private final ProcessedEvents processed;
    private final StreamBridge streamBridge;

    public OrderPlacedHandler(InventoryAllocationService allocations, ProcessedEvents processed,
                              StreamBridge streamBridge) {
        this.allocations = allocations;
        this.processed = processed;
        this.streamBridge = streamBridge;
    }

    public void handle(OrderPlaced event) {
        if (processed.seen(event.eventId())) {
            log.info("Duplicate event {}: ignored", event.eventId());
            return;
        }
        log.info("OrderPlaced received: {}", event);
        try {
            InventoryAllocation receipt = allocations.allocate(
                    event.lotId(), event.orderId(), event.memberId(), event.packets());
            send("stockAllocated-out-0", new StockAllocated(UUID.randomUUID(), receipt.orderId(),
                    receipt.lotId(), receipt.packets(), receipt.allocatedAt().toInstant()));
        } catch (InsufficientStockException e) {
            reject(event, "INSUFFICIENT_STOCK");
        } catch (LotNotFoundException e) {
            reject(event, "LOT_NOT_FOUND");
        } catch (AllocationMismatchException e) {
            reject(event, "ALLOCATION_CONFLICT");
        }
        processed.markProcessed(event.eventId());
    }

    private void reject(OrderPlaced event, String reason) {
        send("stockRejected-out-0", new StockRejected(UUID.randomUUID(), event.orderId(),
                event.lotId(), reason, Instant.now()));
    }

    private void send(String binding, Object result) {
        if (!streamBridge.send(binding, result)) {
            throw new IllegalStateException("Could not publish " + result);
        }
        log.info("Published {}", result);
    }
}