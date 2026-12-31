export interface OidcConfig {
  readonly issuer: string;
  readonly clientId: string;
}

export interface PendingAuthorization {
  readonly state: string;
  readonly nonce: string;
  readonly verifier: string;
  readonly createdAt: number;
}

export interface AcceptedToken {
  readonly accessToken: string;
  readonly idToken: string;
  readonly expiresAt: number;
}

function base64Url(bytes: Uint8Array): string {
  return btoa(String.fromCharCode(...bytes)).replaceAll('+', '-').replaceAll('/', '_').replaceAll('=', '');
}

export function randomUrlSafe(bytes = 32): string {
  return base64Url(crypto.getRandomValues(new Uint8Array(bytes)));
}

export async function pkceChallenge(verifier: string): Promise<string> {
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier));
  return base64Url(new Uint8Array(digest));
}

export function oidcEndpoint(config: OidcConfig, path: string): string {
  const issuer = new URL(config.issuer);
  if (issuer.protocol !== 'https:' && !(issuer.protocol === 'http:' && issuer.hostname === '127.0.0.1')) {
    throw new Error('OIDC issuer must use HTTPS or loopback HTTP');
  }
  if (issuer.search || issuer.hash || issuer.pathname.endsWith('/')) throw new Error('Invalid OIDC issuer');
  return `${issuer.href}/protocol/openid-connect/${path}`;
}

export function authorizationUrl(config: OidcConfig, redirectUri: string,
    pending: PendingAuthorization, challenge: string): string {
  const url = new URL(oidcEndpoint(config, 'auth'));
  url.searchParams.set('client_id', config.clientId);
  url.searchParams.set('redirect_uri', redirectUri);
  url.searchParams.set('response_type', 'code');
  url.searchParams.set('scope', 'openid');
  url.searchParams.set('state', pending.state);
  url.searchParams.set('nonce', pending.nonce);
  url.searchParams.set('code_challenge', challenge);
  url.searchParams.set('code_challenge_method', 'S256');
  return url.href;
}

export function authorizationCode(params: URLSearchParams, pending: PendingAuthorization,
    nowMilliseconds: number): string {
  const code = params.get('code');
  if (params.has('error') || typeof pending.createdAt !== 'number'
      || typeof pending.state !== 'string' || typeof pending.nonce !== 'string'
      || typeof pending.verifier !== 'string' || pending.verifier.length < 43
      || nowMilliseconds - pending.createdAt > 300_000 || pending.createdAt > nowMilliseconds
      || params.get('state') !== pending.state || !code) {
    throw new Error('OIDC authorization response invalid');
  }
  return code;
}

// Client-side claim checks reject obvious mistakes. The API verifies the JWT signature and claims.
function jwtClaims(token: string): Record<string, unknown> {
  const payload = token.split('.')[1];
  if (!payload) throw new Error('Invalid OIDC token');
  const normalized = payload.replaceAll('-', '+').replaceAll('_', '/');
  return JSON.parse(atob(normalized.padEnd(Math.ceil(normalized.length / 4) * 4, '=')));
}

export function acceptTokenResponse(config: OidcConfig, pending: PendingAuthorization,
    data: Record<string, unknown>, nowSeconds: number): AcceptedToken {
  if (typeof data['access_token'] !== 'string' || typeof data['id_token'] !== 'string') {
    throw new Error('Incomplete OIDC token response');
  }
  const access = jwtClaims(data['access_token']);
  const identity = jwtClaims(data['id_token']);
  const validTimes = (claims: Record<string, unknown>) =>
    typeof claims['exp'] === 'number' && claims['exp'] > nowSeconds + 5
    && (typeof claims['nbf'] !== 'number' || claims['nbf'] <= nowSeconds);
  const hasAudience = (value: unknown, expected: string) =>
    value === expected || (Array.isArray(value) && value.includes(expected));
  if (access['iss'] !== config.issuer || !hasAudience(access['aud'], 'sigec-api') || !validTimes(access)
      || identity['iss'] !== config.issuer || !hasAudience(identity['aud'], config.clientId)
      || identity['nonce'] !== pending.nonce || !validTimes(identity)) {
    throw new Error('Invalid OIDC claims');
  }
  return {
    accessToken: data['access_token'], idToken: data['id_token'], expiresAt: access['exp'] as number,
  };
}
