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
- A failed seeding task is logged but does not stop startup, so check the log if a table is empty.
- Spring `page` parameters start at 0; page numbers shown to users start at 1.
- `src/main.ts` bootstraps the web app and holds its providers. `app.module.ts` and `app.config.ts` are unused.
- Login is under `/api/coin/auth`: a JWT access token in the response and a rotating refresh token in an HttpOnly cookie. Using an old refresh token ends that login session.
- `SecurityConfig` still permits every request, but a request with an invalid or expired access token gets a 401 on any endpoint, including `/auth/refresh`. Don't send an `Authorization` header to `/auth/*`.
- Angular's login code is in `src/app/auth`. Its route guards only choose which page to show; the backend has to protect the data.
- Set `DEMO_USER_PASSWORD` to log in as `admin@example.com` or `user2@example.com`. Set `JWT_SECRET` to keep the signing key between restarts.
- Changing an API response affects both the Angular models in `src/app/model` and the Android classes in `network/data`.

## Working rules

- Follow `.claude/rules/backend.md` for all Java code.
- Follow `.claude/rules/frontend.md` for all Angular code.
- Add or update tests with each behaviour change, and run the tests for the side you changed before finishing.
- Keep API keys in environment variables on the backend. Never put them in Angular, Android or committed files.
- Ask before adding a dependency.
