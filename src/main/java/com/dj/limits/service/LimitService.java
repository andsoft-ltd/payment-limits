package com.dj.limits.service;

import com.dj.limits.dto.LimitResponse;
import com.dj.limits.entity.ReservationStatus;
import com.dj.limits.exception.AccountLimitNotFoundException;
import com.dj.limits.repository.AccountLimitRepository;
import com.dj.limits.repository.ReservationRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LimitService {

    private final AccountLimitRepository limits;
    private final ReservationRepository reservations;
    private final Clock clock;

    @Transactional
    public LimitResponse setLimit(UUID accountId, BigDecimal dailyLimit) {
        limits.upsert(accountId, dailyLimit);
        log.info("Daily limit set accountId={}", accountId);
        return response(accountId, dailyLimit);
    }

    public LimitResponse getLimit(UUID accountId) {
        var limit = limits.findById(accountId).orElseThrow(() -> new AccountLimitNotFoundException(accountId));
        return response(accountId, limit.getDailyLimit());
    }

    private LimitResponse response(UUID accountId, BigDecimal dailyLimit) {
        var today = LocalDate.now(clock);
        var usedToday = reservations.sumAmount(accountId, today, ReservationStatus.RESERVED).orElse(BigDecimal.ZERO);
        return LimitResponse.of(accountId, today, dailyLimit, usedToday);
    }
}
