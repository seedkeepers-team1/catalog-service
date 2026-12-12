package com.seedkeepers.catalogservice.event;

import java.time.Instant;
import java.util.UUID;

public record OrderPlaced(UUID eventId, UUID orderId, String memberId, long lotId, int packets,
                          Instant placedAt) {
}