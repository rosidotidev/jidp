# IdP in Java — high-level tasks and constitution proposal

Planning file for a small OAuth 2.0 Identity Provider (IdP) written in Java.
It is the trial project for the rs skills (`rs-tasks`, `rs-constitution`,
`rs-kanban`); it comes from task004 in `tasks-prj/dev/tasks-phase1.md`.

Everything marked **Proposal** is a suggestion that the user has not decided
yet. Everything marked **Decided** was chosen by the user.

## 1. What the IdP is

From the user's initial description (2026-12-06):

1. A Java 21 application built with Spring Boot 4.
2. Persistence with JPA and H2; H2 can also be queried from the H2 console.
3. It offers the OAuth 2.0 **Client Credentials** flow and **Authorization
   Code** flow.
4. It offers a plain HTML login form for the Authorization Code flow.
5. The database holds the client configuration (client id, client secret and
   whatever else the two flows need).
6. The user knows and uses OAuth 2.0 but is not an expert: choices should
   leave little to study.
7. It is not meant for production-like environments: it is for functional
   tests and performance tests.

## 2. Decisions so far

- **Decided** — OAuth engine: **Spring Authorization Server** (part of
  Spring Security 7 in Spring Boot 4). It already implements the standard
  endpoints (`/oauth2/authorize`, `/oauth2/token`, `/oauth2/jwks`,
  `/.well-known/openid-configuration`), so the project writes configuration
  and persistence, not protocol code.
- **Decided** — Access tokens are **signed JWTs (RS256)**; the public keys
  are published on the JWKS endpoint, so a resource server can validate a
  token without calling the IdP.
- **Decided** — Login users live in an **H2 table (JPA)**, with a few test
  users loaded at startup.

## 3. Proposals still to decide

Simple defaults to keep the study to a minimum. Each can be changed.

**Decided** (2026-12-06): the user accepted all proposals P1–P12, tasks T1–T9 and the constitution proposal. The tasks are in `tasks/tasks-jidp-01.md` (T1–T9 became task001–task009).

| # | Topic | Proposal | Why |
|---|-------|----------|-----|
| P1 | Build tool | Maven, with the Maven wrapper (`mvnw`) | Most common with Spring; no install needed. |
| P2 | H2 mode | File database `./data/jidp`, the only mode (changed by the user on 2026-12-06: no in-memory database) | Data must persist and be reachable from the H2 console. |
| P3 | Client storage | Own JPA entity `Client` behind Spring's `RegisteredClientRepository` | Meets point 5 with readable columns in the H2 console; Spring documents this pattern ("core services with JPA"). |
| P4 | Authorization storage (codes, issued tokens) | JPA too, behind `OAuth2AuthorizationService` | Everything visible in the H2 console. Alternative for performance runs: the in-memory service, chosen by a property. |
| P5 | PKCE | Supported; required for public clients, optional for confidential clients | It is the current best practice and Spring does it for free. |
| P6 | Refresh tokens | Issued only in the Authorization Code flow | Client Credentials does not need them (the client just asks again). |
| P7 | Consent screen | Off (the user logs in, the code is issued at once) | One page less to build; consent can be turned on per client later. |
| P8 | Signing key | RSA key generated at startup; optional fixed key from a file | Zero setup; a fixed key keeps tokens valid across restarts during long tests. |
| P9 | Login page | Static HTML file, no template engine; CSRF protection off for `/login` only | "Pure HTML" as asked; a static page cannot carry a CSRF token, and this is a test tool. |
| P10 | Password hashing | BCrypt by default; strength configurable (or `{noop}` for load tests) | BCrypt is slow by design: in a load test on `/oauth2/token` it would measure hashing, not the IdP. |
| P11 | Seed data | `data.sql` with 2 clients (one per flow) and 2 users, documented in the README | Ready to try right after the first start. |
| P12 | Client administration | None: clients are added with SQL (H2 console or `data.sql`) | No admin UI or API to build. |

## 4. High-level tasks

To be created with `rs-tasks` in the IdP project once the user agrees. The
order is the suggested working order; labels T1–T9 are placeholders, the
real IDs are assigned when the tasks are created.

### T1 — Project skeleton
Create a Spring Boot 4 project on Java 21 with the dependencies for web,
Spring Security with the Authorization Server, Spring Data JPA and H2. The
application starts, and `/.well-known/openid-configuration` answers.
**Done when**: the build passes; the app starts; the discovery URL returns
JSON.

### T2 — Persistence and H2 console
Configure H2 (mode as in P2), JPA and the H2 console. Create the entities
and tables for clients (client id, hashed secret, grant types, redirect
URIs, scopes, token lifetimes, PKCE flag) and users (username, hashed
password, roles, enabled), plus the seed data (P11).
**Done when**: the H2 console opens in the browser; the client and user
tables contain the seed rows.

### T3 — Clients read from the database
Implement the `RegisteredClientRepository` on top of the JPA client entity
(P3), so the Authorization Server reads its clients from H2. Store
authorizations as chosen in P4.
**Done when**: changing a client's scope in the H2 console changes what the
server accepts, without code changes.

### T4 — Client Credentials flow
Enable the Client Credentials grant for the seed client and issue signed
JWT access tokens (RS256, key as in P8) with the JWKS endpoint.
**Done when**: a `curl` call to `/oauth2/token` with the seed client returns
a JWT; the JWT validates against `/oauth2/jwks`; a wrong secret gets `401`.

### T5 — Users and HTML login form
Load login users from the H2 user table through a `UserDetailsService`, and
serve a plain HTML login page (P9) that Spring Security uses for form login.
Show a simple message on a failed login.
**Done when**: a seed user can log in through the page; a wrong password
shows the error message; no template engine is used.

### T6 — Authorization Code flow
Enable the Authorization Code grant with PKCE (P5), refresh tokens (P6) and
no consent screen (P7) for the seed client, using the login page from T5.
**Done when**: following the README steps in a browser plus one `curl`
call returns an access token and a refresh token; the refresh token returns
a new access token.

### T7 — Automated tests
Integration tests (Spring Boot Test + MockMvc) for both flows, the login
page and the main error cases (wrong secret, wrong redirect URI, unknown
client).
**Done when**: the tests run in the build and pass.

### T8 — Performance-test readiness
Make the settings that affect performance configurable and documented:
password hashing strength (P10), in-memory vs JPA authorization storage
(P4), H2 mode (P2), log level. Optionally, a small load-test script for
`/oauth2/token`.
**Done when**: the README lists the settings for a load test; one load run
on the token endpoint has been done and its result noted.
**Open question**: which load-test tool, if any (e.g. JMeter, k6, Gatling)?

### T9 — README for users of the IdP
How to build and start the app, the H2 console URL and login, the seed
clients and users, `curl`/browser examples for both flows, how to add a
client with SQL, and the "not for production" warning.
**Done when**: someone new can get a token for each flow following only the
README.

## 5. Constitution proposal

To be saved with `rs-constitution` in the IdP project (e.g.
`docs/constitution.md`) once the user agrees.

```markdown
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
- Web pages are plain HTML (and CSS if needed), no template engine or
  front-end framework.

## Avoid
- Writing OAuth 2.0 endpoints, token formats or cryptography by hand.
- Dependencies outside Spring Boot and H2 without the user's approval.
- Production features (clustering, external databases, admin UIs) unless
  the user asks.
- Real secrets or personal data in the repository: seed data is fake.
```
