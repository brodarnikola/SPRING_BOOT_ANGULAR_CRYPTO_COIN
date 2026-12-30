# TestCoin

Demo crypto app: users, their wallets, and EUR/USD/GBP exchange rates.

- Backend: Spring Boot 4, Java 21, Maven, in-memory H2. Code in `src/main/java/com/testcoin/demo`.
- Web: Angular 18 standalone components in `frontend/angular/coin-crypto-project`.
- Android: Kotlin/Compose app in `frontend/android/Coin_Crypto_project`. It uses the same API.
- `TestCoin/`: Bruno API requests.

## Commands

From the repository root:

- Run backend (port 9000): `./mvnw spring-boot:run`
- Backend tests without a browser: `./mvnw test -Dtest='!HomePageSeleniumTest'`
- Selenium test: start the Angular app first, then `./mvnw test -Dtest=HomePageSeleniumTest`

Use `./mvnw`, not a global `mvn`, so everyone gets the same Maven version. Run it with Java 21.

From `frontend/angular/coin-crypto-project`:

- Run web app (port 4200): `npm start`
- Build: `npm run build`
- Tests: `npm test -- --watch=false --browsers=ChromeHeadless`

## Things to know

- All data is random and regenerated at startup by `InitialCoinImport`. Never assert on specific names or rates.
- Seeding runs in an executor that discards exceptions, so a failed import leaves an empty table with no log entry.
- Spring `page` parameters start at 0; page numbers shown to users start at 1.
- `src/main.ts` bootstraps the web app and holds its providers. `app.module.ts` and `app.config.ts` are unused.
- The API has no authentication: `SecurityConfig` permits every request.
- Changing an API response affects both the Angular models in `src/app/model` and the Android classes in `network/data`.

## Working rules

- Put business logic in `service`, not in controllers. Use constructor injection in new code.
- Add or update tests with each behaviour change, and run the tests for the side you changed before finishing.
- Keep API keys in environment variables on the backend. Never put them in Angular, Android or committed files.
- Ask before adding a dependency.
