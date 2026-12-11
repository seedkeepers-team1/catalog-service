package com.seedkeepers.catalogservice.event;

import java.time.Instant;
import java.util.UUID;
import com.seedkeepers.catalogservice.lot.LotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@Testcontainers
class OrderPlacedHandlerTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitmq = new RabbitMQContainer("rabbitmq:4-management");

    @Autowired OrderPlacedHandler handler;
    @Autowired LotRepository lots;
    @Autowired JdbcTemplate jdbc;

    @MockitoBean JwtDecoder decoder;
    @MockitoBean StreamBridge streamBridge;

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM inventory_allocation");
        jdbc.update("DELETE FROM processed_event");
        jdbc.update("UPDATE lot SET packets = 5 WHERE id = 1");
        jdbc.update("UPDATE lot SET packets = 1 WHERE id = 2");
        jdbc.update("UPDATE lot SET packets = 0 WHERE id = 3");
        when(streamBridge.send(anyString(), any())).thenReturn(true);
    }

    private static OrderPlaced order(UUID orderId, long lotId, int packets) {
        return new OrderPlaced(UUID.randomUUID(), orderId, "maya-sub", lotId, packets, Instant.now());
    }

    private int packetsLeft(long lotId) {
        return lots.findById(lotId).orElseThrow().packets();
    }

    private int receipts() {
        return jdbc.queryForObject("SELECT count(*) FROM inventory_allocation", Integer.class);
    }

    @Test
    void newOrderTakesStockAndPublishesStockAllocated() {
        UUID orderId = UUID.randomUUID();
        handler.handle(order(orderId, 1L, 2));
        assertThat(packetsLeft(1)).isEqualTo(3);
        verify(streamBridge).send(eq("stockAllocated-out-0"),
                argThat((StockAllocated e) -> e.orderId().equals(orderId) && e.packets() == 2));
    }

    @Test
    void theSameMessageDeliveredTwiceIsIgnored() {
        OrderPlaced event = order(UUID.randomUUID(), 1L, 2);
        handler.handle(event);
        handler.handle(event);
        assertThat(packetsLeft(1)).isEqualTo(3);
        verify(streamBridge, times(1)).send(anyString(), any());
    }

    @Test
    void aNewMessageForTheSameOrderTakesStockOnce() {
        UUID orderId = UUID.randomUUID();
        handler.handle(order(orderId, 1L, 2));
        handler.handle(order(orderId, 1L, 2));
        assertThat(packetsLeft(1)).isEqualTo(3);
        assertThat(receipts()).isEqualTo(1);
        verify(streamBridge, times(2)).send(eq("stockAllocated-out-0"), any());
    }

    @Test
    void notEnoughStockPublishesStockRejected() {
        UUID orderId = UUID.randomUUID();
        handler.handle(order(orderId, 2L, 5));
        assertThat(packetsLeft(2)).isEqualTo(1);
        assertThat(receipts()).isZero();
        verify(streamBridge).send(eq("stockRejected-out-0"),
                argThat((StockRejected e) -> e.orderId().equals(orderId) && e.reason().equals("INSUFFICIENT_STOCK")));
        verify(streamBridge, never()).send(eq("stockAllocated-out-0"), any());
    }

    @Test
    void unknownLotPublishesStockRejected() {
        UUID orderId = UUID.randomUUID();
        handler.handle(order(orderId, 999L, 1));
        assertThat(receipts()).isZero();
        verify(streamBridge).send(eq("stockRejected-out-0"),
                argThat((StockRejected e) -> e.orderId().equals(orderId) && e.reason().equals("LOT_NOT_FOUND")));
    }
}