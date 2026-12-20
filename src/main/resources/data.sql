-- Seed data for jidp: FAKE clients and users for tests only.
-- Plain-text secrets and passwords are listed in README.md.
-- Each row is inserted only if missing, so a file database keeps its changes across restarts.

-- Client for the Client Credentials flow (secret: cc-secret)
INSERT INTO oauth_client (client_id, client_secret, client_name, authentication_methods, grant_types,
    redirect_uris, scopes, access_token_ttl_seconds, refresh_token_ttl_seconds, require_pkce, require_consent)
SELECT 'cc-client', '{bcrypt}$2a$10$5L2rROFURJVH6bE/os5eWOYspYkBO4/pOsBBivVa9N8qMgnzJJTRG', 'Client Credentials demo client',
    'client_secret_basic,client_secret_post', 'client_credentials',
    NULL, 'api.read,api.write', 300, 0, FALSE, FALSE
WHERE NOT EXISTS (SELECT 1 FROM oauth_client WHERE client_id = 'cc-client');

-- Client for the Authorization Code flow (secret: ac-secret).
-- The second redirect URI is jidp's own demo callback page.
INSERT INTO oauth_client (client_id, client_secret, client_name, authentication_methods, grant_types,
    redirect_uris, scopes, access_token_ttl_seconds, refresh_token_ttl_seconds, require_pkce, require_consent)
SELECT 'ac-client', '{bcrypt}$2a$10$Nzm2JECeNBEt/rWl/fk32uywdFXGtkfQqcu2LLHDqwrJCI.T/dSNu', 'Authorization Code demo client',
    'client_secret_basic,client_secret_post', 'authorization_code,refresh_token',
    'http://127.0.0.1:8080/callback,http://127.0.0.1:9000/demo/callback.html', 'openid,profile,api.read', 300, 3600, FALSE, FALSE
WHERE NOT EXISTS (SELECT 1 FROM oauth_client WHERE client_id = 'ac-client');

-- Two example applications, each with its own login page (static/login/app1.html and app2.html)
-- and its own users. Confidential clients (secrets: app1-secret, app2-secret); they use jidp's demo callback page.
INSERT INTO oauth_client (client_id, client_secret, client_name, authentication_methods, grant_types,
    redirect_uris, scopes, access_token_ttl_seconds, refresh_token_ttl_seconds, require_pkce, require_consent)
SELECT 'app1', '{bcrypt}$2a$10$xtcwjRZnQfxCkePTil8Ayu/Yvwq3cGgB29FC5c/dmlpZeZAlhyctS', 'Example application 1',
    'client_secret_basic,client_secret_post', 'authorization_code,refresh_token',
    'http://127.0.0.1:9000/demo/callback.html', 'openid,profile', 300, 3600, FALSE, FALSE
WHERE NOT EXISTS (SELECT 1 FROM oauth_client WHERE client_id = 'app1');

INSERT INTO oauth_client (client_id, client_secret, client_name, authentication_methods, grant_types,
    redirect_uris, scopes, access_token_ttl_seconds, refresh_token_ttl_seconds, require_pkce, require_consent)
SELECT 'app2', '{bcrypt}$2a$10$SW.6t1DYHQtI9C67TDq4nuiNXfGSzVBCxDbow9jQfNlIYNNF/JUca', 'Example application 2',
    'client_secret_basic,client_secret_post', 'authorization_code,refresh_token',
    'http://127.0.0.1:9000/demo/callback.html', 'openid,profile', 300, 3600, FALSE, FALSE
WHERE NOT EXISTS (SELECT 1 FROM oauth_client WHERE client_id = 'app2');

