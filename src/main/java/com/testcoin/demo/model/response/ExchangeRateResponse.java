package com.testcoin.demo.model.response;

import com.testcoin.demo.model.TExchangeRate;

import java.time.LocalDate;

public record ExchangeRateResponse(int id, LocalDate excRateDate, double excRateEur, double excRateUsd, double excRateGbp) {

    public static ExchangeRateResponse from(TExchangeRate rate) {
        return new ExchangeRateResponse(rate.getId(), rate.getExcRateDate(),
                rate.getExcRateEur(), rate.getExcRateUsd(), rate.getExcRateGbp());
    }
}
