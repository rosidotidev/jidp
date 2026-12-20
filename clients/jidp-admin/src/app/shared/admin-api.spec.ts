import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AdminApi } from './admin-api';

describe('AdminApi', () => {
  it('calls the jidp admin API', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const api = TestBed.inject(AdminApi);
    const http = TestBed.inject(HttpTestingController);

    api.clients().subscribe();
    http.expectOne({ method: 'GET', url: 'http://127.0.0.1:9000/api/clients' }).flush([]);
    api.saveUser({ id: 7, username: 'x', roles: 'USER', enabled: true, clientId: 'app1' }).subscribe();
    http.expectOne({ method: 'PUT', url: 'http://127.0.0.1:9000/api/users/7' }).flush({});
    api.deleteClient(3).subscribe();
    http.expectOne({ method: 'DELETE', url: 'http://127.0.0.1:9000/api/clients/3' }).flush(null);
    api.addKey('company-default').subscribe();
    const add = http.expectOne({ method: 'POST', url: 'http://127.0.0.1:9000/api/keys' });
    expect(add.request.body).toEqual({ name: 'company-default' });
    add.flush({});
    api.renameKey(4, 'renamed').subscribe();
    const rename = http.expectOne({ method: 'PUT', url: 'http://127.0.0.1:9000/api/keys/4' });
    expect(rename.request.body).toEqual({ name: 'renamed' });
    rename.flush({});
    api.deleteKey(9).subscribe();
    http.expectOne({ method: 'DELETE', url: 'http://127.0.0.1:9000/api/keys/9' }).flush(null);
    http.verify();
  });
});
