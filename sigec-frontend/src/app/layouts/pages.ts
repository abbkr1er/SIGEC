import { Component, computed, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { navigationFor } from '../core/navigation';
import { ShellSessionStore } from '../core/shell-session';
import type { SectionId } from '../core/shell-types';
import { UiLanguage } from '../core/ui-language';
import { EmptyState } from '../shared/state-panels';

@Component({
  standalone: true,
  imports: [RouterLink, EmptyState],
  template: `
    <nav class="breadcrumbs" [attr.aria-label]="language.text().breadcrumb">{{ language.text().home }}</nav>
    <header class="page-header">
      <p class="eyebrow">{{ language.text().workspaces }}</p>
      <h1>{{ language.text().welcome }}</h1>
      <p>{{ language.text().welcomeMessage }}</p>
    </header>
    @if (items().length) {
      <div class="workspace-cards">
        @for (item of items(); track item.section) {
          <a class="workspace-card" [routerLink]="item.path">
            <span class="card-mark" aria-hidden="true"></span>
            <strong>{{ language.text()[item.section] }}</strong>
            <span class="card-arrow" aria-hidden="true">↗</span>
          </a>
        }
      </div>
    } @else {
      <app-empty-state [title]="language.text().emptyTitle"
        [message]="language.text().emptyMessage" />
    }
  `,
})
export class HomePage {
  readonly language = inject(UiLanguage);
  private readonly store = inject(ShellSessionStore);
  readonly items = computed(() => {
    const state = this.store.state();
    return state.kind === 'ready' ? navigationFor(state.session) : [];
  });
}

@Component({
  standalone: true,
  imports: [RouterLink, EmptyState],
  template: `
    <nav class="breadcrumbs" [attr.aria-label]="language.text().breadcrumb">
      <a routerLink="/">{{ language.text().home }}</a><span aria-hidden="true">/</span>
      <span aria-current="page">{{ language.text()[section] }}</span>
    </nav>
    <header class="page-header">
      <p class="eyebrow">{{ language.text().workspaces }}</p>
      <h1>{{ language.text()[section] }}</h1>
    </header>
    <app-empty-state [title]="language.text()[section]"
      [message]="language.text().sectionPending" />
  `,
})
export class SectionPage {
  readonly language = inject(UiLanguage);
  private readonly route = inject(ActivatedRoute);
  readonly section = this.route.snapshot.data['section'] as SectionId;
}

@Component({
  standalone: true,
  imports: [RouterLink],
  template: `
    <nav class="breadcrumbs" [attr.aria-label]="language.text().breadcrumb">
      <a routerLink="/">{{ language.text().home }}</a><span aria-hidden="true">/</span>
      <span aria-current="page">{{ title() }}</span>
    </nav>
    <section class="state-panel" role="status">
      <span class="state-symbol" aria-hidden="true">i</span>
      <h1>{{ title() }}</h1>
      <p>{{ message() }}</p>
      <a class="text-link" routerLink="/">{{ language.text().backHome }}</a>
    </section>
  `,
})
export class MessagePage {
  readonly language = inject(UiLanguage);
  private readonly route = inject(ActivatedRoute);
  private readonly kind = this.route.snapshot.data['kind'] as 'denied' | 'unavailable' | 'not-found' | 'help';
  readonly title = computed(() => {
    const text = this.language.text();
    return this.kind === 'denied' ? text.accessDenied
      : this.kind === 'unavailable' ? text.unavailable
      : this.kind === 'help' ? text.help : text.notFound;
  });
  readonly message = computed(() => {
    const text = this.language.text();
    return this.kind === 'denied' ? text.accessDeniedMessage
      : this.kind === 'unavailable' ? text.unavailableMessage
      : this.kind === 'help' ? text.helpMessage : text.notFoundMessage;
  });
}
