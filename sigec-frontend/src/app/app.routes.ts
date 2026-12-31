import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { canOpenSection, NAVIGATION } from './core/navigation';
import { ShellSessionStore } from './core/shell-session';
import type { SectionId } from './core/shell-types';
import { HomePage, MessagePage, SectionPage } from './layouts/pages';

const sectionGuard: CanActivateFn = async (route) => {
  const store = inject(ShellSessionStore);
  const router = inject(Router);
  const state = await store.ensureLoaded();
  if (state.kind !== 'ready') return router.createUrlTree(['/unavailable']);
  return canOpenSection(state.session, route.data['section'] as SectionId)
    ? true : router.createUrlTree(['/access-denied']);
};

export const routes: Routes = [
  { path: '', pathMatch: 'full', component: HomePage },
  ...NAVIGATION.map((item) => ({
    path: item.path.slice(1),
    component: SectionPage,
    canActivate: [sectionGuard],
    data: { section: item.section },
  })),
  { path: 'help', component: MessagePage, data: { kind: 'help' } },
  { path: 'auth/callback', component: MessagePage, data: { kind: 'unavailable' } },
  { path: 'access-denied', component: MessagePage, data: { kind: 'denied' } },
  { path: 'unavailable', component: MessagePage, data: { kind: 'unavailable' } },
  { path: '**', component: MessagePage, data: { kind: 'not-found' } },
];
