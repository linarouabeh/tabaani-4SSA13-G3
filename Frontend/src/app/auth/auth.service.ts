import { computed, Injectable, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { keycloakConfig, keycloakInitOptions, ROLE_CLIENT_ID } from './keycloak.config';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak(keycloakConfig);
  private initialization?: Promise<boolean>;

  private readonly authenticatedState = signal(false);
  private readonly usernameState = signal('');
  private readonly rolesState = signal<string[]>([]);

  readonly isAuthenticated = this.authenticatedState.asReadonly();
  readonly username = this.usernameState.asReadonly();
  readonly roles = this.rolesState.asReadonly();
  readonly isAdmin = computed(() => this.roles().includes('admin'));

  init(): Promise<boolean> {
    if (!this.initialization) {
      this.initialization = this.initialize();
    }
    return this.initialization;
  }

  async login(): Promise<void> {
    await this.init();
    await this.keycloak.login({ redirectUri: window.location.href });
  }

  async logout(): Promise<void> {
    await this.keycloak.logout({ redirectUri: `${window.location.origin}/` });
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

  private async initialize(): Promise<boolean> {
    try {
      this.keycloak.onAuthSuccess = () => this.updateAuthState();
      this.keycloak.onAuthRefreshSuccess = () => this.updateAuthState();
      this.keycloak.onAuthLogout = () => this.clearAuthState();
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

  private updateAuthState(): void {
    if (!this.keycloak.authenticated) {
      this.clearAuthState();
      return;
    }

    this.authenticatedState.set(true);
    this.usernameState.set(this.keycloak.tokenParsed?.['preferred_username'] ?? '');
    this.rolesState.set([
      ...(this.keycloak.resourceAccess?.[ROLE_CLIENT_ID]?.roles ?? [])
    ]);
  }

  private clearAuthState(): void {
    this.authenticatedState.set(false);
    this.usernameState.set('');
    this.rolesState.set([]);
  }
}
