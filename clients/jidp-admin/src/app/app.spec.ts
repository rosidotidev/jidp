import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { of } from 'rxjs';
import { App } from './app';

describe('App toolbar', () => {
  function create() {
    const oidc = { userData$: of({ userData: { sub: 'admin' }, allUserData: [] }), logoff: vi.fn(() => of(null)) };
    TestBed.configureTestingModule({ imports: [App], providers: [{ provide: OidcSecurityService, useValue: oidc }] });
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    return { fixture, oidc };
  }

  it('shows the user name and logs out through jidp from its menu', async () => {
    const { fixture, oidc } = create();
    const userButton = fixture.debugElement.query(By.css('button.user'));
    expect(userButton.nativeElement.textContent).toContain('admin');

    userButton.nativeElement.click();
    fixture.detectChanges();
    await fixture.whenStable();
    const logOut = document.querySelector<HTMLButtonElement>('button[mat-menu-item]');
    expect(logOut?.textContent).toContain('Log out');

    logOut!.click();
    expect(oidc.logoff).toHaveBeenCalledOnce();
  });
});
