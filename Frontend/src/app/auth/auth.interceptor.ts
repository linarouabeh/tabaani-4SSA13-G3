import { inject } from '@angular/core';
import { HttpInterceptorFn } from '@angular/common/http';
import { from, switchMap } from 'rxjs';
import { AuthService } from './auth.service';

const API_PATHS = [
  '/api',
  '/reclamations/api/',
  '/voyages/',
  '/paiements/',
  '/lieux/',
  '/covoiturage/',
  '/location/',
  '/marketplace/'
];

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!API_PATHS.some(path => request.url === path || request.url.startsWith(path))) {
    return next(request);
  }

  return from(inject(AuthService).getToken()).pipe(
    switchMap(token => token
      ? next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }))
      : next(request))
  );
};
