package com.seedkeepers.catalogservice.lot;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/lots")
public class LotController {

    private final LotService service;

    public LotController(LotService service) {
        this.service = service;
    }

    @GetMapping
    public List<Lot> available() {
        return service.availableLots();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Lot register(@Valid @RequestBody NewLotRequest request) {
        return service.register(request);
    }
}