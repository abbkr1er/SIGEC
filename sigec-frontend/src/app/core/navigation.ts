import type { SectionId, ShellSession, WorkspaceProfile } from './shell-types';

export interface NavItem {
  readonly section: SectionId;
  readonly path: string;
  readonly profiles: readonly WorkspaceProfile[];
}

export const NAVIGATION: readonly NavItem[] = [
  { section: 'overview', path: '/overview', profiles: ['national', 'regional'] },
  { section: 'operations', path: '/operations', profiles: ['regional'] },
  { section: 'dossiers', path: '/dossiers', profiles: ['bank', 'national'] },
  { section: 'transfers', path: '/transfers', profiles: ['bank'] },
  { section: 'repatriations', path: '/repatriations', profiles: ['bank'] },
  { section: 'retrocession', path: '/retrocession', profiles: ['bank'] },
  { section: 'allocation', path: '/fx-requests', profiles: ['bank'] },
  { section: 'tasks', path: '/tasks', profiles: ['bank', 'national'] },
  { section: 'tracking', path: '/tracking', profiles: ['bank'] },
  { section: 'regulatory', path: '/regulatory/rules', profiles: ['regional'] },
  { section: 'compliance', path: '/compliance', profiles: ['regional'] },
  { section: 'alerts', path: '/alerts', profiles: ['national'] },
  { section: 'reports', path: '/reports', profiles: ['national', 'regional'] },
  { section: 'reconciliation', path: '/reconciliation', profiles: ['regional'] },
  { section: 'referentials', path: '/referentials', profiles: ['administration'] },
  { section: 'institutions', path: '/institutions', profiles: ['administration'] },
  { section: 'access', path: '/access', profiles: ['administration'] },
  { section: 'audit', path: '/audit', profiles: ['administration'] },
  { section: 'notifications', path: '/notifications', profiles: ['administration'] },
  { section: 'integrations', path: '/integrations', profiles: ['administration'] },
];

export function navigationFor(session: ShellSession): readonly NavItem[] {
  const allowed = new Set(session.allowedSections);
  return NAVIGATION.filter((item) => item.profiles.includes(session.profile) && allowed.has(item.section));
}

export function canOpenSection(session: ShellSession, section: SectionId): boolean {
  return navigationFor(session).some((item) => item.section === section);
}
