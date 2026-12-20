import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatChipInputEvent, MatChipsModule } from '@angular/material/chips';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { Client, SigningKey } from '../shared/admin-api';
import { fromList, toList } from '../shared/lists';

export const AUTHENTICATION_METHODS = ['client_secret_basic', 'client_secret_post', 'none'];
export const GRANT_TYPES = ['client_credentials', 'authorization_code', 'refresh_token'];

/** The client to edit and the registry entries it can choose from. */
export interface ClientDialogData {
  client: Client;
  keys: SigningKey[];
}

/** Add or change a client. Closes with the client to save, or nothing on cancel. */
@Component({
  selector: 'app-client-dialog',
  imports: [
    FormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatSlideToggleModule, MatChipsModule, MatIconModule,
  ],
  templateUrl: './client-dialog.html',
  styleUrls: ['../shared/dialog.css', './client-dialog.css'],
})
export class ClientDialog {
  private readonly ref = inject(MatDialogRef<ClientDialog, Client>);
  private readonly data = inject<ClientDialogData>(MAT_DIALOG_DATA);
  protected readonly original = this.data.client;
  protected readonly keys = this.data.keys;
  protected readonly isNew = !this.original.id;
  protected readonly authenticationMethods = AUTHENTICATION_METHODS;
  protected readonly grantTypes = GRANT_TYPES;

  protected readonly client: Client = { ...this.original, clientSecret: '' };
  protected methods = toList(this.original.authenticationMethods);
  protected grants = toList(this.original.grantTypes);
  protected redirectUris = toList(this.original.redirectUris);
  protected scopes = toList(this.original.scopes);

  protected get isPublic(): boolean {
    return this.methods.includes('none');
  }

  protected add(list: string[], event: MatChipInputEvent): void {
    const value = event.value.trim();
    if (value && !list.includes(value)) {
      list.push(value);
    }
    event.chipInput.clear();
  }

  protected remove(list: string[], value: string): void {
    list.splice(list.indexOf(value), 1);
  }

  protected save(): void {
    this.ref.close({
      ...this.client,
      authenticationMethods: fromList(this.methods),
      grantTypes: fromList(this.grants),
      redirectUris: fromList(this.redirectUris),
      scopes: fromList(this.scopes),
      signingKey: this.client.signingKey || null,
    });
  }
}
