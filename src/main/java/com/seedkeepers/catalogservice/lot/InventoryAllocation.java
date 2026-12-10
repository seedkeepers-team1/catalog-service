package com.seedkeepers.catalogservice.lot;

import java.time.OffsetDateTime;
import java.util.UUID;

public record InventoryAllocation(UUID orderId, long lotId, String memberId, int packets,
                                  OffsetDateTime allocatedAt) {
}