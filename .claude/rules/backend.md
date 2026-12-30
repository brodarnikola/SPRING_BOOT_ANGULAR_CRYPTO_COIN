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

## 3. API responses

- Return DTO records from `model/response`, never JPA entities, including inside a `Page` or another DTO.
- Keep JSON field names unchanged when replacing an entity with a DTO, because the Angular and Android apps depend on them.

## 4. Input

- Use typed parameters, such as `LocalDate` instead of `String` for dates.
- Validate input at the controller. Limit page size to 100 and reject a start date after the end date.

## 5. Errors

- Handle API errors in one `@RestControllerAdvice` that returns `ProblemDetail`. Create it when first needed.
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
- `SecurityConfig` currently permits every request and there is no login, so any new endpoint is public. Until that changes, tell the user this when adding an endpoint.
