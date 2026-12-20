# jidp

A small OAuth 2.0 Identity Provider built on Spring Boot 4 and Spring
Authorization Server, for functional and performance tests. It supports the
Client Credentials and Authorization Code (with PKCE) flows, issues RS256
JWTs, and keeps its clients and users in an H2 file database.

> **Not for production.** jidp is a test tool: its defaults favour ease of
> use over security, and its seed data is fake.

Step-by-step recipes (first start, getting tokens, the admin app, adding an
application) are in [HOWTO.md](HOWTO.md). This README is the reference.

## Architecture

![jidp architecture](asset/jidp-architecture.png)

Most of the protocol is not jidp's own code: Spring Authorization Server
provides the endpoints. What jidp adds is small: the persistence of clients,
users and authorizations (JPA on H2), the signing key registry, a login page
for each application, and the admin API with its Angular admin app.

## Requirements

- Java 21. Maven is not needed: the project uses the Maven wrapper.
- Only for the Angular apps in `clients/`: Node.js and npm.

## Build and run

```bash
./mvnw verify                                 # build and run the tests
java -jar target/jidp-0.0.1-SNAPSHOT.jar      # start jidp on port 9000
```

On Windows use `mvnw.cmd` instead of `./mvnw`. Stop jidp before running
`./mvnw clean` or `package` again: Windows locks the running jar.

Use `http://127.0.0.1:9000` in all URLs (not `localhost`): jidp refuses
`localhost` redirect URIs, and the browser keeps the login session per host
name.

## Endpoints

| URL | What it is |
|-----|------------|
| http://127.0.0.1:9000/.well-known/openid-configuration | Discovery document: lists all the other endpoints |
| http://127.0.0.1:9000/oauth2/token | Token endpoint |
| http://127.0.0.1:9000/oauth2/authorize | Authorization endpoint |
| http://127.0.0.1:9000/oauth2/jwks | Public keys to verify the tokens: one per entry of the signing key registry |
| http://127.0.0.1:9000/userinfo | OIDC userinfo, called with an access token |
| http://127.0.0.1:9000/connect/logout | OIDC logout (RP-initiated): ends the user's jidp session, then goes back to the client's post-logout redirect URI |
| http://127.0.0.1:9000/api/clients, `/api/users`, `/api/keys` | Admin API, users with role `ADMIN` only |
| http://127.0.0.1:9000/h2-console | H2 database console |

## Seed data

Loaded from `src/main/resources/data.sql` at every start; a row is inserted
only if it is missing, so your changes in the database are kept. All of it is
fake.

| Client id | Secret | Grant types | Scopes | Redirect URIs |
|-----------|--------|-------------|--------|---------------|
| `cc-client` | `cc-secret` | client_credentials | api.read, api.write | — |
| `ac-client` | `ac-secret` | authorization_code, refresh_token | openid, profile, api.read | `http://127.0.0.1:8080/callback`, `http://127.0.0.1:9000/demo/callback.html` |
| `app1` | `app1-secret` | authorization_code, refresh_token | openid, profile | `http://127.0.0.1:9000/demo/callback.html` |
| `app2` | `app2-secret` | authorization_code, refresh_token | openid, profile | `http://127.0.0.1:9000/demo/callback.html` |
| `jidp-admin` | — (public, PKCE) | authorization_code | openid, profile | `http://127.0.0.1:4200/` (also its post-logout redirect URI) |
| `angular-hello` | — (public, PKCE) | authorization_code | openid, profile | `http://127.0.0.1:4201/` |

| User | Password | Roles | Application (client id) |
|------|----------|-------|-------------------------|
| `alice` | `alice-password` | USER | `ac-client` |
| `bob` | `bob-password` | USER | `ac-client` |
| `app1-user` | `app1-password` | USER | `app1` |
| `app2-user` | `app2-password` | USER | `app2` |
| `admin` | `admin-password` | ADMIN | `jidp-admin` |
| `hello-user` | `hello-password` | USER | `angular-hello` |

Secrets and passwords are stored hashed (`{bcrypt}...`). To store a new
one without hashing, prefix it with `{noop}`, e.g. `{noop}my-secret`.

## Client Credentials flow

![Client Credentials flow](asset/jidp-flow-client-credentials.png)

Ask for a token with the seed client `cc-client` (HTTP Basic authentication):

```bash
curl -s -u cc-client:cc-secret http://127.0.0.1:9000/oauth2/token \
  -d grant_type=client_credentials -d "scope=api.read api.write"
```

