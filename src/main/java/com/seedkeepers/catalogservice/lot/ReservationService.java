package com.seedkeepers.catalogservice.lot;

import java.util.List;
import java.util.UUID;
import com.seedkeepers.catalogservice.event.SeedPacketsReserved;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {

    private final LotRepository lots;
    private final ReservationRepository reservations;
    private final ApplicationEventPublisher events;

    public ReservationService(LotRepository lots, ReservationRepository reservations,
                              ApplicationEventPublisher events) {
        this.lots = lots;
        this.reservations = reservations;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Lot> availableLots() {
        return lots.findByPacketsGreaterThanOrderByVarietyAsc(0);
    }

    @Transactional
    public Reservation reserve(long lotId, String memberId, ReservationRequest request) {
        if (lots.reserve(lotId, request.packets()) == 0) {
            if (!lots.existsById(lotId)) {
                throw new LotNotFoundException(lotId);
            }
            throw new InsufficientStockException(lotId);
        }
        Reservation saved = reservations.save(
                Reservation.of(lotId, memberId, request.packets(), request.growingPlan()));
        events.publishEvent(new SeedPacketsReserved(UUID.randomUUID(), saved.id(),
                saved.lotId(), saved.memberId(), saved.packets(), saved.reservedAt()));
        return saved;
    }
}