import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from './auth.service';

export const roleGuard: CanActivateFn = async (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  await authService.init();

  if (!authService.isAuthenticated()) {
    await authService.login(window.location.origin + state.url);

    return false;
  }

  const requiredRoles: string[] = route.data['roles'] ?? [];

  if (requiredRoles.length === 0) {
    return false;
  }

  const hasRequiredRole = requiredRoles.some((role) => authService.hasRole(role));

  if (hasRequiredRole) {
    return true;
  }

  return router.createUrlTree(['/']);
};
