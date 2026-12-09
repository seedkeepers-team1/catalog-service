package com.seedkeepers.catalogservice.lot;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
class InventoryAllocationServiceTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitmq = new RabbitMQContainer("rabbitmq:4-management");

    @Autowired InventoryAllocationService service;
    @Autowired LotRepository lots;
    @Autowired JdbcTemplate jdbc;

    @MockitoBean JwtDecoder decoder;

    @BeforeEach
    void resetFixtures() {
        jdbc.update("DELETE FROM inventory_allocation");
        jdbc.update("UPDATE lot SET packets = 5 WHERE id = 1");
        jdbc.update("UPDATE lot SET packets = 1 WHERE id = 2");
        jdbc.update("UPDATE lot SET packets = 0 WHERE id = 3");
    }

    private int packetsLeft(long lotId) {
        return lots.findById(lotId).orElseThrow().packets();
    }

    private int receipts() {
        return jdbc.queryForObject("SELECT count(*) FROM inventory_allocation", Integer.class);
    }

    @Test
    void firstCallTakesStockAndKeepsAReceipt() {
        UUID order = UUID.randomUUID();
        InventoryAllocation receipt = service.allocate(1L, order, "maya-sub", 2);
        assertThat(receipt.orderId()).isEqualTo(order);
        assertThat(receipt.packets()).isEqualTo(2);
        assertThat(packetsLeft(1)).isEqualTo(3);
        assertThat(receipts()).isEqualTo(1);
    }

    @Test
    void sameOrderTwiceTakesStockOnce() {
        UUID order = UUID.randomUUID();
        InventoryAllocation first = service.allocate(1L, order, "maya-sub", 2);
        InventoryAllocation again = service.allocate(1L, order, "maya-sub", 2);
        assertThat(again).isEqualTo(first);
        assertThat(packetsLeft(1)).isEqualTo(3);
        assertThat(receipts()).isEqualTo(1);
    }

    @Test
    void sameOrderIdWithDifferentDetailsIsRefused() {
        UUID order = UUID.randomUUID();
        service.allocate(1L, order, "maya-sub", 2);
        assertThatThrownBy(() -> service.allocate(1L, order, "maya-sub", 3))
                .isInstanceOf(AllocationMismatchException.class);
        assertThatThrownBy(() -> service.allocate(1L, order, "milo-sub", 2))
                .isInstanceOf(AllocationMismatchException.class);
        assertThatThrownBy(() -> service.allocate(2L, order, "maya-sub", 2))
                .isInstanceOf(AllocationMismatchException.class);
        assertThat(packetsLeft(1)).isEqualTo(3);
    }

    @Test
    void notEnoughStockLeavesNoReceipt() {
        assertThatThrownBy(() -> service.allocate(2L, UUID.randomUUID(), "maya-sub", 2))
                .isInstanceOf(InsufficientStockException.class);
        assertThatThrownBy(() -> service.allocate(3L, UUID.randomUUID(), "maya-sub", 1))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(packetsLeft(2)).isEqualTo(1);
        assertThat(receipts()).isZero();
    }

    @Test
    void unknownLotLeavesNoReceipt() {
        assertThatThrownBy(() -> service.allocate(999L, UUID.randomUUID(), "maya-sub", 1))
                .isInstanceOf(LotNotFoundException.class);
        assertThat(receipts()).isZero();
    }

    @Test
    void tenOrdersForTheLastPacketOnlyOneWins() throws Exception {
        List<Boolean> results = runAtOnce(10, i -> UUID.randomUUID(), 2L);
        assertThat(results).filteredOn(won -> won).hasSize(1);
        assertThat(packetsLeft(2)).isZero();
        assertThat(receipts()).isEqualTo(1);
    }

    @Test
    void fiveCopiesOfOneOrderAtOnceTakeStockOnce() throws Exception {
        UUID order = UUID.randomUUID();
        runAtOnce(5, i -> order, 1L);
        assertThat(packetsLeft(1)).isEqualTo(4);
        assertThat(receipts()).isEqualTo(1);
    }

    private List<Boolean> runAtOnce(int count, IntFunction<UUID> orderIds, long lotId) throws Exception {
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(count);
        try {
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                UUID order = orderIds.apply(i);
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await(10, TimeUnit.SECONDS);
                    try {
                        service.allocate(lotId, order, "maya-sub", 1);
                        return true;
                    } catch (InsufficientStockException e) {
                        return false;
                    }
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            List<Boolean> results = new ArrayList<>();
            for (Future<Boolean> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}