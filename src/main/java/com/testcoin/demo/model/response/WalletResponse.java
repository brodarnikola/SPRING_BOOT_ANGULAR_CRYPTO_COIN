package com.testcoin.demo.model.response;

import com.testcoin.demo.model.TWallet;

import java.time.LocalDateTime;

public record WalletResponse(int id, int idUser, String coinToken, LocalDateTime countTimeStamp) {

    public static WalletResponse from(TWallet wallet) {
        return new WalletResponse(wallet.getId(), wallet.getIdUser(), wallet.getCoinToken(), wallet.getCountTimeStamp());
    }
}
