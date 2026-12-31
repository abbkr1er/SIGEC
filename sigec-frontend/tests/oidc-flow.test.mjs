import assert from 'node:assert/strict';
import test from 'node:test';
import { acceptTokenResponse, authorizationCode, authorizationUrl, pkceChallenge } from '../src/app/core/oidc-flow.ts';

const config = { issuer: 'http://127.0.0.1:8080/realms/sigec-poc', clientId: 'sigec-angular' };
const pending = { state: 'synthetic-state', nonce: 'synthetic-nonce', verifier: 'v'.repeat(43), createdAt: 0 };
const jwt = (claims) => `${btoa('{}')}.${btoa(JSON.stringify(claims))}.signature`;
const now = 1_800_000_000;
const access = { iss: config.issuer, aud: ['sigec-api'], exp: now + 300, nbf: now - 1 };
const identity = { iss: config.issuer, aud: config.clientId, nonce: pending.nonce, exp: now + 300 };

test('PKCE uses the RFC 7636 S256 challenge and code flow only', async () => {
  const challenge = await pkceChallenge('dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk');
  assert.equal(challenge, 'E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM');
  const url = new URL(authorizationUrl(config, 'http://127.0.0.1:4200/auth/callback', pending, challenge));
  assert.equal(url.searchParams.get('response_type'), 'code');
  assert.equal(url.searchParams.get('code_challenge_method'), 'S256');
  assert.equal(url.searchParams.get('state'), pending.state);
  assert.equal(url.searchParams.get('nonce'), pending.nonce);
  assert.equal(url.searchParams.get('redirect_uri'), 'http://127.0.0.1:4200/auth/callback');
  assert.equal(url.searchParams.has('response_mode'), false);
});

test('client rejects absent audience, wrong issuer or nonce, and expired tokens', () => {
  const token = (accessClaims, identityClaims) => ({
    access_token: jwt(accessClaims), id_token: jwt(identityClaims),
  });
  assert.equal(acceptTokenResponse(config, pending, token(access, identity), now).expiresAt, now + 300);
  assert.throws(() => acceptTokenResponse(config, pending,
    token({ ...access, aud: ['sigec-angular'] }, identity), now));
  assert.throws(() => acceptTokenResponse(config, pending,
    token({ ...access, iss: 'https://foreign.example.test' }, identity), now));
  assert.throws(() => acceptTokenResponse(config, pending,
    token(access, { ...identity, nonce: 'wrong' }), now));
  assert.throws(() => acceptTokenResponse(config, pending,
    token({ ...access, exp: now - 1 }, identity), now));
  assert.throws(() => acceptTokenResponse(config, pending,
    token({ ...access, nbf: now + 30 }, identity), now));
});

test('callback refuses stale or mismatched authorization state', () => {
  const params = new URLSearchParams({ code: 'synthetic-code', state: pending.state });
  assert.equal(authorizationCode(params, pending, 300_000), 'synthetic-code');
  assert.throws(() => authorizationCode(params, pending, 300_001));
  assert.throws(() => authorizationCode(new URLSearchParams({ code: 'synthetic-code', state: 'wrong' }), pending, 0));
  assert.throws(() => authorizationCode(new URLSearchParams({ error: 'access_denied', state: pending.state }), pending, 0));
});