-- The admin app (clients/jidp-admin, http://127.0.0.1:4200): a public client, PKCE required.
-- After "Log out" jidp sends the browser back to the app (post-logout redirect URI).
INSERT INTO oauth_client (client_id, client_secret, client_name, authentication_methods, grant_types,
    redirect_uris, post_logout_redirect_uris, scopes, access_token_ttl_seconds, refresh_token_ttl_seconds,
    require_pkce, require_consent)
SELECT 'jidp-admin', NULL, 'jidp admin app', 'none', 'authorization_code',
    'http://127.0.0.1:4200/', 'http://127.0.0.1:4200/', 'openid,profile', 1800, 0, TRUE, FALSE
WHERE NOT EXISTS (SELECT 1 FROM oauth_client WHERE client_id = 'jidp-admin');
-- Same value for a database created before logout existed (only if still empty).
UPDATE oauth_client SET post_logout_redirect_uris = 'http://127.0.0.1:4200/'
WHERE client_id = 'jidp-admin' AND post_logout_redirect_uris IS NULL;

-- The Angular "Hello jidp" demo (clients/angular-hello, http://127.0.0.1:4201): a public client, PKCE required.
INSERT INTO oauth_client (client_id, client_secret, client_name, authentication_methods, grant_types,
    redirect_uris, scopes, access_token_ttl_seconds, refresh_token_ttl_seconds, require_pkce, require_consent)
SELECT 'angular-hello', NULL, 'Angular Hello jidp demo', 'none', 'authorization_code',
    'http://127.0.0.1:4201/', 'openid,profile', 300, 0, TRUE, FALSE
WHERE NOT EXISTS (SELECT 1 FROM oauth_client WHERE client_id = 'angular-hello');

-- Users. Each user belongs to one application (client_id) and can log in only to it.

-- User alice of ac-client (password: alice-password)
INSERT INTO app_user (username, password, roles, enabled, client_id)
SELECT 'alice', '{bcrypt}$2a$10$H950WvCJgPtkjQ9iuzFri.bEUp6EA1ertsFnKLjnMpbrrPZbDt7zy', 'USER', TRUE, 'ac-client'
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'alice');

-- User bob of ac-client (password: bob-password)
INSERT INTO app_user (username, password, roles, enabled, client_id)
SELECT 'bob', '{bcrypt}$2a$10$q1HgslBWtFb9xTc4e8sE8uiXMqbg8ooMMYQvVxkjbUxmuxY3kZhkm', 'USER', TRUE, 'ac-client'
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'bob');

-- alice and bob were created before users had an application: give them ac-client.
UPDATE app_user SET client_id = 'ac-client' WHERE client_id IS NULL AND username IN ('alice', 'bob');

-- User app1-user of app1 (password: app1-password)
INSERT INTO app_user (username, password, roles, enabled, client_id)
SELECT 'app1-user', '{bcrypt}$2a$10$1fus69skdpzOc1ahSgZvye58uAStPQ81tfO9LE5cV7j8wi2A2JSWO', 'USER', TRUE, 'app1'
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'app1-user');

-- User app2-user of app2 (password: app2-password)
INSERT INTO app_user (username, password, roles, enabled, client_id)
SELECT 'app2-user', '{bcrypt}$2a$10$SqK/1bVK1s.0hGGRN6XT/uiRE4cK/xYDnnIW9s9NgYkmTkDn99Aqy', 'USER', TRUE, 'app2'
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'app2-user');

-- User admin of the admin app, role ADMIN: the only role allowed on the admin API (password: admin-password)
INSERT INTO app_user (username, password, roles, enabled, client_id)
SELECT 'admin', '{bcrypt}$2a$10$4G5.IUyMswiKXXj9/prZouSKX75dkslvrgEFXO0kKHUcZxMTAEBdK', 'ADMIN', TRUE, 'jidp-admin'
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'admin');

-- User hello-user of the Angular "Hello jidp" demo (password: hello-password)
INSERT INTO app_user (username, password, roles, enabled, client_id)
SELECT 'hello-user', '{bcrypt}$2a$10$Wagr.m7C7o5bKXushvTx3.mBQTh8HwO3/x.s6/lkM64so1iFWiGOa', 'USER', TRUE, 'angular-hello'
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'hello-user');
