package com.testcoin.demo.service;

import com.testcoin.demo.model.response.ExchangeRateResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ExchangeRateServiceTest {

    @Autowired
    private ExchangeRateService exchangeRateService;

    @Test
    void paginatedRatesAreNewestFirstAcrossPages() {
        LocalDate from = LocalDate.now().minusYears(1);
        LocalDate to = LocalDate.now();

        List<LocalDate> dates = new ArrayList<>();
        for (int page = 0; page < 2; page++) {
            exchangeRateService.getPaginatedExchangeRates(from, to, PageRequest.of(page, 30))
                    .map(ExchangeRateResponse::excRateDate)
                    .forEach(dates::add);
        }

        assertThat(dates).hasSize(60).doesNotHaveDuplicates();
        assertThat(dates).isSortedAccordingTo(Comparator.reverseOrder());
    }
}
