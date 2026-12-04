package com.seedkeepers.catalogservice.lot;

import org.springframework.data.repository.CrudRepository;

public interface ReservationRepository extends CrudRepository<Reservation, Long> {

    long countByLotId(long lotId);
}