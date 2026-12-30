package com.testcoin.demo.task;

import com.testcoin.demo.model.TUser;
import com.testcoin.demo.repository.TUserRepository;
import com.testcoin.demo.repository.TWalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class InitialCoinImportTest {

    @Autowired
    private TUserRepository userRepository;

    @Autowired
    private TWalletRepository walletRepository;

    @Test
    void startupImportCreatesUsersThatOwnWallets() {
        List<TUser> users = userRepository.findAll();

        assertThat(users).hasSize(3);
        assertThat(users).allSatisfy(user ->
                assertThat(walletRepository.findByIdUser(user.getId())).isNotEmpty());
    }
}
