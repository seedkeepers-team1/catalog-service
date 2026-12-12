package com.seedkeepers.catalogservice.event;

import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonFormat;

public record StockRejected(UUID eventId, UUID orderId, long lotId, String reason,
                            @JsonFormat(shape = JsonFormat.Shape.STRING) Instant rejectedAt) {
}