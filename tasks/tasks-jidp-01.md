# jidp — tasks

This file tracks the tasks requested or agreed for **jidp**, a small OAuth 2.0
Identity Provider in Java 21 / Spring Boot 4 for functional and performance
tests (not for production). The plan behind these tasks is
`examples/jidp/idp-java-with-tasks.md`.

Task IDs are sequential and permanent across all task files of this project.
Each task must be understandable on its own. Open questions are resolved with
the user while the task is worked on.

### [task001] (2026-12-06 12:41) Project skeleton

- **Status**: done (2026-12-06 12:52: approved by the user. Outcome: 2026-12-06: Spring Boot 4.2.0 project in `examples/jidp/`, package `com.example.jidp`, port 9000; `mvnw verify` passes; discovery returns JSON when the app runs and in `JidpApplicationTests`; a temporary placeholder client in `application.yml` lets the Authorization Server start until task003; README started)
- **Done**: 2026-12-06 12:52
- **Description**: create the jidp Spring Boot 4 application on Java 21, built with Maven and the Maven wrapper (`mvnw`), in `examples/jidp/`. Dependencies: Spring Web, Spring Security with Spring Authorization Server (part of Spring Security 7), Spring Data JPA and H2. The application starts and exposes the Authorization Server's discovery endpoint `/.well-known/openid-configuration`. No business code yet.
- **Done when**: `mvnw verify` passes; the application starts; `/.well-known/openid-configuration` returns JSON, and an automated test checks it.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: protocol logic comes from Spring Authorization Server, not from own code. Every task writes the automated tests for what it adds (constitution rule); task007 is only a final pass.

### [task002] (2026-12-06 12:41) Persistence, H2 console and seed data

