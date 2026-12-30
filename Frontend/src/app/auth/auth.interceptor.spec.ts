import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from './auth.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let httpTesting: HttpTestingController;
  const authService = {
    getToken: vi.fn<() => Promise<string | null>>(async () => 'test-access-token')
  };

  beforeEach(() => {
    authService.getToken.mockReset();
    authService.getToken.mockResolvedValue('test-access-token');

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: authService }
      ]
    });
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTesting.verify());

  it('attaches the Keycloak bearer token to reclamation API requests', async () => {
    TestBed.inject(HttpClient).get('/reclamations/api/reclamations').subscribe();
    await vi.waitFor(() => {
      const request = httpTesting.expectOne('/reclamations/api/reclamations');
      expect(request.request.headers.get('Authorization')).toBe('Bearer test-access-token');
      request.flush([]);
    });
  });

  it('does not attach a Keycloak token to non-API requests', () => {
    TestBed.inject(HttpClient).get('/assets/example.json').subscribe();

    const request = httpTesting.expectOne('/assets/example.json');
    expect(request.request.headers.has('Authorization')).toBe(false);
    request.flush({});
  });
});
