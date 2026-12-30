---
paths:
  - "src/**/*.java"
---

# Backend rules (Spring Boot)

These apply to new code and to code you are already changing. Some existing classes don't follow them yet. Don't refactor unrelated code to match; mention it instead.

## 1. Layers

- The default is controller → service → repository.
- A controller may call a repository directly only when the endpoint makes one repository call and does nothing else except map the result to a DTO or return 404.
- Add a service as soon as there is a calculation, a business rule, a second repository call or a write.

## 2. Dependency injection

- Use constructor injection with `private final` fields. Don't use `@Autowired` on fields, except in test classes.

## 3. DTOs

- Return DTO records from `model/response`, never JPA entities, including inside a `Page` or another DTO.
- Keep JSON field names unchanged when replacing an entity with a DTO, because the Angular and Android apps depend on them.
- Accept request DTO records from `model/request`, never entities, so a client can't set fields such as `id`.

## 4. Input

- Use typed parameters, such as `LocalDate` instead of `String` for dates.
- Never trust the client. Validate every request on the backend, even if Angular or Android already checks it.
- Mark request bodies `@Valid @RequestBody` and put Jakarta Validation constraints on the DTO fields:
  - `@NotBlank` for required text, `@NotNull` for other required values, `@NotEmpty` for collections.
  - `@Size` for a maximum length on all text, `@Min`/`@Max`/`@Positive` for numbers, `@Email` and `@Pattern` for formats.
  - `@Valid` on nested DTOs, otherwise their constraints are not checked.
- Use `@NotNull`, not `@NonNull`: `@NonNull` (Lombok, Spring) is not a validation constraint.
- Put constraints such as `@Min` directly on path and query parameters. Check rules that span several fields, such as a date range, in code.
- Limit page size to 100 and reject a start date after the end date.

## 5. Errors

- Handle API errors in `ApiExceptionHandler`, which returns `ProblemDetail`. Don't add a second `@RestControllerAdvice`.
- Never swallow an exception: handle it, rethrow it, or log it with its stack trace.
- Don't expose stack traces or internal messages in responses.

## 6. Money and rates

- Use `BigDecimal`, never `double` or `float`. Create it from a string or integer, not from a `double`.
- Give an explicit scale and `RoundingMode` when dividing or rounding. Compare with `compareTo`, not `equals`.

## 7. Entities

- Don't use Lombok `@Data` on entities. Use `@Getter` and `@Setter`, or handwritten accessors, but not both in one class.
- Don't set IDs that the database generates.

## 8. Tests

- Start every bug fix with a test that fails because of the bug.
- Test every new or changed endpoint for success and for invalid input.

## 9. Security

- New endpoints require authentication unless the user explicitly says they are public.
- Use method-level security: `@EnableMethodSecurity` on `SecurityConfig` and `@PreAuthorize` on the methods to protect. Keep the URL rules in `SecurityConfig` as well.
- Check ownership, not only the role: a user may read only their own wallets. Take the user's identity from the login, never from a request parameter such as `idUser`.
- `ApiExceptionHandler` must not turn `AccessDeniedException` or `AuthenticationException` into a 500. Rethrow them so Spring Security returns 401 or 403.
- Store passwords only as BCrypt hashes. Declare one `PasswordEncoder` bean that returns `new BCryptPasswordEncoder()`, call `encode` before saving and `matches` to check. Never compare hashes with `equals`, because each hash has its own salt.
- Never log a password or return it, or its hash, in a response. BCrypt uses at most 72 bytes, so reject longer passwords.
- Test each protected endpoint without a login (401), with the wrong user or role (403) and with the right one.
- `SecurityConfig` requires a login for everything except `/api/coin/auth/**`. Endpoints that accept a user ID are for admins; for the user's own data, add a `/me` endpoint and read the ID with `CurrentUser.id(jwt)`.
- Add every new endpoint to `ApiAccessTest`.

## 10. Rate limiting

- Limit the public API to 40 requests per minute per key. The key is the user's ID from the access token, or the client address if there is no login. Requests to `/api/coin/auth/**` and requests with an invalid token always count for the address.
- Over the limit, return 429 as `ProblemDetail` with a `Retry-After` header.
- This limit protects against overload and scraping, not password guessing. Keep the stricter `LoginAttemptLimiter` on login as well, and never replace it with the general limit.
- Never take the client address from `X-Forwarded-For` unless a trusted proxy sets it, because a client can fake that header to get a new key.
- Test that request 40 passes, request 41 gets 429, another key is unaffected, and requests pass again after the window. Use a fake `Clock`, not `sleep`.
