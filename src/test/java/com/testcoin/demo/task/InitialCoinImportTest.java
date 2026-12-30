package com.testcoin.demo.task;

import com.testcoin.demo.model.TUser;
import com.testcoin.demo.repository.TUserRepository;
import com.testcoin.demo.repository.TWalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.SmartLifecycle;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class InitialCoinImportTest {

    @Autowired
    private TUserRepository userRepository;

    @Autowired
    private TWalletRepository walletRepository;

    @Autowired
    private InitialCoinImport initialCoinImport;

    @Test
    void importRunsBeforeTheServerAcceptsRequests() {
        assertThat((Object) initialCoinImport).isInstanceOfSatisfying(SmartLifecycle.class, lifecycle ->
                assertThat(lifecycle.getPhase()).isLessThan(WebServerApplicationContext.START_STOP_LIFECYCLE_PHASE));
    }

    @Test
    void rejectsDemoPasswordThatBcryptCannotHash() {
        assertThatThrownBy(() -> new InitialCoinImport(null, null, null, null, new BCryptPasswordEncoder(), "x".repeat(73)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DEMO_USER_PASSWORD");
    }

    @Test
    void startupImportCreatesUsersThatOwnWallets() {
        List<TUser> users = userRepository.findAll();

        assertThat(users).hasSize(3);
        assertThat(users).allSatisfy(user ->
                assertThat(walletRepository.findByIdUser(user.getId())).isNotEmpty());
    }
}
