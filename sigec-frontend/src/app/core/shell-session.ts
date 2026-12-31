import { inject, Injectable, InjectionToken, signal } from '@angular/core';
import type { ShellSession } from './shell-types';

export interface ShellSessionSource {
  load(): Promise<ShellSession>;
  logout(): Promise<void>;
}

export const SHELL_SESSION_SOURCE = new InjectionToken<ShellSessionSource>('SHELL_SESSION_SOURCE', {
  providedIn: 'root',
  factory: () => ({
    load: async () => { throw new Error('Session source is not connected'); },
    logout: async () => { /* No session exists. */ },
  }),
});

export type ShellLoadState =
  | { readonly kind: 'loading' }
  | { readonly kind: 'ready'; readonly session: ShellSession }
  | { readonly kind: 'error' };

@Injectable({ providedIn: 'root' })
export class ShellSessionStore {
  private readonly source = inject(SHELL_SESSION_SOURCE);
  private readonly current = signal<ShellLoadState>({ kind: 'loading' });
  private pending: Promise<void> | undefined;

  readonly state = this.current.asReadonly();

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
