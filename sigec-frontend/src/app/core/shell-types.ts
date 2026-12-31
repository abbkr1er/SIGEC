export type WorkspaceProfile = 'bank' | 'national' | 'regional' | 'administration';

export type SectionId =
  | 'overview'
  | 'operations'
  | 'dossiers'
  | 'transfers'
  | 'repatriations'
  | 'retrocession'
  | 'allocation'
  | 'tasks'
  | 'tracking'
  | 'regulatory'
  | 'compliance'
  | 'alerts'
  | 'reports'
  | 'reconciliation'
  | 'referentials'
  | 'institutions'
  | 'access'
  | 'audit'
  | 'notifications'
  | 'integrations';

/** Filled only by a future trusted session and capabilities adapter. */
export interface ShellSession {
  readonly personId: string;
  readonly profile: WorkspaceProfile;
  readonly institution: string;
  readonly country: string;
  readonly allowedSections: readonly SectionId[];
}
