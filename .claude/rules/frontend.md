---
paths:
  - "frontend/angular/coin-crypto-project/src/**"
---

# Frontend rules (Angular)

These apply to new code and to code you are already changing. Don't refactor unrelated code to match; mention it instead.

## 1. Tokens

- Never save a token in `localStorage`, `sessionStorage`, IndexedDB or a cookie written by JavaScript. Any script on the page can read those, so one XSS bug is enough to steal it.
- Keep the access token only in memory, in a private field of the auth service. After a page reload, get a new one from `/api/coin/auth/refresh`.
- The refresh token stays in the HttpOnly cookie set by the backend. Never return it in JSON or try to read it in Angular.
- Send `withCredentials: true` only to `/api/coin/auth/*`, and never send an `Authorization` header there.
- Send the access token only to our own API, never to another host.
- Run one refresh at a time and let other requests wait for it. Reusing an old refresh token ends the login session.
- Never log a token or put it in a URL.

## 2. XSS

- Show data with `{{ }}` or property binding, which Angular escapes or sanitizes.
- Don't use `bypassSecurityTrust...`, or write HTML through `nativeElement.innerHTML` or `document.write`.
