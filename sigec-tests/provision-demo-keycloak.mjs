import { randomBytes } from 'node:crypto';
import { readFile, mkdir, writeFile } from 'node:fs/promises';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const fixture = JSON.parse(await readFile(join(root, 'docs/kit/13_Donnees/demo.json'), 'utf8'));
const secrets = join(root, '.secrets');
const url = 'http://127.0.0.1:8080';
const issuer = `${url}/realms/sigec-poc`;

export function validateFixture(data) {
  const expectedCountries = new Set(['CM', 'CF', 'CG', 'GA', 'GQ', 'TD']);
  const countryCodes = new Set(data.countries.map(country => country.code));
  if (countryCodes.size !== 6 || [...expectedCountries].some(code => !countryCodes.has(code))) {
    throw new Error('Expected six CEMAC fixture countries');
  }
  if (data.banks.length !== 12 || data.users.length !== 36) {
    throw new Error('Expected 12 banks and 36 users');
  }
  for (const code of expectedCountries) {
    if (data.banks.filter(bank => bank.country === code).length !== 2) {
      throw new Error(`Expected two banks for ${code}`);
    }
  }
  const bankCodes = new Set(data.banks.map(bank => bank.code));
  if (bankCodes.size !== 12) throw new Error('Duplicate bank code');
  const people = new Set();
  const usernames = new Set();
  const roles = new Map();
  for (const user of data.users) {
    if (!/^[0-9a-f-]{36}$/.test(user.personId) || !/^demo-[a-z0-9_-]+$/.test(user.username)
        || user.email !== `${user.username}@example.invalid`
        || 'password' in user || 'subject' in user || 'credentials' in user
        || people.has(user.personId) || usernames.has(user.username)) {
      throw new Error('Unsafe or duplicate user fixture');
    }
    people.add(user.personId);
    usernames.add(user.username);
    roles.set(user.role, (roles.get(user.role) ?? 0) + 1);
    if (user.role.startsWith('BANK_') && !bankCodes.has(user.institution)) {
      throw new Error('Bank role without fixture institution');
    }
    if (user.role === 'NATIONAL_REVIEWER' && !countryCodes.has(user.country)) {
      throw new Error('National reviewer without fixture country');
    }
  }
  const expectedRoles = new Map([
    ['BANK_MAKER', 12], ['BANK_CHECKER', 12], ['NATIONAL_REVIEWER', 6],
    ['REGULATORY_MAKER', 1], ['REGULATORY_CHECKER', 1],
    ['REGIONAL_SUPERVISOR', 1], ['AUDITOR', 1], ['ADMIN', 1], ['OPS', 1],
  ]);
  if (roles.size !== expectedRoles.size
      || [...expectedRoles].some(([role, count]) => roles.get(role) !== count)) {
    throw new Error('Unexpected role distribution');
  }
  return { banks: data.banks.length, users: data.users.length };
}

async function keycloak(path, token, options = {}) {
  const response = await fetch(`${url}${path}`, {
    ...options,
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json', ...options.headers },
  });
  if (!response.ok) throw new Error(`Keycloak HTTP ${response.status} for ${path.split('?')[0]}`);
  return response;
}

async function findUser(username, token) {
  const response = await keycloak(`/admin/realms/sigec-poc/users?username=${encodeURIComponent(username)}&exact=true`, token);
  const users = await response.json();
  if (users.length > 1) throw new Error(`Duplicate Keycloak username: ${username}`);
  return users[0];
}

