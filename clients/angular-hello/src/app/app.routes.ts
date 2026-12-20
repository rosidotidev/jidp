import { Routes } from '@angular/router';
import { HelloPage } from './hello-page';
import { loginGuard } from './login.guard';

export const routes: Routes = [
  { path: '', component: HelloPage, canActivate: [loginGuard] },
  { path: '**', redirectTo: '' },
];
