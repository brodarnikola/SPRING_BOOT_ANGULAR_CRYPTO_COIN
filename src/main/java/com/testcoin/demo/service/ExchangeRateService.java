package com.testcoin.demo.service;

import com.testcoin.demo.model.response.ExchangeRateResponse;
import com.testcoin.demo.repository.TExchangeRateRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
public class ExchangeRateService {

    private final TExchangeRateRepository tExchangeRateRepository;

    public ExchangeRateService(TExchangeRateRepository tExchangeRateRepository) {
        this.tExchangeRateRepository = tExchangeRateRepository;
    }

    public List<ExchangeRateResponse> getExchangeRates(LocalDate dateFrom, LocalDate dateTo) {
        return tExchangeRateRepository.findByExcRateDateBetween(dateFrom, dateTo).stream()
                .map(ExchangeRateResponse::from)
                .sorted(Comparator.comparing(ExchangeRateResponse::excRateDate).reversed())
                .toList();
    }

    public Page<ExchangeRateResponse> getPaginatedExchangeRates(LocalDate dateFrom, LocalDate dateTo, Pageable pageable) {
        return tExchangeRateRepository.findAllByExcRateDateBetweenOrderByExcRateDateDesc(dateFrom, dateTo, pageable)
                .map(ExchangeRateResponse::from);
    }
}
