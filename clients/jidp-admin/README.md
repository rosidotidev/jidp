# jidp-admin

Angular app: the jidp admin app (clients and users). It logs in through jidp (Authorization Code + PKCE,
library `angular-auth-oidc-client`). jidp must be running on
http://127.0.0.1:9000.

```bash
npm install
npm start      # http://127.0.0.1:4200
npm test       # unit tests (Vitest)
```

See ../../README.md and ../../HOWTO.md.
