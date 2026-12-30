package com.testcoin.demo.service;

import com.testcoin.demo.model.response.WalletDetailsResponse;
import com.testcoin.demo.model.response.WalletResponse;
import com.testcoin.demo.repository.TWalletRepository;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
public class WalletService {

    private final TWalletRepository tWalletRepository;

    public WalletService(TWalletRepository tWalletRepository) {
        this.tWalletRepository = tWalletRepository;
    }

    public WalletDetailsResponse getWalletDetails(int idUser) {
        List<WalletResponse> wallets = tWalletRepository.findByIdUser(idUser).stream()
                .map(WalletResponse::from)
                .toList();
        WalletResponse lastPurchase = wallets.stream()
                .max(Comparator.comparing(WalletResponse::countTimeStamp))
                .orElse(null);

        double totalWorth = wallets.size(); // Each token is worth 1

        return new WalletDetailsResponse(wallets, totalWorth, lastPurchase);
    }
}
