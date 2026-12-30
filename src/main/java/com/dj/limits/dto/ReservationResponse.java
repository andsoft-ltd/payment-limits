package com.dj.limits.dto;

import com.dj.limits.entity.Reservation;
import com.dj.limits.entity.ReservationStatus;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        UUID accountId,
        String paymentReference,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
        String currency,
        ReservationStatus status,
        LocalDate reservationDate,
        Instant createdAt,
        Instant releasedAt) {

    public static ReservationResponse from(Reservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getAccountId(),
                reservation.getPaymentReference(),
                reservation.getAmount(),
                "GBP",
                reservation.getStatus(),
                reservation.getReservationDate(),
                reservation.getCreatedAt(),
                reservation.getReleasedAt());
    }
}