The answer holds `access_token`, a JWT signed with RS256, plus `token_type`
(`Bearer`), `expires_in` and `scope`. There is no refresh token in this flow.
A wrong secret gets HTTP `401` with `"error":"invalid_client"`.

The application then calls an API with the header
`Authorization: Bearer <access_token>`. To verify a token, the API (the
resource server) uses the public key published on
http://127.0.0.1:9000/oauth2/jwks whose `kid` is the one in the token header
(any JWT library does this). The key comes from a registry with logical
names: see "Signing keys".

## Authorization Code flow

![Authorization Code flow with PKCE](asset/jidp-flow-authorization-code.png)

The seed client `ac-client` is confidential (it has a secret), so PKCE is
optional for it; the steps below use PKCE anyway, with the example pair from
RFC 7636:

- `code_verifier`: `dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk`
- `code_challenge` (S256): `E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM`

The application creates the random `code_verifier` and its SHA-256 hash, the
`code_challenge`; at the token step jidp hashes the verifier it receives and
compares it with the challenge. A code stolen on its way back to the
application is useless without the verifier, which never left it.

1. Open this URL in a browser and log in as `alice` / `alice-password`:

   ```
   http://127.0.0.1:9000/oauth2/authorize?response_type=code&client_id=ac-client&redirect_uri=http://127.0.0.1:9000/demo/callback.html&scope=openid%20profile%20api.read&state=xyz&code_challenge=E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM&code_challenge_method=S256
   ```

2. jidp sends the browser to its own fake client page,
   `http://127.0.0.1:9000/demo/callback.html?code=...&state=xyz`. The page
   shows the `code` and the ready-to-copy `curl` command of the next step. A
   code is valid for 5 minutes and only once.

   (`ac-client` also has the redirect URI `http://127.0.0.1:8080/callback`,
   for a real client app on port 8080; nothing listens there today.)

3. Run the `curl` command shown by the page. It looks like this:

   ```bash
   curl -s -u ac-client:ac-secret http://127.0.0.1:9000/oauth2/token \
     -d grant_type=authorization_code -d code=THE_CODE \
     -d redirect_uri=http://127.0.0.1:9000/demo/callback.html \
     -d code_verifier=dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk
   ```

   The answer holds `access_token` (an RS256 JWT, as in the Client
   Credentials flow), `refresh_token` and, because the scope has `openid`,
   `id_token`.

4. Get a new access token with the refresh token:

   ```bash
   curl -s -u ac-client:ac-secret http://127.0.0.1:9000/oauth2/token \
     -d grant_type=refresh_token -d refresh_token=PASTE_THE_REFRESH_TOKEN_HERE
   ```

The same steps work for `app1` and `app2` (secrets `app1-secret`,
`app2-secret`), with their own users: see "Applications" below.

Rules:

- The `redirect_uri` must be one registered for the client; any other one is
  rejected with HTTP `400`, and jidp does not redirect.
- A **public** client (authentication method `none`, no secret) must use
  PKCE: an authorization request without `code_challenge` is refused. Spring
  Authorization Server gives public clients no refresh token.
- There is no consent screen: the code is issued right after login. To turn
  consent on for a client, set `require_consent` to `TRUE` in `oauth_client`.
- Access tokens of a logged-in user carry a `roles` claim (e.g.
  `["ADMIN"]`), used by the admin API.

## Applications: login pages and users

An **application** is one OAuth client. Each one can have its own login page
and has its own users:

- **Login page**: a static HTML file
  `src/main/resources/static/login/<client_id>.html`. If it exists, a browser
  sent by `/oauth2/authorize?client_id=<client_id>` gets that page; otherwise
  it gets the default page `/login.html`. The page must post `username` and
  `password` to `/login` (copy `login/app1.html`). The seed applications
  `app1` and `app2` have one each.
- **Users**: each user in `app_user` belongs to one application, in the
  column `client_id`, and can log in only to it. A user of `app1` is refused
  on `app2` (and the other way round), and a login that does not come from an
  authorization request is refused.
- A browser logged in to one application that is sent to another one gets
  the other application's login page again.

To add your own application (client, users, login page), follow section 5 of
[HOWTO.md](HOWTO.md).

The default page (`/login.html`, and `/login-error.html` after a wrong
password) has the same look as the admin app: violet-magenta-orange gradient,
Material-style card and the jidp logo (`jidp-logo.svg`), and adapts to phone,
tablet and desktop. Its styles are in `login-default.css`; `login.css` is
left for the application pages `login/app1.html` and `login/app2.html`.

