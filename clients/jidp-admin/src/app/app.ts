import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule, MatIconRegistry } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatToolbarModule } from '@angular/material/toolbar';
import { RouterOutlet } from '@angular/router';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { map } from 'rxjs';

@Component({
  imports: [RouterOutlet, MatToolbarModule, MatIconModule, MatButtonModule, MatMenuModule],
  selector: 'app-root',
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  private readonly oidc = inject(OidcSecurityService);

  constructor() {
    // Icons come from the Material Symbols (Rounded) font loaded in index.html.
    inject(MatIconRegistry).setDefaultFontSetClass('material-symbols-rounded');
  }
  /** The logged-in user (the "sub" claim of jidp's userinfo). */
  protected readonly userName = toSignal(
    this.oidc.userData$.pipe(map((result) => (result.userData?.sub as string | undefined) ?? '')),
    { initialValue: '' },
  );

  /**
   * Ends both sessions: the tokens are removed from the browser, then jidp's logout endpoint
   * (/connect/logout) ends the user's jidp session and sends the browser back to this app,
   * which starts a new login.
   */
  protected logOut(): void {
    this.oidc.logoff().subscribe();
  }
}
