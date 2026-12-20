# jidp how-to

Short recipes. Details and all options are in [README.md](README.md).
Always use `http://127.0.0.1` (not `localhost`) in the URLs.

## 1. Start jidp

Needs Java 21. From `examples/jidp`:

```bash
./mvnw verify                                 # Windows: mvnw.cmd verify
java -jar target/jidp-0.0.1-SNAPSHOT.jar
```

jidp listens on http://127.0.0.1:9000. Check it with
http://127.0.0.1:9000/.well-known/openid-configuration.

Stop it with Ctrl+C. Stop it before building again: Windows locks the jar.

## 2. Get a token (Client Credentials)

```bash
curl -s -u cc-client:cc-secret http://127.0.0.1:9000/oauth2/token \
  -d grant_type=client_credentials -d scope=api.read
```

## 3. Get a token with a user (Authorization Code)

1. In a browser open:
   `http://127.0.0.1:9000/oauth2/authorize?response_type=code&client_id=ac-client&redirect_uri=http://127.0.0.1:9000/demo/callback.html&scope=openid&state=xyz&code_challenge=E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM&code_challenge_method=S256`
2. Log in as `alice` / `alice-password`.
3. The demo page shows a `curl` command: run it to get the tokens.

## 4. Use the admin app

The admin app (http://127.0.0.1:4200) manages clients, users and signing keys
without SQL. Screenshots are in the [asset](asset) folder.

### Start it and log in

Needs Node.js and npm. With jidp running:

```bash
cd clients/jidp-admin
npm install        # first time only
npm start
```

On Windows you can double-click `start-jidp.bat` and then
`start-jidp-admin.bat` instead: each one stops the old instance on its port,
installs or builds what is missing, and starts.

Open http://127.0.0.1:4200: the browser goes to the jidp login page. Log in
as `admin` / `admin-password`.

![jidp login page](asset/admin-01-login.png)

Only users with role `ADMIN` that belong to the application `jidp-admin`
can use the app.

### Log out

Click your user name in the toolbar (top right) and choose **Log out**. The
app removes its tokens and jidp ends your session, then the browser comes
back to http://127.0.0.1:4200 and the jidp login page asks for user name and
password again.

### The main page

At the top four cards count clients, users, signing keys and admins. Below
them there are three tabs: **Clients**, **Users** and **Signing keys**.

![Clients tab](asset/admin-02-clients.png)

The Clients tab shows, for each client:

- **Type**: `confidential` (has a secret) or `public` (no secret, PKCE
  required);
- **Grant types** and **Scopes**;
- **Signing key**: the logical name of its key and the start of its `kid`; click to copy the full `kid`;
- **Users**: how many users belong to it;
- the buttons ✎ (edit) and 🗑 (delete).

Common to all tabs:

- type in **Search** to filter the rows (client id, name, grant type, scope,
  user name, application or role);
- double-click a row to edit it;
- a green message at the bottom confirms each change; a red one shows the
  error from jidp (e.g. client id already taken).

### Add or edit a client

Press **New client**, or ✎ on a row.

![New client dialog](asset/admin-03-new-client.png)

- **Authentication methods**: `client_secret_basic` or `client_secret_post`
  for a client with a secret; `none` for a public client (browser or mobile
  app), which has no secret and must use PKCE.
- **Secret**: required for a new confidential client. When editing, leave it
  empty to keep the current one.
- **Grant types**: `client_credentials` for a service, or
  `authorization_code` (plus `refresh_token`) for an app with users.
- **Redirect URIs** and **Scopes**: type a value and press Enter; remove it
  with ⓧ. Use `127.0.0.1`, not `localhost`.
- **Access / refresh token lifetime** in seconds. A refresh lifetime of `0`
  means no refresh token.
- **Require PKCE**, **Require consent**: switch them on if needed.

Examples:

| Client for | Methods | Grant types | Redirect URI | Scopes |
|------------|---------|-------------|--------------|--------|
| A backend service | `client_secret_basic` | `client_credentials` | — | `api.read` |
| A web app with users | `client_secret_basic` | `authorization_code`, `refresh_token` | `http://127.0.0.1:9000/demo/callback.html` | `openid`, `profile` |
| A browser app (SPA) | `none` | `authorization_code` | the app URL, e.g. `http://127.0.0.1:4202/` | `openid`, `profile` |

A browser app on a new origin also needs that origin in
`jidp.cors.allowed-origins` (section 8).

Deleting a client leaves its signing key entry in the registry; its users stay, but they
can no longer log in until you move them to another application.

### Add or edit a user

Open the **Users** tab and press **New user**, or ✎ on a row.

![Users tab](asset/admin-05-users.png)

![Edit user dialog](asset/admin-07-edit-user.png)

- **Application**: the client the user can log in to. A user belongs to one
  application only.
- **Roles**: `USER` or `ADMIN`. Roles go into the access token.
- **Password**: required for a new user. When editing, leave it empty to
  keep the current one.
- **Enabled**: switch it off to block the login without deleting the user.

Search by application to see who can log in to it:

![Users filtered by application](asset/admin-06-users-search.png)

To add another administrator: new user, application `jidp-admin`, role
`ADMIN`.

### Signing keys

The **Signing keys** tab is the registry: each entry has a **logical name**,
a `kid` (generated by jidp) and the number of clients that use it. All public
keys are on http://127.0.0.1:9000/oauth2/jwks.

![Signing keys tab](asset/admin-08-signing-keys.png)

- **New signing key**: type a logical name; jidp creates the key and its `kid`.
- ✎ renames an entry; the clients that use it follow.
- 🗑 deletes an entry, shown only when no client uses it.

To choose the key of an application, open the client with ✎ in the Clients
tab and pick the logical name in "Signing key". Clients with the same logical
name get the same `kid`. A client left without a name gets an entry named
after its client id.

### Without the app

The same operations are on the REST API (`/api/clients`, `/api/users`,
`/api/keys`) with an `ADMIN` user's access token: see README.md, "Admin API
and admin app".

## 5. Add an application with its own login page and users

An application is one OAuth client.

1. **Client**: in the admin app add a client, e.g. client id `app3`, secret
   `app3-secret`, grant types `authorization_code,refresh_token`, redirect
   URI `http://127.0.0.1:9000/demo/callback.html`, scopes `openid,profile`.
2. **Users**: add a user and choose `app3` as its application. That user can
   log in only to `app3`.
3. **Login page** (optional): copy
   `src/main/resources/static/login/app1.html` to
   `src/main/resources/static/login/app3.html`, change the title and style,
   keep the form (`username`, `password`, posted to `/login`). Rebuild and
   restart jidp. Without this file, `app3` uses the default `/login.html`.
4. **Try it**: step 3 above with `client_id=app3`; on the demo page use
   `app3:app3-secret` in the `curl` command.

Without the admin app, do steps 1 and 2 with SQL in the H2 console (README,
"Adding a client and a user with SQL").

## 6. Run the Angular "Hello jidp" demo

```bash
cd clients/angular-hello
npm install        # first time only
npm start
```

Open http://127.0.0.1:4201 and log in as `hello-user` / `hello-password`:
the page shows "Hello jidp".

## 7. Look at the database

Open http://127.0.0.1:9000/h2-console and press **Connect** (the form is
already filled in). Tables: `oauth_client`, `app_user`,
`oauth_authorization`, `signing_key`. To start again from the seed data, stop
jidp and delete the `data` folder.

