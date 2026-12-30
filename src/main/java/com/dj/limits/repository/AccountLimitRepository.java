package com.dj.limits.repository;

import com.dj.limits.entity.AccountLimit;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface AccountLimitRepository extends JpaRepository<AccountLimit, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from AccountLimit l where l.accountId = :accountId")
    Optional<AccountLimit> findForUpdate(UUID accountId);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO account_limit (account_id, daily_limit)
            VALUES (:accountId, :dailyLimit)
            ON CONFLICT (account_id) DO UPDATE SET daily_limit = EXCLUDED.daily_limit
            """)
    void upsert(UUID accountId, BigDecimal dailyLimit);
}
