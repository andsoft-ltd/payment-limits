package com.dj.limits.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record LimitResponse(
        UUID accountId,
        LocalDate date,
        String currency,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal dailyLimit,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal usedToday,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal remaining) {

    public static LimitResponse of(UUID accountId, LocalDate date, BigDecimal dailyLimit, BigDecimal usedToday) {
        var remaining = dailyLimit.subtract(usedToday).max(BigDecimal.ZERO);
        return new LimitResponse(accountId, date, "GBP",
                dailyLimit.setScale(2), usedToday.setScale(2), remaining.setScale(2));
    }
}
