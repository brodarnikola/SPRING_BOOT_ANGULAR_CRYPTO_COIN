package com.testcoin.demo.selenium;

import io.github.bonigarcia.wdm.WebDriverManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Requires the Angular app to be running at http://localhost:4200 (ng serve).
 */
class HomePageSeleniumTest {

	private ChromeDriver driver;

	@BeforeEach
	void openBrowser() {
		WebDriverManager.chromedriver().setup();
		driver = new ChromeDriver(new ChromeOptions().addArguments("--headless=new"));
	}

	@AfterEach
	void closeBrowser() {
		driver.quit();
	}

	@Test
	void homePageHasExpectedTitle() {
		driver.get("http://localhost:4200");

		assertThat(driver.getTitle()).isEqualTo("CoinCryptoProject");
	}
}
