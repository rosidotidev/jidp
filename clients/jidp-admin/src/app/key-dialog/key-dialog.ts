import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { SigningKey } from '../shared/admin-api';

/** Add a registry entry (data: nothing) or rename one (data: the entry). Closes with the logical name. */
@Component({
  selector: 'app-key-dialog',
  imports: [FormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatIconModule],
  templateUrl: './key-dialog.html',
  styleUrls: ['../shared/dialog.css', './key-dialog.css'],
})
export class KeyDialog {
  protected readonly ref = inject(MatDialogRef<KeyDialog, string>);
  protected readonly key = inject<SigningKey | null>(MAT_DIALOG_DATA);
  protected name = this.key?.name ?? '';
}
