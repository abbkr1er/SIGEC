import { effect, inject, Injectable, InjectionToken, signal } from '@angular/core';
import { NAVIGATION } from './navigation';
import { OidcSession } from './oidc-session';
import type { SectionId, ShellSession } from './shell-types';

export interface ShellSessionSource {
  load(): Promise<ShellSession>;
  logout(): Promise<void>;
}

export const SHELL_SESSION_SOURCE = new InjectionToken<ShellSessionSource>('SHELL_SESSION_SOURCE', {
  providedIn: 'root',
  factory: () => {
    const oidc = inject(OidcSession);
    return {
      load: async () => {
        const token = oidc.accessToken();
        if (!token) throw new Error('Authentication required');
        const response = await fetch('/api/v1/me/capabilities', {
          headers: { Authorization: `Bearer ${token}` },
          cache: 'no-store', credentials: 'omit',
        });
        if (response.status === 401) oidc.clear();
        if (!response.ok) throw new Error('Capabilities unavailable');
        const value: unknown = await response.json();
        if (!isShellSession(value)) throw new Error('Invalid capabilities response');
        return value;
      },
      logout: async () => { oidc.clear(); },
    };
  },
});

function isShellSession(value: unknown): value is ShellSession {
  if (typeof value !== 'object' || value === null) return false;
  const session = value as Record<string, unknown>;
  const profiles = ['bank', 'national', 'regional', 'administration'];
  const sections = new Set(NAVIGATION.map((item) => item.section));
  return typeof session['personId'] === 'string'
    && typeof session['institution'] === 'string' && typeof session['country'] === 'string'
    && profiles.includes(session['profile'] as string)
    && Array.isArray(session['allowedSections'])
    && session['allowedSections'].every((section: unknown) =>
      typeof section === 'string' && sections.has(section as SectionId));
}

export type ShellLoadState =
  | { readonly kind: 'loading' }
  | { readonly kind: 'ready'; readonly session: ShellSession }
  | { readonly kind: 'error' };

@Injectable({ providedIn: 'root' })
export class ShellSessionStore {
  private readonly source = inject(SHELL_SESSION_SOURCE);
  private readonly oidc = inject(OidcSession);
  private readonly current = signal<ShellLoadState>({ kind: 'loading' });
  private pending: Promise<void> | undefined;

  readonly state = this.current.asReadonly();

  constructor() {
    effect(() => {
      if (!this.oidc.authenticated() && this.current().kind === 'ready') {
        this.current.set({ kind: 'error' });
      }
    });
  }

  load(): Promise<void> {
    if (this.pending) return this.pending;
    this.current.set({ kind: 'loading' });
    this.pending = Promise.resolve().then(() => this.source.load())
      .then((session) => this.current.set({ kind: 'ready', session }))
      .catch(() => this.current.set({ kind: 'error' }))
      .finally(() => { this.pending = undefined; });
    return this.pending;
  }

  async ensureLoaded(): Promise<ShellLoadState> {
    if (this.current().kind === 'loading') await this.load();
    return this.current();
  }

  async logout(): Promise<void> {
    try {
      await this.source.logout();
    } catch {
      // Clear local session state even if the remote sign-out is unavailable.
    } finally {
      this.current.set({ kind: 'error' });
    }
  }
}
