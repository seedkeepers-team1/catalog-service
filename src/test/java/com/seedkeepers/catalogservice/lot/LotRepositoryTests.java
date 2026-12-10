package com.seedkeepers.catalogservice.lot;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.jdbc.DataJdbcTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class LotRepositoryTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @Autowired
    LotRepository lots;

    @Test
    void reserveTwoOfFive() {
        assertThat(lots.reserve(1L, 2)).isEqualTo(1);
        assertThat(lots.findById(1L).orElseThrow().packets()).isEqualTo(3);
    }

    @Test
    void rejectInsufficientStock() {
        assertThat(lots.reserve(2L, 2)).isZero();
        assertThat(lots.findById(2L).orElseThrow().packets()).isEqualTo(1);
    }

    @Test
    void rejectEmptyLot() {
        assertThat(lots.reserve(3L, 1)).isZero();
        assertThat(lots.findById(3L).orElseThrow().packets()).isZero();
    }

    @Test
    void rejectSecondAttemptForLastPacket() {
        assertThat(lots.reserve(2L, 1)).isEqualTo(1);
        assertThat(lots.reserve(2L, 1)).isZero();
        assertThat(lots.findById(2L).orElseThrow().packets()).isZero();
    }

    @Test
    void unknownLotChangesNothing() {
        assertThat(lots.reserve(999L, 1)).isZero();
    }

    @Test
    void listOnlyAvailableLotsInOrder() {
        assertThat(lots.findByPacketsGreaterThanOrderByVarietyAsc(0))
                .extracting(Lot::id)
                .containsExactly(2L, 1L);
    }

    @Test
    void newLotShowsUpInTheList() {
        Lot saved = lots.save(new Lot(null, "Brandywine tomato", 4, null));
        assertThat(saved.id()).isNotNull();
        assertThat(lots.findByPacketsGreaterThanOrderByVarietyAsc(0))
                .extracting(Lot::variety)
                .contains("Brandywine tomato");
    }
}