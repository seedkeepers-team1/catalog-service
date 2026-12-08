package com.seedkeepers.catalogservice.lot;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public record NewLotRequest(
        @NotBlank @Size(max = 255) String variety,
        @NotNull @Positive Integer packets) {
}