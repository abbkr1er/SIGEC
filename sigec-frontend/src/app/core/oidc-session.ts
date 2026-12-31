import { Injectable, signal } from '@angular/core';
import { acceptTokenResponse, authorizationCode, authorizationUrl, oidcEndpoint, pkceChallenge, randomUrlSafe } from './oidc-flow';
import type { AcceptedToken, OidcConfig, PendingAuthorization } from './oidc-flow';

const PENDING_KEY = 'sigec.oidc.pending';

@Injectable({ providedIn: 'root' })
export class OidcSession {
  private token: AcceptedToken | null = null;
  private expiryTimer: ReturnType<typeof setTimeout> | undefined;
  private configPromise: Promise<OidcConfig> | undefined;
  readonly authenticated = signal(false);

  private config(): Promise<OidcConfig> {
    this.configPromise ??= fetch('/assets/oidc.json', { cache: 'no-store' })
      .then((response) => {
        if (!response.ok) throw new Error('OIDC configuration unavailable');
        return response.json() as Promise<OidcConfig>;
      }).catch((error: unknown) => {
        this.configPromise = undefined;
        throw error;
      });
    return this.configPromise;
  }

  async signIn(): Promise<void> {
    const config = await this.config();
    const pending: PendingAuthorization = {
      state: randomUrlSafe(), nonce: randomUrlSafe(), verifier: randomUrlSafe(), createdAt: Date.now(),
    };
    const challenge = await pkceChallenge(pending.verifier);
    sessionStorage.setItem(PENDING_KEY, JSON.stringify(pending));
    location.assign(authorizationUrl(config, `${location.origin}/auth/callback`, pending, challenge));
  }

  async completeCallback(): Promise<void> {
    const params = new URL(location.href).searchParams;
    const raw = sessionStorage.getItem(PENDING_KEY);
    sessionStorage.removeItem(PENDING_KEY);
    history.replaceState(null, '', '/auth/callback');
    if (!raw) throw new Error('OIDC authorization failed');
    const pending = JSON.parse(raw) as PendingAuthorization;
    const code = authorizationCode(params, pending, Date.now());
    const config = await this.config();
    const form = new URLSearchParams({
      grant_type: 'authorization_code', client_id: config.clientId,
      redirect_uri: `${location.origin}/auth/callback`, code,
      code_verifier: pending.verifier,
    });
    const response = await fetch(oidcEndpoint(config, 'token'), {
      method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: form, cache: 'no-store',
    });
    if (!response.ok) throw new Error('OIDC code exchange failed');
    this.token = acceptTokenResponse(config, pending,
      await response.json() as Record<string, unknown>, Math.floor(Date.now() / 1000));
    this.authenticated.set(true);
    this.expiryTimer = setTimeout(() => this.clear(),
      Math.max(0, this.token.expiresAt * 1000 - Date.now() - 5_000));
  }

  accessToken(): string | null {
    if (!this.token || this.token.expiresAt <= Math.floor(Date.now() / 1000) + 5) {
      this.clear();
      return null;
    }
    return this.token.accessToken;
  }

  clear(): void {
    if (this.expiryTimer) clearTimeout(this.expiryTimer);
    this.expiryTimer = undefined;
    this.token = null;
    this.authenticated.set(false);
    sessionStorage.removeItem(PENDING_KEY);
  }

  async signOut(): Promise<void> {
    this.clear();
    const config = await this.config();
    const url = new URL(oidcEndpoint(config, 'logout'));
    url.searchParams.set('client_id', config.clientId);
    url.searchParams.set('post_logout_redirect_uri', `${location.origin}/`);
    location.replace(url.href);
  }
}
