import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { provideAuth, withAppInitializerAuthCheck } from 'angular-auth-oidc-client';
import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // Login through jidp: Authorization Code + PKCE as the public client angular-hello (seed data).
    // Use 127.0.0.1, not localhost: jidp refuses localhost redirect URIs.
    provideAuth(
      {
        config: {
          authority: 'http://127.0.0.1:9000',
          clientId: 'angular-hello',
          redirectUrl: 'http://127.0.0.1:4201/',
          scope: 'openid profile',
          responseType: 'code',
          silentRenew: false,
          useRefreshToken: false,
        },
      },
      withAppInitializerAuthCheck(),
    ),
  ],
};
