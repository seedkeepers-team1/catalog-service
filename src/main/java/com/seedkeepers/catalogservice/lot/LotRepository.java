package com.seedkeepers.catalogservice.lot;

import java.util.List;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

public interface LotRepository extends CrudRepository<Lot, Long> {

    List<Lot> findByPacketsGreaterThanOrderByVarietyAsc(int packets);

    @Modifying
    @Query("""
            UPDATE lot
            SET packets = packets - :n, version = version + 1
            WHERE id = :id AND packets >= :n AND :n > 0
            """)
    int reserve(@Param("id") long id, @Param("n") int packets);
}