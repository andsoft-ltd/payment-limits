package com.dj.limits;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.UnsupportedEncodingException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class PaymentLimitsIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private Clock clock;

    private UUID accountId;

    @BeforeEach
    void setUp() {
        when(clock.getZone()).thenReturn(ZoneId.of("Europe/London"));
        setTime("2026-12-30T10:00:00Z");
        accountId = UUID.randomUUID();
    }

    @Test
    void parallelRequestsNeverExceedTheLimit() throws Exception {
        setLimit(accountId, "1000");

        var statuses = inParallel(20, i -> reserve(accountId, reference(), "100"));

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(10);
        assertThat(statuses).filteredOn(status -> status == 422).hasSize(10);
        assertUsedAndRemaining("1000.00", "0.00");
    }

    @Test
    void parallelRepeatsOfOneReferenceReserveOnce() throws Exception {
        setLimit(accountId, "1000");
        var reference = reference();

        var statuses = inParallel(10, i -> reserve(accountId, reference, "100"));

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == 200).hasSize(9);
        assertUsedAndRemaining("100.00", "900.00");
    }

    @Test
    void parallelUseOfOneReferenceByDifferentAccountsReservesOnce() throws Exception {
        var accounts = List.of(accountId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        accounts.forEach(account -> setLimit(account, "1000"));
        var reference = reference();

        var statuses = inParallel(accounts.size(), i -> reserve(accounts.get(i), reference, "100"));

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(3);
    }

    @Test
    void limitCanBeChanged() {
        setLimit(accountId, "1000");
        reserve(accountId, reference(), "400");
        setLimit(accountId, "500");

        assertUsedAndRemaining("400.00", "100.00");
        assertProblem(reserve(accountId, reference(), "100.01"), 422, "Daily limit exceeded");
        assertThat(reserve(accountId, reference(), "100")).hasStatus(201);
    }

    @Test
    void usedAmountResetsAtMidnightInLondon() {
        setLimit(accountId, "1000");
        setTime("2026-07-01T22:59:59Z");
        assertThat(reserve(accountId, reference(), "1000")).hasStatus(201);
        assertThat(reserve(accountId, reference(), "1")).hasStatus(422);

        setTime("2026-07-01T23:00:00Z");

        assertUsedAndRemaining("0.00", "1000.00");
        assertThat(reserve(accountId, reference(), "1000")).hasStatus(201);
    }

    @Test
    void releaseAfterMidnightCreditsTheDayOfTheReservation() {
        setLimit(accountId, "1000");
        setTime("2026-12-30T23:59:00Z");
        var yesterdayId = idOf(reserve(accountId, reference(), "300"));
        setTime("2026-12-31T00:01:00Z");
        reserve(accountId, reference(), "200");

        assertThat(release(yesterdayId)).hasStatus(200);

        assertUsedAndRemaining("200.00", "800.00");
        setTime("2026-12-30T23:59:30Z");
        assertUsedAndRemaining("0.00", "1000.00");
    }

    @Test
    void duplicateReferenceReturnsTheOriginalReservation() {
        setLimit(accountId, "1000");
        var reference = reference();
        var first = reserve(accountId, reference, "100");
        var second = reserve(accountId, reference, "100.00");

        assertThat(first).hasStatus(201);
        assertThat(second).hasStatus(200);
        assertThat(bodyOf(second)).isEqualTo(bodyOf(first));
        assertUsedAndRemaining("100.00", "900.00");
    }

    @Test
    void duplicateReferenceWithDifferentDetailsReturns409() {
        var otherAccount = UUID.randomUUID();
        setLimit(accountId, "1000");
        setLimit(otherAccount, "1000");
        var reference = reference();
        reserve(accountId, reference, "100");

        assertProblem(reserve(accountId, reference, "200"), 409, "Payment reference conflict");
        assertProblem(reserve(otherAccount, reference, "100"), 409, "Payment reference conflict");
    }

    @Test
    void doubleReleaseGivesTheAmountBackOnce() throws Exception {
        setLimit(accountId, "1000");
        reserve(accountId, reference(), "300");
        var id = idOf(reserve(accountId, reference(), "200"));

        var statuses = inParallel(2, i -> release(id));

        assertThat(statuses).containsOnly(200);
        assertThat(release(id)).hasStatus(200).bodyJson().extractingPath("$.data.status").isEqualTo("RELEASED");
        assertUsedAndRemaining("300.00", "700.00");
    }

    @Test
    void unknownAccountOrReservationReturns404() {
        assertProblem(mvc.get().uri("/api/v1/limits/{id}", accountId).exchange(), 404, "Account not found");
        assertProblem(reserve(accountId, reference(), "100"), 404, "Account not found");
        assertProblem(release(UUID.randomUUID().toString()), 404, "Reservation not found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "10.001", "null"})
    void invalidAmountReturns400(String amount) {
        assertProblem(reserve(accountId, reference(), amount), 400, "Validation failed");
        assertProblem(putLimit(accountId, amount), 400, "Validation failed");
    }

    @Test
    void unknownFieldReturns400() {
        var body = """
                {"accountId":"%s","paymentReference":"%s","amount":100,"currency":"EUR"}
                """.formatted(accountId, reference());

        assertProblem(postReservation(body), 400, "Bad Request");
    }

    private void setTime(String instant) {
        when(clock.instant()).thenReturn(Instant.parse(instant));
    }

    private void setLimit(UUID account, String dailyLimit) {
        assertThat(putLimit(account, dailyLimit)).hasStatus(200);
    }

    private MvcTestResult putLimit(UUID account, String dailyLimit) {
        return mvc.put().uri("/api/v1/limits/{id}", account)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dailyLimit\":%s}".formatted(dailyLimit))
                .exchange();
    }

    private MvcTestResult reserve(UUID account, String reference, String amount) {
        return postReservation("""
                {"accountId":"%s","paymentReference":"%s","amount":%s}
                """.formatted(account, reference, amount));
    }

    private MvcTestResult postReservation(String body) {
        return mvc.post().uri("/api/v1/reservations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }

    private MvcTestResult release(String id) {
        return mvc.post().uri("/api/v1/reservations/{id}/release", id).exchange();
    }

    private void assertUsedAndRemaining(String used, String remaining) {
        var body = bodyOf(mvc.get().uri("/api/v1/limits/{id}", accountId).exchange());
        assertThat(JsonPath.<String>read(body, "$.data.usedToday")).isEqualTo(used);
        assertThat(JsonPath.<String>read(body, "$.data.remaining")).isEqualTo(remaining);
    }

    private static void assertProblem(MvcTestResult result, int status, String title) {
        assertThat(result).hasStatus(status)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo(title);
    }

    private static List<Integer> inParallel(int count, IntFunction<MvcTestResult> request) throws Exception {
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(count)) {
            var futures = new ArrayList<Future<Integer>>();
            for (int i = 0; i < count; i++) {
                int index = i;
                futures.add(executor.submit(() -> {
                    start.await();
                    return request.apply(index).getResponse().getStatus();
                }));
            }
            start.countDown();

            var statuses = new ArrayList<Integer>();
            for (var future : futures) {
                statuses.add(future.get());
            }
            return statuses;
        }
    }

    private static String idOf(MvcTestResult result) {
        return JsonPath.read(bodyOf(result), "$.data.id");
    }

    private static String bodyOf(MvcTestResult result) {
        try {
            return result.getResponse().getContentAsString();
        } catch (UnsupportedEncodingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String reference() {
        return "PAY-" + UUID.randomUUID();
    }
}
