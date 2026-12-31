import { computed, Injectable, signal } from '@angular/core';
import en from '../../assets/i18n/en.json';
import fr from '../../assets/i18n/fr.json';

export type UiLanguageCode = 'fr' | 'en';
export type UiCopy = typeof fr;

@Injectable({ providedIn: 'root' })
export class UiLanguage {
  readonly code = signal<UiLanguageCode>('fr');
  readonly text = computed<UiCopy>(() => (this.code() === 'fr' ? fr : en));

  toggle(): void {
    this.code.update((current) => (current === 'fr' ? 'en' : 'fr'));
    document.documentElement.lang = this.code();
  }
}
