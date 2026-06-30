package com.kirana.kiranaregister.Transaction.repository;

import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

@Repository
/**
 * FxRateRepository
 * ----------------
 *
 * This is an abstraction for fetching foreign exchange (FX) rates.
 *
 * Why this interface exists:
 * - We may want to fetch FX rates from different sources:
 *   - Redis cache
 *   - External API
 *   - Database
 *
 * By using an interface:
 * - The service layer does NOT care where the FX rate comes from
 * - We can easily swap implementations without changing business logic
 */
public interface FxRateRepository {
    Optional<BigDecimal> getFxRate(String from, String to);
    void saveFxRate(String from, String to, BigDecimal rate);
}
