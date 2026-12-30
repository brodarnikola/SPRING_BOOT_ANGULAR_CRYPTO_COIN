package com.testcoin.demo.model.response;

import java.util.List;

public record WalletDetailsResponse(List<WalletResponse> wallets, double totalWorth, WalletResponse lastPurchase) {
}
