import { vi } from 'vitest';

type Handler = (init: RequestInit | undefined, url: string) => Response | Promise<Response>;

export const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

/** Antwort mit Server-Sent Events, die in mehreren Chunks ankommt. */
export function sse(events: [string, unknown][]): Response {
  const text = events.map(([e, d]) => `event:${e}\ndata:${JSON.stringify(d)}\n\n`).join('');
  const mid = Math.floor(text.length / 2);
  const stream = new ReadableStream<Uint8Array>({
    start(controller) {
      const enc = new TextEncoder();
      controller.enqueue(enc.encode(text.slice(0, mid)));
      controller.enqueue(enc.encode(text.slice(mid)));
      controller.close();
    }
  });
  return new Response(stream, { status: 200, headers: { 'Content-Type': 'text/event-stream' } });
}

/** Ersetzt fetch durch Routen "METHOD /pfad" -> Handler; unbekannte Routen liefern 404. */
export function mockFetch(routes: Record<string, Handler>) {
  const calls: { method: string; url: string; init?: RequestInit }[] = [];
  const fn = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = typeof input === 'string' ? input : input.toString();
    const method = (init?.method ?? 'GET').toUpperCase();
    calls.push({ method, url, init });
    const handler = routes[`${method} ${url}`];
    return handler ? handler(init, url) : json({ error: 'not found' }, 404);
  });
  vi.stubGlobal('fetch', fn);
  return calls;
}
