import type { CsrfInfo } from './types';

/** Fehler einer API-Anfrage mit HTTP-Status und lesbarer Meldung. */
export class ApiError extends Error {
  constructor(public readonly status: number, message: string) {
    super(message);
    this.name = 'ApiError';
  }
}

// CSRF-Token der aktuellen Session (kommt mit GET /auth/me), nötig für POST/PUT/DELETE
let csrf: CsrfInfo | null = null;
let unauthorizedHandler: () => void = () => {};

export function setCsrf(info: CsrfInfo | null) {
  csrf = info;
}

export function csrfHeaders(): Record<string, string> {
  return csrf ? { [csrf.headerName]: csrf.token } : {};
}

/** Wird aufgerufen, wenn der Server 401 meldet (z. B. Session abgelaufen). */
export function onUnauthorized(handler: () => void) {
  unauthorizedHandler = handler;
}

/** Meldung aus Problem Details ({detail}) oder eigenen Fehlern ({error}). */
export async function errorMessage(r: Response): Promise<string> {
  try {
    const j = await r.json();
    return j.detail || j.error || j.message || `Fehler ${r.status}`;
  } catch {
    return `Fehler ${r.status}`;
  }
}

async function check(r: Response): Promise<Response> {
  if (r.status === 401) {
    unauthorizedHandler();
    throw new ApiError(401, 'Nicht angemeldet');
  }
  if (!r.ok) throw new ApiError(r.status, await errorMessage(r));
  return r;
}

export async function apiGet<T>(url: string): Promise<T> {
  const r = await fetch(url, { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
  return (await check(r)).json();
}

export async function apiSend<T>(method: 'POST' | 'PUT' | 'DELETE', url: string, body?: unknown): Promise<T> {
  const r = await fetch(url, {
    method,
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json', Accept: 'application/json', ...csrfHeaders() },
    body: body === undefined ? undefined : JSON.stringify(body)
  });
  await check(r);
  const text = await r.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** POST mit Server-Sent-Events-Antwort (EventSource kann kein POST). */
export async function apiStream(url: string, body: unknown, signal?: AbortSignal): Promise<Response> {
  const r = await fetch(url, {
    method: 'POST',
    credentials: 'same-origin',
    signal,
    headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream', ...csrfHeaders() },
    body: JSON.stringify(body)
  });
  return check(r);
}
