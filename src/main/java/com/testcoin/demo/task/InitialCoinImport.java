package com.testcoin.demo.task;

import com.testcoin.demo.model.Role;
import com.testcoin.demo.model.TExchangeRate;
import com.testcoin.demo.model.TUser;
import com.testcoin.demo.model.TWallet;
import com.testcoin.demo.repository.TExchangeRateRepository;
import com.testcoin.demo.repository.TUserRepository;
import com.testcoin.demo.repository.TWalletRepository;
import com.testcoin.demo.security.BcryptLimit;
import com.testcoin.demo.service.InitialCoinService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Fills the empty in-memory database at startup, before the web server accepts requests. */
@Service
public class InitialCoinImport implements SmartLifecycle {

    private static final int THREAD_POOL_SIZE = 10;

    private static final Logger log = LoggerFactory.getLogger(InitialCoinImport.class);


    private final InitialCoinService initialCoinService;
    private final TUserRepository tUserRepository;
    private final TWalletRepository tWalletRepository;
    private final TExchangeRateRepository tExchangeRateRepository;
    private final PasswordEncoder passwordEncoder;
    private final String demoPassword;
    private volatile boolean started;

    public InitialCoinImport(InitialCoinService initialCoinService, TUserRepository tUserRepository,
                             TWalletRepository tWalletRepository, TExchangeRateRepository tExchangeRateRepository,
                             PasswordEncoder passwordEncoder, @Value("${app.demo.password:}") String demoPassword) {
        if (BcryptLimit.isExceededBy(demoPassword)) {
            throw new IllegalStateException("DEMO_USER_PASSWORD must be at most " + BcryptLimit.MAX_BYTES + " bytes long.");
        }
        this.initialCoinService = initialCoinService;
        this.tUserRepository = tUserRepository;
        this.tWalletRepository = tWalletRepository;
        this.tExchangeRateRepository = tExchangeRateRepository;
        this.passwordEncoder = passwordEncoder;
        this.demoPassword = demoPassword;
    }

//    @PostConstruct
//    public void init() {
//
//    }

    @Override
    public void start() {
        initialDataImport();
        started = true;
    }

    /** Nothing to stop. The import stays marked as running, so a context restart doesn't repeat it. */
    @Override
    public void stop() {
    }

    @Override
    public boolean isRunning() {
        return started;
    }

    /** The web server starts in a much later phase. */
    @Override
    public int getPhase() {
        return 0;
    }

    public void initialDataImport() {

        // Run data loading in a separate thread pool
        ExecutorService executor = Executors.newFixedThreadPool(THREAD_POOL_SIZE);

        // Fake data generation tasks
        List<Runnable> tasks = new ArrayList<>();

        tasks.add(this::generateUsers);
        tasks.add(this::generateWallets);
        tasks.add(this::generateExchangeRates);

        // Initialize CountDownLatch with the number of tasks
        CountDownLatch latch = new CountDownLatch(tasks.size());

        // Submit each task to the thread pool
        for (Runnable task : tasks) {
            executor.submit(() -> {
                try {
                    task.run();
                } catch (RuntimeException e) {
                    log.error("Initial data import task failed", e);
                } finally {
                    latch.countDown(); // Decrement latch count when the task is done
                }
            });
        }

        try {
            latch.await(); // Wait for all tasks to complete
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        executor.shutdown(); // Shutdown the executor

    }



    private void generateUsers() {
        if (demoPassword.isBlank()) {
            log.info("DEMO_USER_PASSWORD is not set, so the demo users can't log in.");
        }
        for (int i = 0; i < 3; i++) {
            TUser user = initialCoinService.getUser();
            user.setEmail(i == 0 ? "admin@example.com" : "user" + (i + 1) + "@example.com");
            user.setRole(i == 0 ? Role.ADMIN : Role.USER);
            user.setPasswordHash(demoPassword.isBlank() ? null : passwordEncoder.encode(demoPassword));
            tUserRepository.save(user);
        }
    }

    private void generateWallets() {
        for (int i = 0; i < 3; i++) { // Generate 500 wallets
            Set<TWallet> wallets = initialCoinService.getWallet(i + 1);
            tWalletRepository.saveAll(wallets);
        }
    }

    private void generateExchangeRates() {
        LocalDate fromDate = LocalDate.now().minusYears(2); // Last 2 years
        LocalDate toDate = LocalDate.now();
        Set<TExchangeRate> rates = initialCoinService.getExchangeRates(fromDate, toDate);
        tExchangeRateRepository.saveAll(rates);
    }


}