All login pages are plain HTML; after a wrong user name or password every
application shows the default `/login-error.html`. Users are read from
`app_user` at every login; a user with `enabled = FALSE` cannot log in. The
form posts to `/login` without a CSRF token: CSRF protection is off for
`/login` only, because a static page cannot carry a token.

## Admin API and admin app

The REST API manages clients and users without SQL. It accepts only an
access token of a user with role `ADMIN` (`401` without a token, `403` for
other users and for Client Credentials tokens).

| Method and path | What it does |
|-----------------|--------------|
| `GET /api/clients`, `GET /api/users` | List |
| `POST /api/clients`, `POST /api/users` | Add (`201`; `409` if the client id or user name is taken) |
| `PUT /api/clients/{id}`, `PUT /api/users/{id}` | Change |
| `DELETE /api/clients/{id}`, `DELETE /api/users/{id}` | Delete (`204`); registry entries stay |
| `GET /api/keys` | List the registry (logical `name`, `kid`, number of `clients` using it, created; never the private key) |
| `POST /api/keys` with `{"name":"..."}` | New entry (`201`): jidp generates the key and its `kid`; `409` if the name is taken |
| `PUT /api/keys/{id}` with `{"name":"..."}` | Rename an entry; the clients that use it follow |
| `DELETE /api/keys/{id}` | Delete an entry (`204`; `409` if a client uses it) |

The JSON fields are the columns of `oauth_client` and `app_user` (e.g.
`clientId`, `grantTypes`, `username`, `clientId` of the user's
application); a client also has `signingKey`, the logical name of its
registry entry (empty on save: an entry named after the client id, or the
current one), and shows `kid`, that entry's key id (read-only). `clientSecret` and `password` are sent in plain text, stored
hashed and never returned; on a change, leave them empty to keep the old
value.

![Admin app, Clients tab](asset/admin-02-clients.png)

The **admin app** (`clients/jidp-admin`, Angular with Angular Material 3) is a page for this API. It
logs in through jidp as the public client `jidp-admin` with the user
`admin`. **Log out** (menu on the user name, top right) removes the tokens
from the browser and calls jidp's `/connect/logout` with the ID token and
`post_logout_redirect_uri=http://127.0.0.1:4200/`: jidp ends the user's
session and sends the browser back to the app, which asks for user name and
password again. A client's post-logout redirect URIs are in the column
`oauth_client.post_logout_redirect_uris` (comma-separated; change it with
SQL, the admin API does not show it). Start the app with:

```bash
cd clients/jidp-admin
npm install
npm start          # http://127.0.0.1:4200
npm test           # unit tests
```

## Angular "Hello jidp" demo

`clients/angular-hello` is a minimal Angular app: one page that shows
"Hello jidp" only after logging in through jidp (Authorization Code + PKCE,
public client `angular-hello`, user `hello-user` / `hello-password`).

```bash
cd clients/angular-hello
npm install
npm start          # http://127.0.0.1:4201
npm test           # unit tests
```

Both Angular apps use the library `angular-auth-oidc-client` and call jidp
from the browser; their origins are allowed by the property
`jidp.cors.allowed-origins` (default
`http://127.0.0.1:4200,http://127.0.0.1:4201`).

## Limits: one instance only

jidp is built to run as a single process, not as a cluster. Three things
tie it to one process:

- **Database**: H2 in embedded file mode can be opened by one process only.
  Several instances would need a database other than H2 (e.g. PostgreSQL).
- **Login session**: during the Authorization Code login, the pending
  authorization request and the logged-in user are kept in the HTTP session
  in memory. Only this step needs a session; Client Credentials, the token
  endpoint, JWKS and the admin API do not. With several instances the session
  would have to be stored outside the process, with Spring Session JDBC (in
  the same non-H2 database) or Redis, and not with sticky sessions.
- **Signing key cache**: the `kid` values are cached in memory and would have
  to be reloaded from the database.

Authorizations and signing keys are already in the database (with
`jidp.authorization-store=jpa`), so they are not a problem. This is not
planned: see task020 (won't fix).

## Database (H2)

jidp keeps its data in an H2 file database, through JPA: the file is
`./data/jidp.mv.db`, relative to the folder you start jidp from, and the data
survives a restart. To start again from the seed data only, stop jidp and
delete the `data` folder.

The tests use their own database, `./target/test-db/jidp`, so they do not
touch `./data`.

### H2 console

Open http://127.0.0.1:9000/h2-console and press **Connect**: the form
already shows jidp's database (jidp writes the console settings to
`./data/.h2.server.properties` at every start). The values are:

