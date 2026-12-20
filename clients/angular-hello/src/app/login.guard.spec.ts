import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, RouterStateSnapshot } from '@angular/router';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { firstValueFrom, isObservable, Observable, of } from 'rxjs';
import { loginGuard } from './login.guard';

function runGuard(isAuthenticated: boolean) {
  const oidc = { isAuthenticated$: of({ isAuthenticated, allConfigsAuthenticated: [] }), authorize: vi.fn() };
  TestBed.configureTestingModule({ providers: [{ provide: OidcSecurityService, useValue: oidc }] });
  const result = TestBed.runInInjectionContext(() =>
    loginGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot),
  );
  return { oidc, result };
}

async function value(result: unknown): Promise<unknown> {
  return isObservable(result) ? firstValueFrom(result as Observable<unknown>) : result;
}

describe('loginGuard', () => {
  it('does not show the page without login and sends the browser to the jidp login', async () => {
    const { oidc, result } = runGuard(false);
    expect(await value(result)).toBe(false);
    expect(oidc.authorize).toHaveBeenCalledOnce();
  });

  it('shows the page to a logged-in user', async () => {
    const { oidc, result } = runGuard(true);
    expect(await value(result)).toBe(true);
    expect(oidc.authorize).not.toHaveBeenCalled();
  });
});
