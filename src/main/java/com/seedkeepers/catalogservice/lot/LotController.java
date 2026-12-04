package com.seedkeepers.catalogservice.lot;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/lots")
public class LotController {

    private final ReservationService service;

    public LotController(ReservationService service) {
        this.service = service;
    }

    @GetMapping
    public List<Lot> available() {
        return service.availableLots();
    }

    @PostMapping("/{id}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public Reservation reserve(@PathVariable("id") long id,
                               @Valid @RequestBody ReservationRequest request,
                               @AuthenticationPrincipal Jwt jwt) {
        return service.reserve(id, jwt.getSubject(), request);
    }
}