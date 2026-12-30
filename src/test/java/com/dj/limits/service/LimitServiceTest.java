package com.dj.limits.service;

import com.dj.limits.entity.AccountLimit;
import com.dj.limits.entity.ReservationStatus;
import com.dj.limits.exception.AccountLimitNotFoundException;
import com.dj.limits.repository.AccountLimitRepository;
import com.dj.limits.repository.ReservationRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LimitServiceTest {

    private static final UUID ACCOUNT_ID = UUID.fromString("5b1d0c7e-8f2a-4c1b-9e6d-2a7f4b8c9d10");
    private static final LocalDate TODAY = LocalDate.of(2026, 7, 2);

    @Mock
    private AccountLimitRepository limits;

    @Mock
    private ReservationRepository reservations;

    private LimitService service;

    @BeforeEach
    void setUp() {
        var justAfterLondonMidnight = Instant.parse("2026-07-01T23:00:00Z");
        service = new LimitService(limits, reservations,
                Clock.fixed(justAfterLondonMidnight, ZoneId.of("Europe/London")));
    }

    @Test
    void returnsLimitUsedAndRemainingForTheLondonDay() {
        givenLimit("1000.00");
        givenUsedToday("250.50");

        var response = service.getLimit(ACCOUNT_ID);

        assertThat(response.date()).isEqualTo(TODAY);
        assertThat(response.currency()).isEqualTo("GBP");
        assertThat(response.dailyLimit()).isEqualTo("1000.00");
        assertThat(response.usedToday()).isEqualTo("250.50");
        assertThat(response.remaining()).isEqualTo("749.50");
    }

    @Test
    void usedIsZeroWhenNothingIsReserved() {
        givenLimit("1000.00");
        when(reservations.sumAmount(ACCOUNT_ID, TODAY, ReservationStatus.RESERVED)).thenReturn(Optional.empty());

        var response = service.getLimit(ACCOUNT_ID);

        assertThat(response.usedToday()).isEqualTo("0.00");
        assertThat(response.remaining()).isEqualTo("1000.00");
    }

    @Test
    void remainingIsZeroWhenLimitIsLoweredBelowUsed() {
        givenUsedToday("300.00");

        var response = service.setLimit(ACCOUNT_ID, new BigDecimal("100"));

        verify(limits).upsert(ACCOUNT_ID, new BigDecimal("100"));
        assertThat(response.dailyLimit()).isEqualTo("100.00");
        assertThat(response.remaining()).isEqualTo("0.00");
    }

    @Test
    void throwsWhenAccountHasNoLimit() {
        when(limits.findById(ACCOUNT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getLimit(ACCOUNT_ID)).isInstanceOf(AccountLimitNotFoundException.class);
    }

    private void givenLimit(String dailyLimit) {
        when(limits.findById(ACCOUNT_ID))
                .thenReturn(Optional.of(new AccountLimit(ACCOUNT_ID, new BigDecimal(dailyLimit))));
    }

    private void givenUsedToday(String used) {
        when(reservations.sumAmount(ACCOUNT_ID, TODAY, ReservationStatus.RESERVED))
                .thenReturn(Optional.of(new BigDecimal(used)));
    }
}
