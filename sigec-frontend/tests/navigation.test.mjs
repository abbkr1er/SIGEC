import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import { canOpenSection, navigationFor } from '../src/app/core/navigation.ts';

const session = (profile, allowedSections) => ({
  profile, allowedSections, institution: 'Synthetic institution', country: 'ZZ',
});

test('a displayed profile never grants a section on its own', () => {
  assert.deepEqual(navigationFor(session('bank', [])), []);
  assert.equal(canOpenSection(session('bank', []), 'dossiers'), false);
});

test('navigation intersects server sections with the active workspace profile', () => {
  assert.deepEqual(navigationFor(session('bank', ['dossiers', 'transfers', 'audit']))
    .map((item) => item.section), ['dossiers', 'transfers']);
  assert.deepEqual(navigationFor(session('regional', ['overview', 'dossiers', 'reports']))
    .map((item) => item.section), ['overview', 'reports']);
  assert.deepEqual(navigationFor(session('administration', ['dossiers', 'institutions', 'audit']))
    .map((item) => item.section), ['institutions', 'audit']);
  assert.equal(canOpenSection(session('national', ['tasks']), 'tasks'), true);
  assert.equal(canOpenSection(session('national', ['tasks']), 'audit'), false);
});

test('French and English shell dictionaries contain the same keys', () => {
  const fr = JSON.parse(readFileSync(new URL('../src/assets/i18n/fr.json', import.meta.url)));
  const en = JSON.parse(readFileSync(new URL('../src/assets/i18n/en.json', import.meta.url)));
  assert.deepEqual(Object.keys(fr).sort(), Object.keys(en).sort());
});
