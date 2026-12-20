# Constitution

Rules every task in this project must respect. Change them only on purpose.

## Purpose
A small OAuth 2.0 Identity Provider (Client Credentials and Authorization
Code flows) for functional and performance tests. Not for production.

## Definition of done
- The build passes, with its tests, on Java 21.
- Every new behaviour has at least one automated test.
- If the task changes how the IdP is started, configured or called, the
  README is updated and its examples still work.
- The user has checked the result; only the user moves a task to done.

## Conventions
- Java 21, Spring Boot 4, Maven; protocol logic comes from Spring
  Authorization Server, not from own code.
- Persistence with Spring Data JPA on H2; the schema stays readable from the
  H2 console.
- Configuration in `application.yml`, with defaults that work right after
  the first start.
- Seed clients and users are defined in one place and listed in the README.
- jidp's own web pages are plain HTML (and CSS if needed), no template
  engine or front-end framework. A small inline script is allowed only where
  a page must read values from its own URL (the demo callback page). Demo client apps run on their own server,
  in their own folder, and may use their own framework.

## Avoid
- Writing OAuth 2.0 endpoints, token formats or cryptography by hand.
- Dependencies outside Spring Boot and H2 without the user's approval.
- Production features (clustering, external databases, admin UIs) unless
  the user asks.
- Real secrets or personal data in the repository: seed data is fake.

## Changes
- 2026-12-06 (task010): the plain HTML rule now applies to jidp's own pages only; demo client apps on their own server (such as the Angular one) may use a framework.
- 2026-12-06 (task011): a small inline script is allowed in jidp pages that must read their own URL, for the demo callback page chosen by the user.
