package com.testcoin.demo.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.testcoin.demo.model.TExchangeRate;
import com.testcoin.demo.repository.TExchangeRateRepository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ExchangeRateService {

    private final TExchangeRateRepository tExchangeRateRepository;

    public ExchangeRateService(TExchangeRateRepository tExchangeRateRepository) {
        this.tExchangeRateRepository = tExchangeRateRepository;
    }

    public Set<TExchangeRate> getExchangeRates(LocalDate dateFrom, LocalDate dateTo) {
        Set<TExchangeRate> exchangeRates = new HashSet<>(tExchangeRateRepository.findByExcRateDateBetween(dateFrom, dateTo));
        return exchangeRates.stream()
                .sorted(Comparator.comparing(TExchangeRate::getExcRateDate).reversed())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public Page<TExchangeRate> getPaginatedExchangeRates(LocalDate dateFrom, LocalDate dateTo, Pageable pageable) {
        return tExchangeRateRepository.findAllByExcRateDateBetweenOrderByExcRateDateDesc(dateFrom, dateTo, pageable);
    }
}
