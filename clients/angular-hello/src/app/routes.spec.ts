import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { of } from 'rxjs';
import { routes } from './app.routes';

async function openHome(isAuthenticated: boolean) {
  const oidc = { isAuthenticated$: of({ isAuthenticated, allConfigsAuthenticated: [] }), authorize: vi.fn() };
  TestBed.configureTestingModule({
    providers: [provideRouter(routes), { provide: OidcSecurityService, useValue: oidc }],
  });
  const harness = await RouterTestingHarness.create();
  await harness.navigateByUrl('/').catch(() => null);
  return { oidc, page: harness.routeNativeElement as HTMLElement | null };
}

describe('the Hello jidp page', () => {
  it('is not shown without login: the browser is sent to the jidp login', async () => {
    const { oidc, page } = await openHome(false);
    expect(page?.textContent ?? '').not.toContain('Hello jidp');
    expect(oidc.authorize).toHaveBeenCalledOnce();
  });

  it('is shown after login', async () => {
    const { oidc, page } = await openHome(true);
    expect(page?.textContent).toContain('Hello jidp');
    expect(oidc.authorize).not.toHaveBeenCalled();
    expect(TestBed.inject(Router).url).toBe('/');
  });
});