### How H2 runs

H2 is not a separate server: it runs inside the jidp process (same JVM).

- The URL `jdbc:h2:file:./data/jidp` is H2's **embedded** mode: the H2
  driver, a library inside the jidp jar, opens the file `data/jidp.mv.db`
  directly. It opens no port.
- The database opens when jidp starts and closes when jidp stops. The data
  stay in the file.
- The H2 console is a servlet inside jidp, on port 9000. **Connect** opens
  one more JDBC connection to the same database, in the same JVM.
- Only one process at a time can open the file. While jidp runs, another
  tool (DBeaver, IntelliJ, another jar) gets "Database may be already in
  use": use the H2 console instead.
- Tests use another file, `target/test-db/jidp`, so they do not clash with
  the running jidp.

### Change data in the console while jidp runs

It works: the console and jidp are just two connections to the same
database. H2 uses row locks (MVCC), so two writes to the same row do not
corrupt it; the second one waits. The console is in autocommit, so each
change is committed and visible to jidp at once.

| Table | When jidp sees the change |
|-------|---------------------------|
| `oauth_client` | At once: jidp reads it at every request, no cache. |
| `app_user` | At once, at the next login. Users already logged in keep their session; tokens already issued stay valid until they expire. |
| `oauth_authorization` | At once, but do not edit it: its rows hold data serialized by Spring Authorization Server. |
| `signing_key` | **Only after a restart**: jidp keeps the keys in memory. Change the registry with the admin app (section 4), not with SQL. |

Watch out:

- Do not turn autocommit off and leave a transaction open: the rows you
  changed stay locked, and jidp waits on them and may fail with a lock
  timeout.
- Write secrets and passwords hashed (`{bcrypt}...`), see README.md,
  "Adding a client and a user with SQL". A plain value does not work.

### Why only one jidp instance

Do not run two jidp instances on the same data: the H2 file can be opened by
one process only, and the login session is kept in memory. For several
instances you would need a database other than H2 and the session stored
outside the process (Spring Session JDBC or Redis), not sticky sessions. It
is not supported: see "Limits: one instance only" in README.md (task020).

## 8. Configure jidp

Pass properties on the command line, e.g.:

```bash
java -jar target/jidp-0.0.1-SNAPSHOT.jar --jidp.authorization-store=memory
```

- `jidp.authorization-store=memory`: faster, for performance runs.
- `jidp.cors.allowed-origins`: add the origin of another browser app.

The full list is in README.md, "Configuration".
