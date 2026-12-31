import { Component, EventEmitter, Input, Output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';

@Component({
  selector: 'app-loading-panel',
  standalone: true,
  imports: [MatProgressBarModule],
  template: `
    <section class="state-panel" role="status" aria-live="polite">
      <span class="state-symbol" aria-hidden="true">···</span>
      <h1>{{ title }}</h1>
      <p>{{ message }}</p>
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="loadingLabel"></mat-progress-bar>
    </section>
  `,
})
export class LoadingPanel {
  @Input({ required: true }) title = '';
  @Input({ required: true }) message = '';
  @Input({ required: true }) loadingLabel = '';
}

@Component({
  selector: 'app-error-panel',
  standalone: true,
  imports: [MatButtonModule],
  template: `
    <section class="state-panel error-panel" role="alert">
      <span class="state-symbol" aria-hidden="true">!</span>
      <h1>{{ title }}</h1>
      <p>{{ message }}</p>
      <button mat-flat-button type="button" (click)="retry.emit()">{{ retryLabel }}</button>
    </section>
  `,
})
export class ErrorPanel {
  @Input({ required: true }) title = '';
  @Input({ required: true }) message = '';
  @Input({ required: true }) retryLabel = '';
  @Output() readonly retry = new EventEmitter<void>();
}

@Component({
  selector: 'app-empty-state',
  standalone: true,
  template: `
    <section class="state-panel" role="status">
      <span class="state-symbol" aria-hidden="true">—</span>
      <h2>{{ title }}</h2>
      <p>{{ message }}</p>
    </section>
  `,
})
export class EmptyState {
  @Input({ required: true }) title = '';
  @Input({ required: true }) message = '';
}
