package com.testcoin.demo.controller;

import com.testcoin.demo.model.TExchangeRate;
import com.testcoin.demo.model.TUser;
import com.testcoin.demo.model.TWallet;
import com.testcoin.demo.repository.TExchangeRateRepository;
import com.testcoin.demo.repository.TUserRepository;
import com.testcoin.demo.repository.TWalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The Angular and Android apps depend on these exact field names. */
@SpringBootTest
class ApiJsonContractTest {

    private static final String[] USER_FIELDS = {"id", "fullName", "address", "postal", "city", "coinValue"};
    private static final String[] WALLET_FIELDS = {"id", "idUser", "coinToken", "countTimeStamp"};
    private static final String[] RATE_FIELDS = {"id", "excRateDate", "excRateEur", "excRateUsd", "excRateGbp"};

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private TUserRepository userRepository;
    @Autowired
    private TWalletRepository walletRepository;
    @Autowired
    private TExchangeRateRepository exchangeRateRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void users() throws Exception {
        TUser user = userRepository.findAll().getFirst();

        mockMvc.perform(get("/api/coin/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].keys()", containsInAnyOrder(USER_FIELDS)));
        mockMvc.perform(get("/api/coin/users/" + user.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys()", containsInAnyOrder(USER_FIELDS)))
                .andExpect(jsonPath("$.id").value(user.getId()))
                .andExpect(jsonPath("$.fullName").value(user.getFullName()))
                .andExpect(jsonPath("$.address").value(user.getAddress()))
                .andExpect(jsonPath("$.postal").value(user.getPostal()))
                .andExpect(jsonPath("$.city").value(user.getCity()))
                .andExpect(jsonPath("$.coinValue").value(0.0));
    }

    @Test
    void wallets() throws Exception {
        List<TWallet> wallets = walletRepository.findByIdUser(1);
        TWallet wallet = wallets.getFirst();
        String byId = "$[?(@.id == " + wallet.getId() + ")]";

        mockMvc.perform(get("/api/coin/wallets").param("idUser", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(wallets.size()))
                .andExpect(jsonPath("$[0].keys()", containsInAnyOrder(WALLET_FIELDS)))
                .andExpect(jsonPath(byId + ".idUser").value(1))
                .andExpect(jsonPath(byId + ".coinToken").value(wallet.getCoinToken()));
    }

    @Test
    void walletDetails() throws Exception {
        List<TWallet> wallets = walletRepository.findByIdUser(1);
        TWallet latest = wallets.stream().max(Comparator.comparing(TWallet::getCountTimeStamp)).orElseThrow();

        mockMvc.perform(get("/api/coin/wallets/details").param("idUser", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys()", containsInAnyOrder("wallets", "totalWorth", "lastPurchase")))
                .andExpect(jsonPath("$.wallets.length()").value(wallets.size()))
                .andExpect(jsonPath("$.wallets[0].keys()", containsInAnyOrder(WALLET_FIELDS)))
                .andExpect(jsonPath("$.totalWorth").value((double) wallets.size()))
                .andExpect(jsonPath("$.lastPurchase.keys()", containsInAnyOrder(WALLET_FIELDS)))
                .andExpect(jsonPath("$.lastPurchase.id").value(latest.getId()));
    }

    @Test
    void walletDetailsWithoutWallets() throws Exception {
        mockMvc.perform(get("/api/coin/wallets/details").param("idUser", "999999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wallets.length()").value(0))
                .andExpect(jsonPath("$.totalWorth").value(0.0))
                .andExpect(jsonPath("$.lastPurchase").value((Object) null));
    }

    @Test
    void exchangeRates() throws Exception {
        LocalDate today = LocalDate.now();
        TExchangeRate rate = exchangeRateRepository.findByExcRateDateBetween(today, today).getFirst();

        mockMvc.perform(get("/api/coin/exchange-rates")
                        .param("dateFrom", today.toString()).param("dateTo", today.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].keys()", containsInAnyOrder(RATE_FIELDS)))
                .andExpect(jsonPath("$[0].id").value(rate.getId()))
                .andExpect(jsonPath("$[0].excRateDate").value(today.toString()))
                .andExpect(jsonPath("$[0].excRateEur").value(rate.getExcRateEur()))
                .andExpect(jsonPath("$[0].excRateUsd").value(rate.getExcRateUsd()))
                .andExpect(jsonPath("$[0].excRateGbp").value(rate.getExcRateGbp()));
        mockMvc.perform(get("/api/coin/exchange-rates-paginated")
                        .param("dateFrom", today.minusDays(9).toString()).param("dateTo", today.toString())
                        .param("page", "1").param("size", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(4))
                .andExpect(jsonPath("$.content[0].keys()", containsInAnyOrder(RATE_FIELDS)))
                .andExpect(jsonPath("$.totalElements").value(10))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.size").value(4))
                .andExpect(jsonPath("$.number").value(1));
    }
}
