package com.testcoin.demo.controller;

import com.testcoin.demo.model.response.WalletDetailsResponse;
import com.testcoin.demo.model.response.WalletResponse;
import com.testcoin.demo.repository.TWalletRepository;
import com.testcoin.demo.service.WalletService;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/coin")
public class WalletController {

    private final TWalletRepository tWalletRepository;
    private final WalletService walletService;

    public WalletController(TWalletRepository tWalletRepository, WalletService walletService) {
        this.tWalletRepository = tWalletRepository;
        this.walletService = walletService;
    }

    @GetMapping("/wallets")
    public ResponseEntity<List<WalletResponse>> getWallet(@RequestParam @Positive int idUser) {
        List<WalletResponse> wallets = tWalletRepository.findByIdUser(idUser).stream()
                .map(WalletResponse::from)
                .toList();
        return ResponseEntity.ok(wallets);
    }

    @GetMapping("/wallets/details")
    public ResponseEntity<WalletDetailsResponse> getWalletDetails(@RequestParam @Positive int idUser) {
        return ResponseEntity.ok(walletService.getWalletDetails(idUser));
    }
}
