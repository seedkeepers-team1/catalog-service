package com.seedkeepers.catalogservice.lot;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryAllocationService {

    private final LotRepository lots;
    private final JdbcClient jdbc;

    public InventoryAllocationService(LotRepository lots, JdbcClient jdbc) {
        this.lots = lots;
        this.jdbc = jdbc;
    }

    @Transactional
    public InventoryAllocation allocate(long lotId, UUID orderId, String memberId, int packets) {
        Optional<InventoryAllocation> earlier = find(orderId);
        if (earlier.isPresent()) {
            return sameOrThrow(earlier.get(), lotId, memberId, packets);
        }
        if (!lots.existsById(lotId)) {
            throw new LotNotFoundException(lotId);
        }
        int inserted = jdbc.sql("""
                        INSERT INTO inventory_allocation (order_id, lot_id, member_id, packets)
                        VALUES (:orderId, :lotId, :memberId, :packets)
                        ON CONFLICT (order_id) DO NOTHING
                        """)
                .param("orderId", orderId)
                .param("lotId", lotId)
                .param("memberId", memberId)
                .param("packets", packets)
                .update();
        if (inserted == 0) {
            return sameOrThrow(find(orderId).orElseThrow(), lotId, memberId, packets);
        }
        if (lots.reserve(lotId, packets) == 0) {
            throw new InsufficientStockException(lotId);
        }
        return find(orderId).orElseThrow();
    }

    private static InventoryAllocation sameOrThrow(InventoryAllocation receipt, long lotId,
                                                   String memberId, int packets) {
        boolean same = receipt.lotId() == lotId
                && receipt.packets() == packets
                && receipt.memberId().equals(memberId);
        if (same) {
            return receipt;
        }
        throw new AllocationMismatchException(receipt.orderId());
    }

    private Optional<InventoryAllocation> find(UUID orderId) {
        return jdbc.sql("""
                        SELECT order_id, lot_id, member_id, packets, allocated_at
                        FROM inventory_allocation WHERE order_id = :orderId
                        """)
                .param("orderId", orderId)
                .query(InventoryAllocation.class)
                .optional();
    }
}