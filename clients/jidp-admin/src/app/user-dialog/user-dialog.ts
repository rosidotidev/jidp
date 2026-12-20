import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { User } from '../shared/admin-api';
import { fromList, toList } from '../shared/lists';

export interface UserDialogData {
  user: User;
  /** Client ids the user can belong to. */
  applications: string[];
}

/** Add or change a user. Closes with the user to save, or nothing on cancel. */
@Component({
  selector: 'app-user-dialog',
  imports: [
    FormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatSlideToggleModule, MatIconModule,
  ],
  templateUrl: './user-dialog.html',
  styleUrls: ['../shared/dialog.css', './user-dialog.css'],
})
export class UserDialog {
  private readonly ref = inject(MatDialogRef<UserDialog, User>);
  protected readonly data = inject<UserDialogData>(MAT_DIALOG_DATA);
  protected readonly isNew = !this.data.user.id;
  protected readonly user: User = { ...this.data.user, password: '' };
  protected roles = toList(this.data.user.roles);
  /** USER and ADMIN, plus any other role the user already has. */
  protected readonly roleOptions = [...new Set(['USER', 'ADMIN', ...this.roles])];

  protected save(): void {
    this.ref.close({ ...this.user, roles: fromList(this.roles) });
  }
}
