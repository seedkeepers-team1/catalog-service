package com.seedkeepers.catalogservice.lot;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LotService {

    private final LotRepository lots;

    public LotService(LotRepository lots) {
        this.lots = lots;
    }

    @Transactional(readOnly = true)
    public List<Lot> availableLots() {
        return lots.findByPacketsGreaterThanOrderByVarietyAsc(0);
    }

    @Transactional
    public Lot register(NewLotRequest request) {
        return lots.save(new Lot(null, request.variety().trim(), request.packets(), null));
    }
}