- **Status**: done (2026-12-06 12:58: approved by the user. Outcome: 2026-12-06: JPA entities `Client` (`oauth_client`) and `AppUser` (`app_user`), seed data in `data.sql` (2 clients, 2 users, BCrypt-hashed, inserted only if missing), H2 console open at `/h2-console` without login; data in `./data/jidp.mv.db` - checked by hand: a row added and a scope changed survived a restart; tests in `SeedDataTests`; README updated. 2026-12-06, at the user's request: the file database is now the only mode, the `file-db` profile is gone, tests use their own file database in `target/test-db`)
- **Done**: 2026-12-06 12:58
- **Description**: in jidp (Java 21, Spring Boot 4, `examples/jidp/`), configure Spring Data JPA on H2 and enable the H2 web console. H2 runs in file mode (`./data/jidp`), so data survives a restart; there is no in-memory database (user decision, 2026-12-06). Create JPA entities and tables for: clients (client id, hashed client secret, grant types, redirect URIs, scopes, access/refresh token lifetimes, PKCE-required flag) and users (username, hashed password, roles, enabled). Load seed data from `data.sql`: two clients (one for Client Credentials, one for Authorization Code) and two users. Seed data is fake and defined in one place.
- **Done when**: the H2 console opens in the browser and lets you log in; the client and user tables contain the seed rows; the data is kept after a restart; an automated test checks that the seed clients and users are loaded.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: the schema must stay readable from the H2 console (plain column names, no serialized blobs where avoidable).

### [task003] (2026-12-06 12:41) Clients and authorizations read from the database

- **Status**: done (2026-12-06 13:06: approved by the user. Outcome: 2026-12-06: `JpaRegisteredClientRepository` reads clients from `oauth_client` at every request; `JpaOAuth2AuthorizationService` stores authorizations in `oauth_authorization` (JSON via Spring Security Jackson modules); property `jidp.authorization-store` = `jpa` (default) or `memory`; temporary placeholder client removed; checked by tests (`ClientAndAuthorizationStoreTests`, `InMemoryAuthorizationStoreTests`) and by hand with curl; README updated)
- **Done**: 2026-12-06 13:06
- **Description**: in jidp (Java 21, Spring Boot 4, Spring Authorization Server, `examples/jidp/`), implement Spring's `RegisteredClientRepository` on top of the JPA client entity, so the Authorization Server reads its clients from the H2 client table (the pattern Spring documents as "core services with JPA"). Also implement `OAuth2AuthorizationService` with JPA, so authorization codes and issued tokens are stored in H2 and visible in the console. A property in `application.yml` switches authorization storage to Spring's in-memory service, for performance runs.
- **Done when**: changing a client's scope in the H2 console changes what the server accepts, without code changes; after a token request, its authorization row is visible in the H2 console; with the in-memory property on, the server works and writes no authorization rows; automated tests check that a client is read from the database and that an authorization is stored.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: clients are managed only with SQL (H2 console or `data.sql`); no admin UI or API.

### [task004] (2026-12-06 12:41) Client Credentials flow with signed JWT

- **Status**: done (2026-12-06 13:12: approved by the user. Outcome: 2026-12-06: RS256 JWT via Spring AS; `JwkConfig` adds `jidp.jwk.key-file` (PEM PKCS#8, generated if missing, reused at the next start; empty = new key at every start); tests `ClientCredentialsFlowTests` (JWT signature checked against `/oauth2/jwks`, wrong secret 401) and `SigningKeyFileTests`; checked by hand with the jar: curl token, wrong secret 401, same key after restart; README updated)
- **Done**: 2026-12-06 13:12
- **Description**: in jidp (Java 21, Spring Boot 4, Spring Authorization Server, `examples/jidp/`), enable the OAuth 2.0 Client Credentials grant for the seed client stored in H2. Access tokens are JWTs signed with RS256; the public key is published on `/oauth2/jwks`. The RSA key is generated at startup by default; a property in `application.yml` can point to a fixed key file, so tokens stay valid across restarts during long tests. No refresh token in this flow.
- **Done when**: a `curl` call to `/oauth2/token` with the seed client's id and secret returns a JWT; the JWT signature validates against `/oauth2/jwks`; a wrong secret gets HTTP `401`; automated tests cover the token request, its JWT signature and the wrong secret.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: none.

### [task005] (2026-12-06 12:41) Users from H2 and plain HTML login form

- **Status**: done (2026-12-06 13:20: approved by the user. Outcome: 2026-12-06: `AppUserDetailsService` reads users from `app_user` (disabled users rejected); static `login.html`, `login-error.html` and `login.css` in `src/main/resources/static`, form posted to `/login` with CSRF off for `/login` only; Boot no longer generates a `user` password; `LoginTests` cover success, wrong password, unknown and disabled user, redirect to the page and no template engine on the classpath; README updated)
- **Done**: 2026-12-06 13:20
- **Description**: in jidp (Java 21, Spring Boot 4, `examples/jidp/`), load the login users from the H2 user table through a `UserDetailsService`, and serve a plain static HTML login page (HTML and CSS only, no template engine, no front-end framework) that Spring Security uses for form login in the Authorization Code flow. Because a static page cannot carry a CSRF token, CSRF protection is turned off for `/login` only. On a failed login the page shows a simple error message.
- **Done when**: a seed user can log in through the page; a wrong password shows the error message; the project has no template engine dependency; automated tests cover a successful and a failed login.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: password hashing is BCrypt by default; see task008 for making it configurable.

### [task006] (2026-12-06 12:41) Authorization Code flow with PKCE

- **Status**: done (2026-12-06 13:27: approved by the user. Outcome: 2026-12-06: Authorization Code with Spring AS for `ac-client`, login through the static page; PKCE optional for confidential clients and enforced already at `/oauth2/authorize` for public clients (`JpaRegisteredClientRepository` sets `requireProofKey` when the method is `none`); refresh and ID tokens issued; `AuthorizationCodeFlowTests` cover full flow with PKCE + refresh + userinfo, confidential client without PKCE, wrong redirect URI 400, public client must use PKCE, consent turned on per client (Spring AS default consent page); checked by hand with the jar and curl following the README steps; README updated)
- **Done**: 2026-12-06 13:27
- **Description**: in jidp (Java 21, Spring Boot 4, Spring Authorization Server, `examples/jidp/`), enable the OAuth 2.0 Authorization Code grant for the seed Authorization Code client stored in H2, using the plain HTML login page (task005). PKCE is required for public clients and optional for confidential clients. Refresh tokens are issued in this flow. There is no consent screen: after login the code is issued at once (consent can be turned on per client later). Access tokens are RS256 JWTs, as in task004.
- **Done when**: following the README steps (a browser for login plus one `curl` call to exchange the code) returns an access token and a refresh token; the refresh token returns a new access token; a wrong redirect URI is rejected; automated tests cover the full flow with PKCE, the refresh and the wrong redirect URI.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: none.

### [task007] (2026-12-06 12:41) Final pass on automated tests and error cases

- **Status**: done (2026-12-06 13:34: approved by the user. Outcome: 2026-12-06: new `ErrorCaseTests` (12 tests, seed clients and users) cover wrong client secret, unknown client, grant type not allowed, unsupported grant type, scope not allowed, wrong redirect URI at authorize and at token exchange, missing and wrong PKCE verifier, reused, expired and unknown authorization code, unknown refresh token; shared steps in `AuthorizationCodeSteps` and `TokenRequests`; `mvnw verify`: 34 tests, 0 failures)
- **Done**: 2026-12-06 13:34
- **Description**: in jidp (Java 21, Spring Boot 4, `examples/jidp/`), each earlier task already has its own automated tests (Spring Boot Test and MockMvc). This task is a final pass: review the whole test suite, fill gaps in the error cases (wrong client secret, wrong redirect URI, unknown client, wrong grant type, missing or wrong PKCE verifier, expired or reused authorization code), and make sure the tests are consistent and use the seed data.
- **Done when**: the listed error cases are all covered; the whole suite runs as part of `mvnw verify` and passes.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: none.

### [task008] (2026-12-06 13:36) Performance-test readiness

- **Status**: done (2026-12-06 13:38: closed by the user as won't fix, no work done)
- **Done**: 2026-12-06 13:38
- **Description**: in jidp (Java 21, Spring Boot 4, `examples/jidp/`), make the settings that affect performance configurable in `application.yml` and document them in the README: password hashing (BCrypt strength, or `{noop}` for load tests, because BCrypt is slow by design and would dominate `/oauth2/token` timings), authorization storage (JPA or in-memory), H2 mode (memory or file), log level. Then run one load test on `/oauth2/token` with the Client Credentials flow and note the result in the README.
- **Done when**: the README lists the settings to use for a load test; one load run on `/oauth2/token` has been done and its result is noted.
- **Supersedes**: none.
- **Open questions**: which load-test tool, if any (e.g. JMeter, k6, Gatling)?
- **Note**: none.

### [task009] (2026-12-06 13:40) README for users of jidp

- **Status**: done (2026-12-06 14:08: approved by the user. Outcome: 2026-12-06: README rewritten as the reference: build/run, endpoints, all seed clients and users, both flows, applications and login pages, admin API and apps, H2, SQL examples, configuration table, performance settings, not-for-production warning; URLs use 127.0.0.1; step-by-step recipes moved to HOWTO.md (task013); demo callback page now builds the curl URL from its own origin)
- **Done**: 2026-12-06 14:08
- **Description**: write `examples/jidp/README.md` for someone who wants to use jidp: how to build and start it, the H2 console URL and login, the seed clients and users, `curl` and browser examples for the Client Credentials and Authorization Code flows, how to add a client with SQL, the performance settings, and a clear "not for production" warning.
- **Done when**: someone new can get a token for each flow by following only the README.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: other tasks update the README when they change how jidp is started, configured or called; this task makes it complete and consistent.

### [task010] (2026-12-06 13:44) Angular "Hello jidp" demo client with login through jidp

- **Status**: done (2026-12-06 14:42: approved by the user. Outcome: 2026-12-06: Angular 22 app `clients/angular-hello` on `http://127.0.0.1:4201` (not 4200, used by the admin app; 127.0.0.1 because jidp refuses localhost), one page "Hello jidp" behind `loginGuard`, library `angular-auth-oidc-client`; seed public client `angular-hello` (PKCE) and user `hello-user`/`hello-password`; CORS allowed; specs check the page is not shown without login and the jidp login is started; README updated. Simplest choices: no user name, no logout. Not checked: the login in a real browser)
- **Done**: 2026-12-06 14:42
- **Description**: create a small Angular application, in its own folder under `examples/jidp/` and served by its own server (separate from jidp, e.g. the Angular dev server on `http://localhost:4200`). It has one page that shows "Hello jidp"; the page can be seen only after authenticating through jidp with the OAuth 2.0 Authorization Code flow with PKCE (jidp: Java 21, Spring Boot 4, Spring Authorization Server, plain HTML login page). An unauthenticated user who opens the page is sent to the jidp login and comes back to the page after logging in. On the jidp side: add a public seed client for the Angular app (no client secret, PKCE required, redirect URI of the Angular app) to `data.sql`, and allow the Angular app's origin (CORS) on the endpoints the browser calls (token, JWKS, discovery). Update `examples/jidp/README.md` with how to start the Angular app and try the login.
- **Done when**: opening the Angular page without being logged in leads to the jidp login page; after logging in with a seed user the page shows "Hello jidp"; at least one automated Angular test checks that the page is not shown without authentication; the README explains how to run it.
- **Supersedes**: none.
- **Open questions**: Answered: library `angular-auth-oidc-client`, also for task012 (user, 2026-12-06). Taken as proposed: folder `clients/angular-hello`, current Angular (22). Simplest choice, can change: no user name and no logout.
- **Note**: needs the Authorization Code flow with PKCE of task006. The constitution rule on plain HTML pages covers jidp's own pages only, not this demo client (changed for this task). Requires Node.js and npm on the machine.

### [task011] (2026-12-06 13:54) Demo callback page for the Authorization Code flow

- **Status**: done (2026-12-06 14:31: approved by the user. Outcome: 2026-12-06: `static/demo/callback.html` shows code, state or error and the curl command (inline script only to read the URL); `/demo/**` open without login; `ac-client` has the second redirect URI in `data.sql`, and the running `./data/jidp` row was updated by hand; constitution changed; tests `DemoCallbackPageTests` + `SeedDataTests`; `mvnw clean verify` 37 tests, 0 failures; checked with the jar and curl: login → demo page 200 → tokens; README updated. Not checked: how the page looks in a real browser)
- **Done**: 2026-12-06 14:31
- **Description**: in jidp (Java 21, Spring Boot 4, Spring Authorization Server, `examples/jidp/`), the Authorization Code flow ends with a redirect of the browser to the client's redirect URI; today the seed client `ac-client` only has `http://127.0.0.1:8080/callback`, where nothing listens, so the browser shows an error. Add a fake callback page served by jidp itself, `/demo/callback.html`, registered as a second redirect URI of `ac-client` (`http://127.0.0.1:9000/demo/callback.html`). The page shows the `code` and `state` it received (or the `error`) and the ready-to-copy `curl` command that exchanges the code for tokens. It is plain HTML and CSS with a small inline script to read its URL (constitution changed for this).
- **Done when**: following the README, after login the browser lands on the demo page, which shows the code and the curl command; that command returns the tokens; automated tests check that the page is served without login and that `ac-client` accepts the new redirect URI.
- **Supersedes**: none.
- **Open questions**: Answered: a page inside jidp rather than a small separate app on port 8080 (user, 2026-12-06).
- **Note**: the existing file database `./data/jidp` keeps the old `ac-client` row (seed rows are inserted only if missing), so the new redirect URI is also added to it once by hand.

### [task012] (2026-12-06 14:00) Angular admin app for jidp

- **Status**: done (2026-12-06 15:48: approved by the user. Outcome: 2026-12-06: admin API `/api/clients` and `/api/users` (list, add, change, delete; secrets/passwords write-only, stored bcrypt) only for access tokens with role ADMIN (`roles` claim added to user access tokens); CORS for `http://127.0.0.1:4200,4201` (`jidp.cors.allowed-origins`); seed public client `jidp-admin` and user `admin`/`admin-password`; Angular 22 app `clients/jidp-admin` on 127.0.0.1:4200 with `angular-auth-oidc-client` (approved by the user), own `loginGuard`; tests `AdminApiTests` (Java) and guard + API service specs (Vitest); checked with curl: admin token has roles ADMIN, API 200, cc token 403, no token 401. Not checked: the app in a real browser. No logout button)
- **Done**: 2026-12-06 15:48
- **Description**: an Angular app in `examples/jidp/clients/jidp-admin`, on its own server (`http://localhost:4200`), to manage jidp's clients and users instead of SQL. It logs in through jidp (Authorization Code + PKCE) with a default setup in `data.sql`: a public client `jidp-admin` and a user `admin` / `admin-password` with role `ADMIN`. jidp gets a small REST API for clients and users, usable only by `ADMIN` users.
- **Done when**: on a fresh start the admin app sends you to the jidp login and, after login as `admin`, lets you list, add, change and delete clients and users; a non-admin user cannot use the API; tests cover the API and the login guard.
- **Supersedes**: P12 in `idp-java-with-tasks.md` (no admin UI).
- **Open questions**: none.
- **Note**: needs Node.js and npm.

### [task013] (2026-12-06 14:04) How-to guide

- **Status**: done (2026-12-06 15:32: approved by the user. Outcome: 2026-12-06: `HOWTO.md` with recipes: start jidp, Client Credentials token, Authorization Code token, admin app, add an application with login page and users, Angular demo, H2 console, configuration. Not checked on a fresh machine)
- **Done**: 2026-12-06 15:32
- **Description**: `examples/jidp/HOWTO.md`: how to start jidp, configure it, use the H2 console, run both flows, use the admin app (task012) and set up an app's login and users (task014). Every task that changes these updates the guide.
- **Done when**: following the guide on a fresh machine you get a token and log into the admin app.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: none.

### [task014] (2026-12-06 14:08) Login page and users per application

- **Status**: done (2026-12-06 14:48: approved by the user. Outcome: 2026-12-06: `app_user.client_id` = the user's application; a user logs in only to its application, taken from the saved `/oauth2/authorize` request (`LoginApplication`, `AppUserDetailsService`); a login not coming from an authorization request is refused; login page `static/login/<client_id>.html` or default `/login.html` (`ApplicationLoginEntryPoint`); a browser logged in to another application must log in again (`ApplicationSwitchFilter`); seed apps `app1`/`app2` with own pages and users `app1-user`/`app2-user`, alice/bob assigned to `ac-client` (also in an existing DB, via `data.sql`); wrong password shows the shared `/login-error.html`; tests `ApplicationLoginTests` + updated login helpers; README and HOWTO ("Add an application") updated; checked with curl on a test instance)
- **Done**: 2026-12-06 14:48
- **Description**: each application (one OAuth client in `oauth_client`) can have its own login page and its own users. Login page: a static HTML file `login/<client_id>.html`; if missing, the default `/login.html` is used. Users: each user in `app_user` belongs to one application and can log in only to it. Seed data: two example apps, `app1` and `app2`, each with its own login page and users.
- **Done when**: app1 shows its login page and accepts only its users, the same for app2; an app1 user is refused on app2; tests cover it; the how-to guide explains how to add an app.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: none.

### [task015] (2026-12-06 14:30) Material 3 look for the Angular admin app

- **Status**: done (2026-12-06 16:02: approved by the user. Outcome: 2026-12-06: Angular Material 22 (M3) in `clients/jidp-admin`: violet/orange M3 theme, gradient toolbar with the logged-in user, coloured counters, tabs Clients/Users with search, tables with coloured chips and badges, add/edit dialogs (multi-selects, chip inputs, slide toggles), delete confirmation dialog, green/red snackbars, double-click to edit; icons and Roboto from Google Fonts; tests (5) and build pass; checked in Chrome: lists, edit dialog and save work)
- **Done**: 2026-12-06 16:02
- **Description**: restyle the Angular admin app `examples/jidp/clients/jidp-admin` (manages jidp's clients and users through the admin API, task012) with Angular Material 3: a nice, colourful, user-friendly UI (toolbar, tabs, tables, dialogs for add/edit, confirmations and messages as snackbars). Behaviour and API calls stay the same.
- **Done when**: the app uses Angular Material 3 components and a colourful M3 theme; list, add, change and delete of clients and users still work; the Angular tests and build pass.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: Angular Material is approved by the user (2026-12-06).

### [task016] (2026-12-06 15:44) Signing key registry: logical names assigned to applications

- **Status**: done (2026-12-06 16:38: approved by the user. Outcome: 2026-12-06: second version done: `signing_key` is now the registry (name, kid, key; no client id, no active flag), `oauth_client.signing_key` holds the logical name; several clients can share one entry/kid; client without a name gets an entry named after its client id (start-up, creation, first token); rename updates clients, used entry cannot be deleted (409); admin API `/api/keys` add/rename/delete, `ClientDto.signingKey`; admin app: registry tab with New/rename/delete, "Signing key" selector in the client dialog, logical name + kid in the Clients tab, rotate button removed; start-up migration of a first-version database (verified on a simulated old DB: active key becomes entry named after the client id keeping its kid, older keys become `<clientId>-<kid8>` unused entries); tests `SigningKeyTests` (5), `mvnw test` 58 tests, Angular 6 tests, build ok; README and HOWTO updated. Not checked: in a real browser (running jidp is the old build, needs restart); screenshots `asset/admin-02/03/08` show the old UI and `admin-04-new-key-confirm.png` is no longer used)
- **Done**: 2026-12-06 16:38
- **Description**: in jidp (`examples/jidp`, Spring Authorization Server), signing keys are kept in a **key registry**: each entry has a **logical name** (unique, e.g. `company-default`), its **`kid` value** and the RSA key (table `signing_key`: logical name, kid, private key, created at; no client id). In a client (table `oauth_client`, new column `signing_key` holding the logical name) the user chooses the **logical name**; tokens issued to that client are signed with that entry's key and carry its `kid`. Several clients can use the same logical name, so the same `kid`. The issuer and the JWKS URL stay the same (`http://127.0.0.1:9000/oauth2/jwks`), and the JWKS lists the public keys of all entries. A client without a logical name gets a new entry of its own named after its client id (at start-up, at creation, at its first token). Renaming an entry updates the clients that use it; an entry used by a client cannot be deleted. In the admin app (`clients/jidp-admin`): the Signing keys tab is the registry (list with logical name, kid and number of clients; add, rename, delete an unused entry); the client dialog has a "Signing key" selector showing the logical names; the Clients tab shows each client's logical name and kid. An existing database keeps its keys: each current key becomes an entry named after its client id, and every client keeps its current `kid`.
- **Done when**: two clients set to the same logical name get tokens with the same `kid`, verified against the single JWKS; a client set to another logical name gets that entry's `kid`; registry and assignments stay the same after a restart; an entry used by a client cannot be deleted; tests cover it; README and HOWTO updated.
- **Supersedes**: the single signing key of task004 (`jidp.jwk.key-file`); the first version of this task (one key per client, no logical names).
- **Open questions**: is the `kid` value generated by jidp (RFC 7638 thumbprint of the new key, read-only) or typed by the user when adding an entry? Answered: generated by jidp (RFC 7638 thumbprint), read-only (user, 2026-12-06). What happens to the older inactive keys of a client in an existing database? Answered: they are kept as unused entries named `<clientId>-<first 8 characters of kid>`, still in the JWKS and deletable (user, 2026-12-06).
- **Note**: no realms: one issuer, one JWKS with many keys (user, 2026-12-06). Clients refer to a key by its logical name, tokens carry the real `kid` (user, 2026-12-06).

### [task017] (2026-12-06 15:50) Logout in the Angular admin app

- **Status**: done (2026-12-06 16:14: approved by the user. Outcome: 2026-12-06: column `oauth_client.post_logout_redirect_uris` mapped to Spring AS; `jidp-admin` gets `http://127.0.0.1:4200/` in `data.sql`, also in an existing DB via an UPDATE run at start-up when the value is empty; admin app: menu on the user name with "Log out" (`oidc.logoff()`, `postLogoutRedirectUri`) that removes the tokens and calls `/connect/logout`; tests `LogoutTests` (discovery shows the endpoint, logout ends the session and redirects to the app, next authorize shows the login page, unregistered URI refused) and `app.spec.ts`; `mvnw test` 57 tests, Angular 6 tests, build ok; README and HOWTO section 4 updated. The admin API does not show the new column. Not checked: in a real browser, because the running jidp is the old build and must be restarted)
- **Done**: 2026-12-06 16:14
- **Description**: add a **Logout** action to the Angular admin app `examples/jidp/clients/jidp-admin` (port 4200, public client `jidp-admin`): a menu on the user name in the toolbar (top right) with "Log out". Logging out ends both the app's session (tokens removed from the browser) and the user's session on jidp (`http://127.0.0.1:9000`), using the OIDC logout endpoint of Spring Authorization Server (`/connect/logout`, RP-initiated logout). After logout the browser comes back to the admin app, which sends it to the jidp login page again. Register `http://127.0.0.1:4200/` as post-logout redirect URI of `jidp-admin` (seed data and the existing `./data` database).
- **Done when**: after "Log out", opening the admin app asks for user name and password again; tests cover the logout (jidp side and Angular side); README and HOWTO (section 4) describe it.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: none.

### [task018] (2026-12-06 16:40) Restructure the Angular admin app to the standard Angular file layout

- **Status**: review (2026-12-06 16:58: done. Every component in `src/app` now has its own `.ts`, `.html` and `.css`: `app`, `confirm-dialog` and `key-dialog` had template and/or styles inline, now moved to files; the common dialog styles (title, form grid, full-width fields, toggles) are in `src/app/shared/dialog.css`, used by `client-dialog`, `user-dialog` and `key-dialog` through `styleUrls`, and the old `dialog.css` is removed; the `.wide` rule used only by the client dialog moved into `client-dialog.css`; `user-dialog.css` and `key-dialog.css` only hold a comment because they have no rules of their own; `confirm-dialog` keeps its own styles (its title is red, unlike the other dialogs). No change to the look: production builds before and after differ only by that rule moving and a trailing space in two templates. Angular tests (6) and build pass. Checked in Chrome: main page, edit client, New signing key and delete confirmation look and behave as before, no console errors. Second step, at the user's request: one folder per component (`admin-page/`, `client-dialog/`, `user-dialog/`, `key-dialog/`, `confirm-dialog/`, each with its `.ts`, `.html`, `.css`); `app.*`, `app.config.ts` and `app.routes.ts` stay in `src/app`; `shared/` holds the common parts: `dialog.css`, `admin-api.ts`, `lists.ts`, `login.guard.ts` and their specs; imports and `styleUrls` updated; the production build is unchanged by the move and the 6 tests pass)
- **Done**: none
- **Description**: restructure the Angular admin app `examples/jidp/clients/jidp-admin` (`src/app`) so that it follows the usual Angular pattern: every component has its own three files, `name.ts` (class), `name.html` (template) and `name.css` (styles), with no inline `template` or `styles`. Today only `admin-page` has all three; `app.ts` and `confirm-dialog.ts` have template and styles inline, `key-dialog.ts` has its template inline, and `client-dialog` and `user-dialog` have `.ts` + `.html` but share one `dialog.css`. Parts used by more than one component (for example the dialog styles now in `dialog.css`) go in a shared place, e.g. a `shared` folder (shared styles, and shared code if any), instead of being repeated. The look and the behaviour of the app must not change: this is a pure restructuring.
- **Done when**: every component in `src/app` has its own `.ts`, `.html` and `.css` files and no inline template or styles; common parts are in a shared place and not duplicated; the app looks and works exactly as before (lists, search, add, edit, delete, signing keys tab, login and logout checked in the browser); the Angular tests and the build pass.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: requested by the user (2026-12-06). No new dependencies; the app stays on Angular Material 3. Do not change the admin API or jidp.

### [task019] (2026-12-06 16:59) Nicer, responsive default login page with the jidp logo

- **Status**: review (2026-12-06 17:12: done. New `static/login-default.css` (violet-magenta-orange gradient, rounded card with soft shadow, rounded fields, pill violet button, error box, system font, responsive with a media query for narrow and for low landscape screens) and `static/jidp-logo.svg` (shield with person, name "jidp" and tagline, stacked so the tagline stays readable); `login.html` and `login-error.html` use them; `login.css`, `login/app1.html` and `login/app2.html` untouched. `SecurityConfig` now also permits `/login-default.css` and `/jidp-logo.svg` (otherwise the pages loaded without style for anonymous users). `LoginTests` checks fields, logo and css link on both pages and that the two files are served; `mvnw test` 58 tests pass. README login section updated. Checked in Chrome on a second jidp instance (port 9100, separate DB) with frames of 375x700, 700x375, 768x1024 and 1280x700: no horizontal scroll, form usable; in phone landscape the page scrolls vertically. Not checked: a real login in the browser (covered by the existing tests); the jidp on port 9000 is the old build and must be restarted to show the new page)
- **Done**: none
- **Description**: restyle the default jidp login page, the one used by every application that has no login page of its own: `src/main/resources/static/login.html` (the form) and `login-error.html` (same page with "Wrong user name or password."), in `examples/jidp`. Today it is a plain white form with the text "jidp". The new page must look like the Angular admin app (`clients/jidp-admin`): same violet → magenta → orange gradient (`#6d28d9`, `#c026d3`, `#f97316`), Material 3 look (rounded card with a soft shadow, rounded fields and a rounded violet button, clear error message), and a nice **jidp logo**: a simple SVG (a shield with a person, like the admin toolbar icon, with the name "jidp" and the line "Test Identity Provider · not for production"), saved as a file in `src/main/resources/static` (e.g. `jidp-logo.svg`) and shown on both pages. The page must be **adaptive**: it works and looks good on a phone (narrow, portrait and landscape), on a tablet and on a desktop (the card is centred and has a maximum width; no horizontal scroll; fields and button easy to touch). The form stays the same: fields `username` and `password`, posted to `/login`. Plain HTML and CSS only, as the constitution says: no framework, no template engine, no script, no external fonts or files (use the system font and the local logo). New styles go in a new file `src/main/resources/static/login-default.css`; the existing `login.css` is not changed, because the application pages `login/app1.html` and `login/app2.html` use it and must look as they do now.
- **Done when**: the default login page and the error page show the new design with the logo and match the admin app's style; both are checked in a browser at phone width (about 375 px), tablet width (about 768 px) and desktop width (1280 px or more), with no horizontal scroll and a readable, usable form; login still works (right and wrong password); `login/app1.html` and `login/app2.html` are unchanged; the automated tests and the build pass (add or update a test that the pages are served with the logo and the form fields); the README, section on the login pages, mentions the new default page.
- **Supersedes**: the look of the plain default login page of task005.
- **Open questions**: none.
- **Note**: requested by the user (2026-12-06). Respect the constitution: jidp's own pages are plain HTML and CSS.

### [task020] (2026-12-06 17:15) Run several jidp instances: sessions and database outside the process

- **Status**: done (2026-12-06 17:22: won't fix, decided by the user. jidp stays a single-instance test tool; the findings are kept here and in the README and HOWTO so the limit is known)
- **Done**: 2026-12-06 17:22
- **Description**: make it possible to run more than one jidp instance behind a load balancer, without sticky sessions. Findings: three things tie jidp to one process. (1) The H2 file database (`jdbc:h2:file:./data/jidp`) is embedded and only one process can open it, so an **external database other than H2** (e.g. PostgreSQL) would be needed. (2) The login of the Authorization Code flow keeps the pending authorization request and the logged-in user in the Tomcat HTTP session (`HttpSessionRequestCache` in `LoginApplication`); this is the only place that needs a session (Client Credentials, the token endpoint, JWKS and the admin API do not). The session would have to be stored outside the process, with **Spring Session JDBC** (tables `SPRING_SESSION` and `SPRING_SESSION_ATTRIBUTES`, in the same non-H2 database) or **Redis**, instead of sticky sessions. (3) The signing key `kid` cache in `SigningKeys` is in memory and would have to be reloaded from the database. Authorizations and signing keys are already in the database (`jidp.authorization-store=jpa`, not `memory`), so they are not a problem.
- **Done when**: not applicable, the task is not done. If it is ever taken up: two instances share one non-H2 database and one session store; an Authorization Code login that starts on one instance and ends on the other works; a key added on one is seen by the other; the constitution is updated; tests, README and HOWTO updated.
- **Supersedes**: none.
- **Open questions**: none.
- **Note**: closed as won't fix by the user (2026-12-06). It would need the user's approval for a new dependency (Spring Session JDBC or Redis) and for an external database, which the constitution excludes unless the user asks. If taken up again, use Spring Session JDBC or Redis and a database other than H2, not sticky sessions.
