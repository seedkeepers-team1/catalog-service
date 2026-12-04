package com.seedkeepers.catalogservice.lot;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("reservation")
public record Reservation(@Id Long id, long lotId, String memberId, int packets,
                          String growingPlan, Instant reservedAt) {

    public static Reservation of(long lotId, String memberId, int packets, String growingPlan) {
        return new Reservation(null, lotId, memberId, packets, growingPlan, Instant.now());
    }
}