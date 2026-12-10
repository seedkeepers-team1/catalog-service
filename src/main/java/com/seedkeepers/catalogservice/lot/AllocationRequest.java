package com.seedkeepers.catalogservice.lot;

import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AllocationRequest(
        @NotNull UUID orderId,
        @NotNull @Positive Integer packets) {
}