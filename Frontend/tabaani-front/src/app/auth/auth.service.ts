import { Injectable, signal, computed } from '@angular/core';
import Keycloak from 'keycloak-js';

import { keycloakConfig, keycloakInitOptions, LIEUX_CLIENT_ID } from './auth.config';

@Injectable({
  providedIn: 'root',
})
export class AuthService {
  private readonly keycloak = new Keycloak(keycloakConfig);

  private readonly authenticatedState = signal(false);
  private readonly usernameState = signal('');
  private readonly rolesState = signal<string[]>([]);

  private initialization?: Promise<boolean>;

  readonly isAuthenticated = this.authenticatedState.asReadonly();
  readonly username = this.usernameState.asReadonly();
  readonly roles = this.rolesState.asReadonly();

  private readonly locationRolesState = signal<string[]>([]);

  /** Droits du module Location (client Keycloak vehicle-rental-service). */
  readonly canManageVehicles = computed(() =>
    this.locationRolesState().some((r) => r === 'admin' || r === 'proprietaire'),
  );

  readonly canManageRentals = computed(() =>
    this.locationRolesState().some((r) => r === 'admin' || r === 'agent'),
  );

  readonly isAdmin = computed(() => this.roles().includes('admin'));

  readonly isUser = computed(() => this.roles().includes('user'));

  init(): Promise<boolean> {
    if (!this.initialization) {
      this.initialization = this.initializeKeycloak();
    }

    return this.initialization;
  }

  private async initializeKeycloak(): Promise<boolean> {
    try {
      this.keycloak.onAuthSuccess = () => {
        this.updateAuthState();
      };

      this.keycloak.onAuthRefreshSuccess = () => {
        this.updateAuthState();
      };

      this.keycloak.onAuthLogout = () => {
        this.clearAuthState();
      };

      this.keycloak.onAuthRefreshError = () => {
        this.keycloak.clearToken();
        this.clearAuthState();
      };

      const authenticated = await this.keycloak.init(keycloakInitOptions);

      this.updateAuthState();

      return authenticated;
    } catch (error) {
      this.clearAuthState();

      console.error('Impossible d’initialiser Keycloak', error);

      return false;
    }
  }

  async login(redirectUri: string = window.location.href): Promise<void> {
    await this.init();

    await this.keycloak.login({
      redirectUri,
    });
  }

  async logout(): Promise<void> {
    await this.keycloak.logout({
      redirectUri: window.location.origin + '/',
    });
  }

  async getToken(): Promise<string | null> {
    await this.init();

    if (!this.keycloak.authenticated) {
      return null;
    }

    try {
      await this.keycloak.updateToken(30);

      this.updateAuthState();

      return this.keycloak.token ?? null;
    } catch {
      this.keycloak.clearToken();
      this.clearAuthState();

      return null;
    }
  }

  hasRole(role: string): boolean {
    return this.roles().includes(role);
  }

  private updateAuthState(): void {
    const authenticated = this.keycloak.authenticated === true;

    if (!authenticated) {
      this.clearAuthState();
      return;
    }

    this.locationRolesState.set([
      ...(this.keycloak.resourceAccess?.['vehicle-rental-service']?.roles ?? []),
    ]);

    this.authenticatedState.set(true);

    this.usernameState.set(this.keycloak.tokenParsed?.['preferred_username'] ?? '');

    this.rolesState.set([...(this.keycloak.resourceAccess?.[LIEUX_CLIENT_ID]?.roles ?? [])]);
  }

  private clearAuthState(): void {
    this.authenticatedState.set(false);
    this.usernameState.set('');
    this.rolesState.set([]);
    this.locationRolesState.set([]);
  }
}
