package com.seedkeepers.catalogservice.lot;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/lots")
public class InventoryAllocationController {

    private final InventoryAllocationService service;

    public InventoryAllocationController(InventoryAllocationService service) {
        this.service = service;
    }

    @PostMapping("/{lotId}/allocations")
    public InventoryAllocation allocate(@PathVariable("lotId") long lotId,
                                        @Valid @RequestBody AllocationRequest request,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.allocate(lotId, request.orderId(), jwt.getSubject(), request.packets());
    }
}