async function apply() {
  if (process.platform === 'win32' && process.env.SIGEC_DEMO_WRAPPED !== '1') {
    throw new Error('On Windows use provision-demo-local.ps1 to protect generated secrets');
  }
  const adminPassword = (await readFile(join(secrets, 'keycloak-admin-password'), 'utf8')).trim();
  const form = new URLSearchParams({ grant_type: 'password', client_id: 'admin-cli',
    username: 'sigec-local-admin', password: adminPassword });
  const login = await fetch(`${url}/realms/master/protocol/openid-connect/token`, {
    method: 'POST', body: form,
  });
  if (!login.ok) throw new Error(`Keycloak admin login HTTP ${login.status}`);
  const token = (await login.json()).access_token;
  const realm = await (await keycloak('/admin/realms/sigec-poc', token)).json();
  if (realm.browserFlow !== 'sigec-browser') throw new Error('MFA browser flow unavailable');
  const executions = await (await keycloak(
    '/admin/realms/sigec-poc/authentication/flows/sigec-browser/executions', token)).json();
  const required = executions.filter(item => item.requirement === 'REQUIRED');
  if (!required.some(item => item.providerId === 'auth-username-password-form')
      || !required.some(item => item.providerId === 'auth-otp-form')) {
    throw new Error('Password and OTP must both be REQUIRED');
  }
  const totpAction = await (await keycloak(
    '/admin/realms/sigec-poc/authentication/required-actions/CONFIGURE_TOTP', token)).json();
  if (!totpAction.enabled || !totpAction.defaultAction) {
    throw new Error('Default TOTP enrollment unavailable');
  }

  await mkdir(join(secrets, 'demo-users'), { recursive: true, mode: 0o700 });
  const subjects = [];
  let created = 0;
  for (const user of fixture.users) {
    let existing = await findUser(user.username, token);
    if (!existing) {
      const passwordPath = join(secrets, 'demo-users', `${user.username}.password`);
      let password;
      try {
        password = (await readFile(passwordPath, 'utf8')).trim();
      } catch (error) {
        if (error.code !== 'ENOENT') throw error;
        password = randomBytes(32).toString('base64url');
        await writeFile(passwordPath, password, { flag: 'wx', mode: 0o600 });
      }
      const response = await keycloak('/admin/realms/sigec-poc/users', token, {
        method: 'POST', body: JSON.stringify({ username: user.username, email: user.email,
          enabled: true, emailVerified: false, requiredActions: ['UPDATE_PASSWORD', 'CONFIGURE_TOTP'],
          credentials: [{ type: 'password', value: password, temporary: true }] }),
      });
      if (response.status !== 201) throw new Error('Unexpected Keycloak creation response');
      created += 1;
      existing = await findUser(user.username, token);
    }
    if (!existing || existing.email !== user.email || !existing.enabled
        || (!existing.totp && !existing.requiredActions?.includes('CONFIGURE_TOTP'))) {
      throw new Error(`Unsafe existing Keycloak account: ${user.username}`);
    }
    subjects.push({ username: user.username, personId: user.personId, subject: existing.id });
  }
  await writeFile(join(secrets, 'demo-subjects.json'), JSON.stringify({ issuer, subjects }, null, 2),
    { mode: 0o600 });
  const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
  if (subjects.some(item => !uuid.test(item.personId) || !uuid.test(item.subject))) {
    throw new Error('Keycloak returned an invalid subject identifier');
  }
  const statements = [
    'BEGIN;',
    `DO $$ BEGIN IF current_database() <> 'sigec_demo' THEN RAISE EXCEPTION 'Demo database required'; END IF; END $$;`,
  ];
  for (const item of subjects) {
    statements.push(`INSERT INTO access.person(id,display_name,status) VALUES ('${item.personId}','${item.username}','ACTIVE') ON CONFLICT (id) DO NOTHING;`);
    statements.push(`INSERT INTO access.account(person_id,issuer,subject,kind,status) VALUES ('${item.personId}','${issuer}','${item.subject}','HUMAN','ACTIVE') ON CONFLICT (issuer,subject) DO NOTHING;`);
  }
  const expected = subjects.map(item => `('${item.personId}'::uuid,'${item.subject}')`).join(',\n');
  statements.push(`DO $$ BEGIN IF EXISTS (
    SELECT 1 FROM (VALUES ${expected}) AS expected(person_id,subject)
    LEFT JOIN access.person p ON p.id=expected.person_id
    LEFT JOIN access.account a ON a.person_id=expected.person_id AND a.issuer='${issuer}' AND a.subject=expected.subject
    WHERE p.status IS DISTINCT FROM 'ACTIVE' OR a.status IS DISTINCT FROM 'ACTIVE' OR a.kind IS DISTINCT FROM 'HUMAN'
  ) THEN RAISE EXCEPTION 'Demo identity mapping incomplete'; END IF; END $$;`);
  statements.push('COMMIT;');
  await writeFile(join(secrets, 'demo-identity.sql'), statements.join('\n') + '\n', { mode: 0o600 });
  console.log(`Keycloak demo users verified: ${subjects.length}; newly created: ${created}`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const mode = process.argv[2];
  const summary = validateFixture(fixture);
  if (mode === '--check') console.log(`Fixture valid: ${summary.banks} banks, ${summary.users} users`);
  else if (mode === '--apply') await apply();
  else throw new Error('Usage: node provision-demo-keycloak.mjs --check|--apply');
}
