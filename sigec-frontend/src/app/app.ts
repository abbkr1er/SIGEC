import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { navigationFor } from './core/navigation';
import { OidcSession } from './core/oidc-session';
import { ShellSessionStore } from './core/shell-session';
import { UiLanguage } from './core/ui-language';
import { ErrorPanel, LoadingPanel } from './shared/state-panels';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet, MatButtonModule, ErrorPanel, LoadingPanel],
  template: `
    <a class="skip-link" href="#main-content">{{ language.text().skipContent }}</a>
    <div class="demo-banner" role="note">{{ language.text().pocBanner }}</div>
    <div class="app-frame">
      <header class="topbar">
        <a class="brand" routerLink="/" [attr.aria-label]="language.text().product + ' — ' + language.text().home">
          <span class="brand-mark" aria-hidden="true">S</span>
          <span class="brand-name"><strong>{{ language.text().product }}</strong>
            <small>{{ language.text().productSubtitle }}</small></span>
        </a>
        <div class="topbar-actions">
          <button class="header-link" type="button" [attr.aria-expanded]="showHelp()"
            (click)="showHelp.update((open) => !open)">{{ language.text().help }}</button>
          <button mat-button type="button" class="language-button" (click)="language.toggle()"
            [attr.aria-label]="language.text().language">
            {{ language.code().toUpperCase() }} <span aria-hidden="true">⌄</span>
          </button>
          @if (readySession() || oidc.authenticated()) {
            <button mat-button type="button" class="logout-button" (click)="logout()">
              {{ language.text().logout }}
            </button>
          }
        </div>
      </header>
      @if (showHelp()) {
        <section class="help-panel" role="region" [attr.aria-label]="language.text().help">
          {{ language.text().helpMessage }}
        </section>
      }
      @if (readySession(); as session) {
        <div class="scope-bar" [attr.aria-label]="language.text().activeScope">
          <div><span>{{ language.text().institution }}</span><strong>{{ session.institution }}</strong></div>
          <div><span>{{ language.text().country }}</span><strong>{{ session.country }}</strong></div>
          <div><span>{{ language.text().profile }}</span><strong>{{ profileLabel() }}</strong></div>
        </div>
      }
      <div class="shell-body">
        @if (readySession()) {
          <button class="mobile-menu" type="button" [attr.aria-expanded]="menuOpen()"
            aria-controls="workspace-nav" (click)="menuOpen.update((open) => !open)">
            <span aria-hidden="true">☰</span> {{ language.text().menu }}
          </button>
          <aside class="sidebar" id="workspace-nav" [class.open]="menuOpen()">
            <p class="sidebar-heading">{{ language.text().workspaces }}</p>
            <nav [attr.aria-label]="language.text().workspaces">
              <a routerLink="/" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }"
                (click)="menuOpen.set(false)">{{ language.text().home }}</a>
              @for (item of items(); track item.section) {
                <a [routerLink]="item.path" routerLinkActive="active"
                  (click)="menuOpen.set(false)">{{ language.text()[item.section] }}</a>
              }
            </nav>
          </aside>
        }
        <main id="main-content" class="content" tabindex="-1">
          @if (loading()) {
            <app-loading-panel [title]="language.text().loadingTitle"
              [message]="language.text().loadingMessage"
              [loadingLabel]="language.text().loadingLabel" />
          } @else if (hasError()) {
            <app-error-panel [title]="language.text().errorTitle"
              [message]="language.text().errorMessage"
              [retryLabel]="language.text().retry" (retry)="reload()" />
            @if (oidc.authenticated()) {
              <p class="auth-note" role="status">{{ language.text().identityPending }}</p>
            } @else {
              <div class="auth-actions"><button mat-flat-button type="button" (click)="login()">
                {{ language.text().signIn }}
              </button></div>
            }
            @if (authError()) {
              <p class="auth-note" role="alert">{{ language.text().signInError }}</p>
            }
          } @else {
            <router-outlet />
          }
        </main>
      </div>
    </div>
  `,
})
export class App implements OnInit {
  readonly language = inject(UiLanguage);
  readonly oidc = inject(OidcSession);
  private readonly store = inject(ShellSessionStore);
  private readonly router = inject(Router);
  readonly menuOpen = signal(false);
  readonly showHelp = signal(false);
  readonly authError = signal(false);
  readonly readySession = computed(() => {
    const state = this.store.state();
    return state.kind === 'ready' ? state.session : null;
  });
  readonly loading = computed(() => this.store.state().kind === 'loading');
  readonly hasError = computed(() => this.store.state().kind === 'error');
  readonly items = computed(() => {
    const session = this.readySession();
    return session ? navigationFor(session) : [];
  });
  readonly profileLabel = computed(() => {
    const profile = this.readySession()?.profile;
    const text = this.language.text();
    return profile === 'bank' ? text.profileBank
      : profile === 'national' ? text.profileNational
      : profile === 'regional' ? text.profileRegional
      : profile === 'administration' ? text.profileAdministration : text.unknown;
  });

  ngOnInit(): void {
    if (location.pathname === '/auth/callback') {
      void this.oidc.completeCallback()
        .catch(() => { this.oidc.clear(); this.authError.set(true); })
        .finally(() => { void this.router.navigateByUrl('/').then(() => this.reload()); });
    } else {
      this.reload();
    }
  }

  reload(): void {
    void this.store.load();
  }

  logout(): void {
    void this.store.logout().then(() => this.oidc.signOut());
  }

  login(): void {
    this.authError.set(false);
    void this.oidc.signIn().catch(() => this.authError.set(true));
  }
}