| Field | Value |
|-------|-------|
| JDBC URL | `jdbc:h2:file:./data/jidp` |
| User Name | `sa` |
| Password | *(empty)* |

Tables:

- `oauth_client` — the OAuth 2.0 clients. List columns (authentication
  methods, grant types, redirect URIs, scopes) are comma-separated.
- `app_user` — the users who can log in. `roles` is comma-separated;
  `client_id` is the user's application.
- `oauth_authorization` — the authorizations jidp has granted: authorization
  codes, access tokens, refresh tokens and ID tokens, with their times.

Clients and users are read at every request: a change made in the H2
console (e.g. a scope) applies at once, without a restart.

### Adding a client and a user with SQL

```sql
INSERT INTO oauth_client (client_id, client_secret, client_name, authentication_methods, grant_types,
    redirect_uris, scopes, access_token_ttl_seconds, refresh_token_ttl_seconds, require_pkce, require_consent)
VALUES ('my-client', '{noop}my-secret', 'My test client', 'client_secret_basic', 'authorization_code',
    'http://127.0.0.1:9000/demo/callback.html', 'openid', 300, 0, FALSE, FALSE);

INSERT INTO app_user (username, password, roles, enabled, client_id)
VALUES ('my-user', '{noop}my-password', 'USER', TRUE, 'my-client');
```

The admin app does the same without SQL.

## Configuration

All settings are in `src/main/resources/application.yml`; override any of
them on the command line, e.g. `--server.port=9100`.

| Property | Default | What it does |
|----------|---------|--------------|
| `server.port` | `9000` | HTTP port |
| `spring.datasource.url` | `jdbc:h2:file:./data/jidp` | H2 database file |
| `jidp.authorization-store` | `jpa` | Where authorizations are stored (see below) |
| `jidp.cors.allowed-origins` | `http://127.0.0.1:4200,http://127.0.0.1:4201` | Browser apps allowed to call jidp |
| `jidp.h2-console.settings-dir` | `./data` | Where the H2 console settings file is written |

### Where authorizations are stored (performance runs)

The property `jidp.authorization-store` chooses it:

- `jpa` (default): in the `oauth_authorization` table, visible in the console;
- `memory`: in memory only, faster for performance runs (lost at restart).

```bash
java -jar target/jidp-0.0.1-SNAPSHOT.jar --jidp.authorization-store=memory
```

For a load test on the token endpoint, use `cc-client` (no login needed) and
`memory`. Signing keys are kept in the database, so tokens stay valid across
restarts.

## Signing keys

Signing keys live in a **registry**. Each entry has a **logical name** (unique,
e.g. `company-default`), a `kid` and an RSA key. A client (OAuth client) picks
one logical name; its tokens (access and ID tokens) are signed with that
entry's key and carry its `kid`. **Several clients can use the same logical
name**, so they get the same `kid`. There is one issuer and one JWKS URL,
http://127.0.0.1:9000/oauth2/jwks, which lists the public keys of all the
entries; a verifier picks the key named by the token's `kid`.

- The entries are stored in the `signing_key` table (logical name, `kid`,
  private key in PEM, created), so they survive a restart. The `kid` is the
  RFC 7638 thumbprint of the key, generated by jidp (read-only). The client's
  choice is the column `oauth_client.signing_key`.
- A client without a logical name gets an entry of its own, named after its
  client id: at start-up, when it is added through the admin API without a
  name, or at its first token if it was added with SQL.
- Admin app, Signing keys tab (or `/api/keys`): add an entry, rename it (the
  clients that use it follow), delete it. An entry used by a client cannot be
  deleted. In a client's Edit dialog, "Signing key" lists the logical names.
- A database from the first version (one key per client) is converted at
  start-up: each client keeps its `kid`, as an entry named after its client
  id; older keys become unused entries named `<client id>-<first 8 characters
  of kid>`, still on the JWKS until deleted.
- Change the registry through the admin app or API, not with SQL: jidp keeps
  the keys in memory. After an SQL change, restart jidp.

The keys are fake test keys in the H2 file `./data/jidp.mv.db`: keep that
folder out of the repository (`./data/` is already ignored by git).
