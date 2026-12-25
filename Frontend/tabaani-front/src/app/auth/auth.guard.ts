import { inject } from '@angular/core';
import { CanActivateFn } from '@angular/router';

import { AuthService } from './auth.service';

export const authGuard: CanActivateFn = async (route, state) => {
  const authService = inject(AuthService);

  await authService.init();

  if (authService.isAuthenticated()) {
    return true;
  }

  await authService.login(window.location.origin + state.url);

  return false;
};
