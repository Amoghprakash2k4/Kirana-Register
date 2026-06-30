package com.kirana.kiranaregister.transaction.service;

import com.kirana.kiranaregister.Transaction.exception.CurrencyConversionException;
import com.kirana.kiranaregister.Transaction.repository.FxRateRepository;
import com.kirana.kiranaregister.Transaction.service.FxRateService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The type Fx rate service test.
 */


/** Why This Test is Important

1. **No real API calls**: Tests run fast and don't depend on external services
        2. **Predictable**: Same mock data every time = consistent results
3. **Edge cases**: Can easily test error scenarios (API down, invalid data)
4. **Business logic focus**: Tests calculations (inverse rates) without database overhead

## Real-World Flow
```
User creates transaction in EUR
  ↓
Service calls getFxRate("EUR")
  ↓
Repository fetches USD→EUR rate from DB (e.g., 0.92)
  ↓
Service calculates inverse: 1/0.92 = 1.087 (EUR to USD)
        ↓
Transaction amount converted to USD for storage

 */
@ExtendWith(MockitoExtension.class)
class FxRateServiceTest {

    @Mock
    private FxRateRepository fxRateRepository;

    @Mock
    private RestTemplate restTemplate; // This will now be successfully injected

    @InjectMocks
    private FxRateService fxRateService;

    /**
     * Gets fx rate should return one when currency is usd.
     */
    @Test
    void getFxRate_ShouldReturnOne_WhenCurrencyIsUSD() {
        BigDecimal rate = fxRateService.getFxRate("USD");
        assertEquals(BigDecimal.ONE, rate);
    }

    /**
     * Gets fx rate should return inverse rate when currency is valid.
     */
    @Test
    void getFxRate_ShouldReturnInverseRate_WhenCurrencyIsValid() {
        String currency = "INR";
        BigDecimal dbRate = new BigDecimal("80.0");

        when(fxRateRepository.getFxRate("USD", "INR")).thenReturn(Optional.of(dbRate));

        BigDecimal result = fxRateService.getFxRate(currency);

        BigDecimal expected = BigDecimal.ONE.divide(dbRate, java.math.MathContext.DECIMAL128);
        assertEquals(expected, result);
    }

    /**
     * Gets fx rate should throw exception when rate not found.
     */
    @Test
    void getFxRate_ShouldThrowException_WhenRateNotFound() {
        when(fxRateRepository.getFxRate("USD", "ZXY")).thenReturn(Optional.empty());
        assertThrows(CurrencyConversionException.class, () -> fxRateService.getFxRate("XYZ"));
    }

    /**
     * Refresh all fx rates should save rates when api call succeeds.
     */
    @Test
    void refreshAllFxRates_ShouldSaveRates_WhenApiCallSucceeds() {
        // 1. Arrange
        Map<String, Object> mockResponse = new HashMap<>();
        Map<String, Object> rates = new HashMap<>();
        rates.put("INR", 83.50);
        rates.put("EUR", 0.92);
        mockResponse.put("rates", rates);

        // Mock the RestTemplate to return our specific data instead of calling the real API
        when(restTemplate.getForObject(anyString(), eq(Map.class))).thenReturn(mockResponse);

        // 2. Act
        fxRateService.refreshAllFxRates();

        // 3. Assert
        verify(fxRateRepository).saveFxRate(eq("USD"), eq("INR"), eq(new BigDecimal("83.5")));
        verify(fxRateRepository).saveFxRate(eq("USD"), eq("EUR"), eq(new BigDecimal("0.92")));
    }
}
