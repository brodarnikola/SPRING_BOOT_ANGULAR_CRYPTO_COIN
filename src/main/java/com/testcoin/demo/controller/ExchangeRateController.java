package com.testcoin.demo.controller;

import com.testcoin.demo.model.response.ExchangeRateResponse;
import com.testcoin.demo.service.ExchangeRateService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/coin")
public class ExchangeRateController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ExchangeRateService exchangeRateService;

    public ExchangeRateController(
                                ExchangeRateService exchangeRateServiceParam) {
        exchangeRateService = exchangeRateServiceParam;
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/exchange-rates")
    public ResponseEntity<List<ExchangeRateResponse>> getExchangeRates(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {

        validateDateRange(dateFrom, dateTo);
        List<ExchangeRateResponse> exchangeRates = exchangeRateService.getExchangeRates(dateFrom, dateTo);
        return ResponseEntity.ok(exchangeRates);
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/exchange-rates-paginated")
    public ResponseEntity<Page<ExchangeRateResponse>> getPaginatedExchangeRates(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam @Min(0) int page,
            @RequestParam @Min(1) @Max(MAX_PAGE_SIZE) int size) {

        validateDateRange(dateFrom, dateTo);
        validateOffset(page, size);

        Pageable pageable = PageRequest.of(page, size);
        Page<ExchangeRateResponse> paginatedRates = exchangeRateService.getPaginatedExchangeRates(dateFrom, dateTo, pageable);
        return ResponseEntity.ok(paginatedRates);
    }

    private static void validateDateRange(LocalDate dateFrom, LocalDate dateTo) {
        if (dateFrom.isAfter(dateTo)) {
            throw badRequest("dateFrom must not be after dateTo.");
        }
    }

    private static void validateOffset(int page, int size) {
        // The database offset (page * size) has to fit in an int.
        if ((long) page * size > Integer.MAX_VALUE) {
            throw badRequest("page is out of range.");
        }
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}