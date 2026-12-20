import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { MatTabsModule } from '@angular/material/tabs';
import { MatTooltipModule } from '@angular/material/tooltip';
import { forkJoin, Observable } from 'rxjs';
import { AdminApi, Client, SigningKey, User } from '../shared/admin-api';
import { ClientDialog, ClientDialogData } from '../client-dialog/client-dialog';
import { KeyDialog } from '../key-dialog/key-dialog';
import { ConfirmDialog, ConfirmData } from '../confirm-dialog/confirm-dialog';
import { toList } from '../shared/lists';
import { UserDialog, UserDialogData } from '../user-dialog/user-dialog';

function newClient(): Client {
  return {
    clientId: '',
    clientSecret: '',
    clientName: '',
    authenticationMethods: 'client_secret_basic',
    grantTypes: 'client_credentials',
    redirectUris: '',
    scopes: '',
    accessTokenTtlSeconds: 300,
    refreshTokenTtlSeconds: 0,
    requirePkce: false,
    requireConsent: false,
  };
}

function matches(filter: string, ...values: (string | null | undefined)[]): boolean {
  const text = filter.trim().toLowerCase();
  return !text || values.some((value) => (value ?? '').toLowerCase().includes(text));
}

/** Lists, adds, changes and deletes jidp's clients and users. */
@Component({
  selector: 'app-admin-page',
  imports: [
    FormsModule, DatePipe, MatTabsModule, MatTableModule, MatButtonModule, MatIconModule, MatChipsModule, MatCardModule,
    MatFormFieldModule, MatInputModule, MatTooltipModule, MatProgressBarModule,
  ],
  templateUrl: './admin-page.html',
  styleUrl: './admin-page.css',
})
export class AdminPage implements OnInit {
  private readonly api = inject(AdminApi);
  private readonly dialog = inject(MatDialog);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly toList = toList;
  protected readonly clients = signal<Client[]>([]);
  protected readonly users = signal<User[]>([]);
  protected readonly keys = signal<SigningKey[]>([]);
  protected readonly loading = signal(false);
  protected readonly clientFilter = signal('');
  protected readonly userFilter = signal('');

  protected readonly clientColumns = ['clientId', 'type', 'grantTypes', 'scopes', 'kid', 'users', 'actions'];
  protected readonly keyColumns = ['name', 'kid', 'clients', 'createdAt', 'actions'];
  protected readonly userColumns = ['username', 'clientId', 'roles', 'enabled', 'actions'];

  protected readonly shownClients = computed(() =>
    this.clients().filter((c) => matches(this.clientFilter(), c.clientId, c.clientName, c.grantTypes, c.scopes)),
  );
  protected readonly shownUsers = computed(() =>
    this.users().filter((u) => matches(this.userFilter(), u.username, u.clientId, u.roles)),
  );
  /** Number of users of each application (client id). */
  protected readonly usersPerClient = computed(() => {
    const count = new Map<string, number>();
    this.users().forEach((u) => count.set(u.clientId, (count.get(u.clientId) ?? 0) + 1));
    return count;
  });

  ngOnInit(): void {
    this.reload();
  }

  reload(): void {
    this.loading.set(true);
    forkJoin([this.api.clients(), this.api.users(), this.api.keys()]).subscribe({
      next: ([clients, users, keys]) => {
        this.clients.set(clients);
        this.users.set(users);
        this.keys.set(keys);
        this.loading.set(false);
      },
      error: (e) => this.fail(e),
    });
  }

  protected isPublic(client: Client): boolean {
    return toList(client.authenticationMethods).includes('none');
  }

  protected editClient(client?: Client): void {
    this.dialog
      .open(ClientDialog, {
        data: { client: client ?? newClient(), keys: this.keys() } satisfies ClientDialogData,
        width: '720px',
        maxWidth: '95vw',
      })
      .afterClosed()
      .subscribe((result?: Client) => {
        if (result) {
          this.run(this.api.saveClient(result), `Client ${result.clientId} saved`);
        }
      });
  }

  protected deleteClient(client: Client): void {
    this.confirm({ title: 'Delete client', message: `Delete the client "${client.clientId}"? Its users stay.` }, () =>
      this.run(this.api.deleteClient(client.id!), `Client ${client.clientId} deleted`),
    );
  }

  protected addKey(): void {
    this.dialog
      .open(KeyDialog, { data: null, width: '480px', maxWidth: '95vw' })
      .afterClosed()
      .subscribe((name?: string) => name && this.run(this.api.addKey(name), `Signing key ${name} added`));
  }

  protected renameKey(key: SigningKey): void {
    this.dialog
      .open(KeyDialog, { data: key, width: '480px', maxWidth: '95vw' })
      .afterClosed()
      .subscribe((name?: string) => name && this.run(this.api.renameKey(key.id, name), `Signing key renamed to ${name}`));
  }

  protected deleteKey(key: SigningKey): void {
    this.confirm(
      {
        title: 'Delete signing key',
        message: `Delete the entry "${key.name}"? No client uses it; tokens it signed will no longer verify.`,
      },
      () => this.run(this.api.deleteKey(key.id), `Signing key ${key.name} deleted`),
    );
  }

  protected copy(text: string): void {
    navigator.clipboard.writeText(text).then(() => this.snackBar.open('kid copied', undefined, { duration: 1500 }));
  }

  protected editUser(user?: User): void {
    const data: UserDialogData = {
      user: user ?? { username: '', password: '', roles: 'USER', enabled: true, clientId: '' },
      applications: this.clients().map((c) => c.clientId),
    };
    this.dialog
      .open(UserDialog, { data, width: '640px', maxWidth: '95vw' })
      .afterClosed()
      .subscribe((result?: User) => {
        if (result) {
          this.run(this.api.saveUser(result), `User ${result.username} saved`);
        }
      });
  }

  protected deleteUser(user: User): void {
    this.confirm({ title: 'Delete user', message: `Delete the user "${user.username}"?` }, () =>
      this.run(this.api.deleteUser(user.id!), `User ${user.username} deleted`),
    );
  }

  private confirm(data: ConfirmData, action: () => void): void {
    this.dialog
      .open(ConfirmDialog, { data, width: '420px' })
      .afterClosed()
      .subscribe((yes) => yes && action());
  }

  private run(call: Observable<unknown>, message: string): void {
    this.loading.set(true);
    call.subscribe({
      next: () => {
        this.snackBar.open(`✔ ${message}`, 'OK', { duration: 3000, panelClass: 'snack-ok' });
        this.reload();
      },
      error: (e) => this.fail(e),
    });
  }

  private fail(e: HttpErrorResponse): void {
    this.loading.set(false);
    const text = e.error?.message || e.message;
    this.snackBar.open(`✖ ${text}`, 'Close', { panelClass: 'snack-error' });
  }
}
