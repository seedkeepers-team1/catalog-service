package com.seedkeepers.catalogservice.lot;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import com.seedkeepers.catalogservice.event.SeedPacketsReserved;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@Testcontainers
class ReservationServiceTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitmq = new RabbitMQContainer("rabbitmq:4-management");

    @Autowired ReservationService service;
    @Autowired LotRepository lots;
    @Autowired ReservationRepository reservations;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transactions;

    @MockitoBean JwtDecoder decoder;
    @MockitoBean StreamBridge streamBridge;

    @BeforeEach
    void resetFixtures() {
        jdbc.update("DELETE FROM reservation");
        jdbc.update("UPDATE lot SET packets = 5 WHERE id = 1");
        jdbc.update("UPDATE lot SET packets = 1 WHERE id = 2");
        jdbc.update("UPDATE lot SET packets = 0 WHERE id = 3");
        when(streamBridge.send(eq("seedPacketsReserved-out-0"), any(SeedPacketsReserved.class)))
                .thenReturn(true);
    }

    @Test
    void commitThenPublishAndPersist() {
        Reservation saved = transactions.execute(status -> {
            Reservation result = service.reserve(1L, "maya-sub", new ReservationRequest(2, "Home garden"));
            verify(streamBridge, never()).send(anyString(), any());
            return result;
        });
        assertThat(saved).isNotNull();
        assertThat(reservations.findById(saved.id())).isPresent();
        assertThat(lots.findById(1L).orElseThrow().packets()).isEqualTo(3);
        verify(streamBridge).send(eq("seedPacketsReserved-out-0"),
                argThat((SeedPacketsReserved event) -> event.reservationId() == saved.id()
                        && event.memberId().equals("maya-sub")
                        && event.packets() == 2));
    }

    @Test
    void rollbackDoesNotPublishOrKeepReservation() {
        transactions.executeWithoutResult(status -> {
            service.reserve(1L, "maya-sub", new ReservationRequest(2, "Home garden"));
            status.setRollbackOnly();
        });
        assertThat(lots.findById(1L).orElseThrow().packets()).isEqualTo(5);
        assertThat(reservations.count()).isZero();
        verify(streamBridge, never()).send(anyString(), any());
    }

    @Test
    void failureDoesNotPublishOrChangeStock() {
        assertThatThrownBy(() -> service.reserve(2L, "maya-sub", new ReservationRequest(2, "Home garden")))
                .isInstanceOf(InsufficientStockException.class);
        assertThatThrownBy(() -> service.reserve(999L, "maya-sub", new ReservationRequest(1, "Home garden")))
                .isInstanceOf(LotNotFoundException.class);
        assertThat(lots.findById(2L).orElseThrow().packets()).isEqualTo(1);
        assertThat(reservations.count()).isZero();
        verify(streamBridge, never()).send(anyString(), any());
    }

    @Test
    void tenConcurrentRequestsForLastPacket() throws Exception {
        int count = 10;
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(count);
        List<Future<Boolean>> results = new ArrayList<>();
        try {
            for (int i = 0; i < count; i++) {
                String member = "member-" + i;
                results.add(pool.submit(() -> {
                    ready.countDown();
                    go.await(10, TimeUnit.SECONDS);
                    try {
                        service.reserve(2L, member, new ReservationRequest(1, "Garden"));
                        return true;
                    } catch (InsufficientStockException e) {
                        return false;
                    }
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            int successes = 0;
            for (Future<Boolean> result : results) {
                if (result.get(30, TimeUnit.SECONDS)) {
                    successes++;
                }
            }
            assertThat(successes).isEqualTo(1);
            assertThat(lots.findById(2L).orElseThrow().packets()).isZero();
            assertThat(reservations.countByLotId(2L)).isEqualTo(1);
            verify(streamBridge, times(1)).send(eq("seedPacketsReserved-out-0"), any(SeedPacketsReserved.class));
        } finally {
            go.countDown();
            pool.shutdownNow();
        }
    }
}