package com.dj.limits.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record ReservationRequest(
        @NotNull UUID accountId,
        @NotBlank @Size(max = 64) String paymentReference,
        @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount) {
}
