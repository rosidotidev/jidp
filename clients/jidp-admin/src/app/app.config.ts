import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { authInterceptor, provideAuth, withAppInitializerAuthCheck } from 'angular-auth-oidc-client';
import { routes } from './app.routes';

/** Where jidp runs. Use 127.0.0.1, not localhost: jidp refuses localhost redirect URIs. */
export const JIDP = 'http://127.0.0.1:9000';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // Login through jidp: Authorization Code + PKCE as the public client jidp-admin (seed data).
    provideAuth(
      {
        config: {
          authority: JIDP,
          clientId: 'jidp-admin',
          redirectUrl: 'http://127.0.0.1:4200/',
          // After "Log out" jidp ends its session and sends the browser back here (registered in jidp's seed data).
          postLogoutRedirectUri: 'http://127.0.0.1:4200/',
          scope: 'openid profile',
          responseType: 'code',
          silentRenew: false,
          useRefreshToken: false,
          // The access token is sent only to the jidp admin API.
          secureRoutes: [`${JIDP}/api/`],
        },
      },
      withAppInitializerAuthCheck(),
    ),
    provideHttpClient(withInterceptors([authInterceptor()])),
  ],
};
