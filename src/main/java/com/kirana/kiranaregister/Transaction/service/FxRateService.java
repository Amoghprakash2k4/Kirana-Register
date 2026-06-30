package com.kirana.kiranaregister.Transaction.service;

import com.kirana.kiranaregister.Transaction.exception.CurrencyConversionException;
import com.kirana.kiranaregister.Transaction.repository.FxRateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
/**
 * Service responsible for fetching, storing, and providing foreign exchange (FX) rates.
 *
 * <p>This service periodically pulls FX rates from an external API using USD as the base
 * currency and stores them in the database. It also exposes a method to compute the
 * conversion multiplier required to convert any supported currency into USD.</p>
 *
 * <p>All FX rates are stored with high precision to ensure accurate financial calculations.</p>
 */
public class FxRateService {

    /** External FX rates API endpoint (base currency = USD). */
    private static final String FX_API = "https://api.fxratesapi.com/latest?base=USD";

    /** Base currency used internally for all conversions. */
    private static final String BASE_CURRENCY = "USD";

    private final FxRateRepository fxRateRepository;

    /**
     * RestTemplate used to make external API calls.
     * Injected by Spring to allow mocking during unit tests.
     */
    private final RestTemplate restTemplate;

    /**
     * Scheduled job that refreshes all FX rates from the external API.
     *
     * <p>This method runs every 5 minutes and performs the following steps:</p>
     * <ol>
     * <li>Calls the external FX API to fetch the latest exchange rates.</li>
     * <li>Extracts the "rates" map from the API response.</li>
     * <li>Stores each currency's rate in the database using USD as the base currency.</li>
     * </ol>
     *
     * <p>Example stored value:</p>
     * <pre>
     * 1 USD = 1.7098001879 NZD
     * </pre>
     *
     * <p>Any errors during the fetch or persistence process are logged and do not
     * crash the application.</p>
     */
    @Scheduled(fixedRate = 5 * 60 * 1000) // Every 5 mins
    public void refreshAllFxRates() {
        try {
            // Uses the injected RestTemplate (Real in prod, Mock in tests)
            Map<String, Object> response = restTemplate.getForObject(FX_API, Map.class);

            if (response != null && response.containsKey("rates")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> rates = (Map<String, Object>) response.get("rates");

                for (Map.Entry<String, Object> entry : rates.entrySet()) {
                    String currency = entry.getKey();

                    // Store with high precision (e.g. 1.7098001879)
                    BigDecimal rate = new BigDecimal(entry.getValue().toString());

                    fxRateRepository.saveFxRate(BASE_CURRENCY, currency, rate);
                }
                log.info("FX Rates refreshed successfully.");
            }
        } catch (Exception e) {
            log.error("Failed to refresh FX rates: {}", e.getMessage());
        }
    }

    /**
     * Returns the multiplier required to convert an amount FROM the given currency TO USD.
     *
     * <p>The FX API provides rates in the form:</p>
     * <pre>
     * 1 USD = X {currency}
     * </pre>
     *
     * <p>To convert FROM a foreign currency TO USD, the inverse of the stored rate
     * is used:</p>
     *
     * <pre>
     * multiplier = 1 / rate
     * </pre>
     *
     * <p>Example:</p>
     * <pre>
     * API: 1 USD = 1.71 NZD
     * Inverse: 1 / 1.71 = 0.5847
     *
     * Amount in USD = Amount in NZD × 0.5847
     * </pre>
     *
     * @param fromCurrency the ISO currency code to convert from (e.g., "INR", "NZD", "EUR")
     * @return the conversion multiplier to obtain the USD value
     *
     * @throws CurrencyConversionException if the FX rate is missing or invalid (zero)
     */
    public BigDecimal getFxRate(String fromCurrency) {
        String currencyCode = fromCurrency.toUpperCase();

        // 1. If input is USD, no conversion needed (multiplier = 1.0)
        if (BASE_CURRENCY.equals(currencyCode)) {
            return BigDecimal.ONE;
        }

        // 2. Fetch stored rate: 1 USD = X {currency}
        BigDecimal rateUsdToCurrency = fxRateRepository
                .getFxRate(BASE_CURRENCY, currencyCode)
                .orElseThrow(() -> new CurrencyConversionException(
                        "FX rate not available for " + currencyCode
                ));

        // Safety check
        if (rateUsdToCurrency.compareTo(BigDecimal.ZERO) == 0) {
            throw new CurrencyConversionException("Invalid zero FX rate for " + currencyCode);
        }

        // 3. Return inverse (1 / rate) to convert FROM currency TO USD
        // Example: 98989 * (1 / 1.7098) = 57895.07
        return BigDecimal.ONE.divide(rateUsdToCurrency, MathContext.DECIMAL128);
    }
}