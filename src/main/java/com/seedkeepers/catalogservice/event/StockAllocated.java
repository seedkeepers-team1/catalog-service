package com.seedkeepers.catalogservice.event;

import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonFormat;

public record StockAllocated(UUID eventId, UUID orderId, long lotId, int packets,
                             @JsonFormat(shape = JsonFormat.Shape.STRING) Instant allocatedAt) {
}