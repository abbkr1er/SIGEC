import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { test } from 'node:test';
import { validateFixture } from './provision-demo-keycloak.mjs';

const fixture = JSON.parse(await readFile(new URL('../docs/kit/13_Donnees/demo.json', import.meta.url)));
const realm = JSON.parse(await readFile(new URL('../sigec-infrastructure/keycloak/sigec-poc-realm.json', import.meta.url)));

test('demo fixture has distinct people, 12 banks and 36 accounts without credentials', () => {
  assert.deepEqual(validateFixture(fixture), { banks: 12, users: 36 });
  const duplicate = structuredClone(fixture);
  duplicate.users[1].personId = duplicate.users[0].personId;
  assert.throws(() => validateFixture(duplicate), /duplicate/);
  const password = structuredClone(fixture);
  password.users[0].password = 'must-not-be-versioned';
  assert.throws(() => validateFixture(password), /Unsafe/);
});

test('realm requires password and OTP, default TOTP enrollment and no versioned users', () => {
  assert.equal(realm.browserFlow, 'sigec-browser');
  const flow = realm.authenticationFlows.find(item => item.alias === realm.browserFlow);
  assert.ok(flow);
  for (const authenticator of ['auth-username-password-form', 'auth-otp-form']) {
    assert.equal(flow.authenticationExecutions.find(item => item.authenticator === authenticator)?.requirement,
      'REQUIRED');
  }
  assert.equal(realm.requiredActions.find(item => item.alias === 'CONFIGURE_TOTP')?.defaultAction, true);
  assert.equal(realm.users, undefined);
});
