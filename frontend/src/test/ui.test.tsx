import type { ReactNode } from 'react';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { afterEach, vi } from 'vitest';
import { AuthProvider } from '../auth/AuthContext';
import { App } from '../App';
import { ChatWidget } from '../components/ChatWidget';
import { PlayerDrawer } from '../components/PlayerDrawer';
import { Avatar } from '../components/ui';
import { UsersPage } from '../pages/UsersPage';
import { buildClubModel } from '../lib/model';
import { setCsrf } from '../api/client';
import { json, mockFetch, sse } from './fetchMock';
import type { Me, RawSkill, RawTeam } from '../api/types';

const CSRF = { headerName: 'X-CSRF-TOKEN', parameterName: '_csrf', token: 'tok-1' };
const ADMIN: Me = { username: 'admin', roles: ['ADMIN'], csrf: CSRF };
const USER: Me = { username: 'user', roles: ['USER'], csrf: CSRF };

const SKILLS: RawSkill[] = [{ skillID: 1, skill: 'Attack' }];
const TEAMS: RawTeam[] = [{
  teamID: 1, name: 'FC Barcelona', netWorth: 1000, stadium: { stadiumID: 2, name: 'Camp Nou', ort: 'Barcelona' },
  coaches: [{ coachID: 3, name: 'Luis Enrique', players: [] }], // Trainer über das Team, nicht über coach.players
  players: [{ playerID: 9, name: 'Lionel Messi', skills: [{ key: { skillID: 1, playerID: 9 }, skillLevel: 98 }] }]
}, {
  teamID: 4, name: 'Real Madrid', netWorth: 500, stadium: null, coaches: [], players: []
}];

function wrap(children: ReactNode) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(<QueryClientProvider client={client}><AuthProvider>{children}</AuthProvider></QueryClientProvider>);
}

const dataRoutes = {
  'GET /teams': () => json(TEAMS),
  'GET /skills': () => json(SKILLS),
  'GET /stats/teams': () => json([{ teamID: 1, name: 'FC Barcelona', playerCount: 1, averageSkill: 98, netWorth: 1000, bestPlayer: 'Lionel Messi' }]),
  'GET /stats/skills': () => json([{ skillID: 1, skill: 'Attack', playerCount: 1, averageLevel: 98, bestLevel: 98, bestPlayer: 'Lionel Messi' }])
};

afterEach(() => {
  vi.unstubAllGlobals();
  setCsrf(null);
  window.location.hash = '';
});

describe('Anmeldung', () => {
  it('zeigt ohne Session das Login und meldet falsches Passwort', async () => {
    mockFetch({
      'GET /auth/me': () => json({}, 401),
      'GET /auth/csrf': () => json(CSRF),
      'POST /login': () => json({ error: 'Benutzername oder Passwort falsch' }, 401)
    });
    wrap(<App />);
    await userEvent.type(await screen.findByLabelText('Benutzername'), 'admin');
    await userEvent.type(screen.getByLabelText('Passwort'), 'falsch');
    await userEvent.click(screen.getByRole('button', { name: /anmelden/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Benutzername oder Passwort falsch');
  });

  it('meldet an (mit CSRF-Token) und zeigt danach die Übersicht', async () => {
    let loggedIn = false;
    const calls = mockFetch({
      'GET /auth/me': () => (loggedIn ? json(ADMIN) : json({}, 401)),
      'GET /auth/csrf': () => json(CSRF),
      'POST /login': () => { loggedIn = true; return json({ username: 'admin' }); },
      ...dataRoutes
    });
    wrap(<App />);
    await userEvent.type(await screen.findByLabelText('Benutzername'), 'admin');
    await userEvent.type(screen.getByLabelText('Passwort'), 'admin');
    await userEvent.click(screen.getByRole('button', { name: /anmelden/i }));

    expect(await screen.findByRole('heading', { name: 'Übersicht' })).toBeInTheDocument();
    expect(await screen.findByText('Top 10 Spieler')).toBeInTheDocument();
    const login = calls.find(c => c.method === 'POST' && c.url === '/login')!;
    expect(String(login.init?.body)).toContain('_csrf=tok-1');
    // Admin sieht die Benutzerverwaltung in der Navigation
    expect(screen.getByRole('link', { name: /benutzer/i })).toBeInTheDocument();
  });

  it('USER sieht keine Benutzerverwaltung', async () => {
    mockFetch({ 'GET /auth/me': () => json(USER), ...dataRoutes });
    wrap(<App />);
    expect(await screen.findByRole('link', { name: /spieler/i })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /benutzer/i })).toBeNull();
  });
});

describe('Avatar', () => {
  it('zeigt Initialen ohne Bild und nach Ladefehler', async () => {
    const { container, rerender } = render(<Avatar name="Lionel Messi" />);
    expect(container.textContent).toBe('LM');
    rerender(<Avatar name="Lionel Messi" imageUrl="https://upload.wikimedia.org/x.jpg" />);
    const img = container.querySelector('img')!;
    expect(img).toHaveAttribute('referrerpolicy', 'no-referrer');
    img.dispatchEvent(new Event('error'));
    await waitFor(() => expect(container.querySelector('img')).toBeNull());
    expect(container.textContent).toBe('LM');
  });
});

describe('Spieler-Details', () => {
  const model = buildClubModel(TEAMS, SKILLS);

  it('zeigt Admin-Aktionen nur für Admins', () => {
    const { rerender } = wrap(<PlayerDrawer playerId={9} model={model} isAdmin={false} onClose={() => {}} />);
    expect(screen.getByText('Luis Enrique')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /bearbeiten/i })).toBeNull();
    rerender(<QueryClientProvider client={new QueryClient()}><AuthProvider>
      <PlayerDrawer playerId={9} model={model} isAdmin onClose={() => {}} /></AuthProvider></QueryClientProvider>);
    expect(screen.getByRole('button', { name: /bearbeiten/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /transfer/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /löschen/i })).toBeInTheDocument();
  });

  it('Transfer zeigt die Meldung des Servers bei Ablehnung', async () => {
    setCsrf(CSRF);
    const calls = mockFetch({
      'GET /auth/me': () => json(ADMIN),
      'POST /players/9/transfer': () => json({ status: 409, detail: 'netWorth des Zielteams reicht nicht aus' }, 409)
    });
    wrap(<PlayerDrawer playerId={9} model={model} isAdmin onClose={() => {}} />);
    await userEvent.click(screen.getByRole('button', { name: /transfer/i }));
    await userEvent.selectOptions(screen.getByLabelText('Zielteam'), '4');
    await userEvent.type(screen.getByLabelText(/Ablösesumme/), '600');
    expect(screen.getByText('reicht nicht')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: /transfer ausführen/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent('netWorth des Zielteams reicht nicht aus');
    const post = calls.find(c => c.method === 'POST')!;
    expect(JSON.parse(String(post.init?.body))).toEqual({ targetTeamId: 4, fee: 600 });
    expect((post.init?.headers as Record<string, string>)['X-CSRF-TOKEN']).toBe('tok-1');
  });
});

describe('Benutzerverwaltung', () => {
  it('legt Benutzer mit Rolle an und listet sie', async () => {
    setCsrf(CSRF);
    let users = [{ id: 1, username: 'admin', role: 'ADMIN' }];
    const calls = mockFetch({
      'GET /auth/me': () => json(ADMIN),
      'GET /users': () => json(users),
      'POST /users': init => {
        const body = JSON.parse(String(init?.body));
        const created = { id: 2, username: body.username, role: body.role };
        users = [...users, created];
        return json(created, 201);
      }
    });
    wrap(<UsersPage />);
    expect(await screen.findByText('admin')).toBeInTheDocument();
    // Eigenes Konto: Rolle und Löschen gesperrt
    expect(screen.getByLabelText('Rolle von admin')).toBeDisabled();

    await userEvent.type(screen.getByLabelText(/Benutzername/), 'trainerin');
    await userEvent.type(screen.getByLabelText(/Startpasswort/), 'geheim123');
    await userEvent.selectOptions(screen.getByLabelText('Rolle'), 'ADMIN');
    await userEvent.click(screen.getByRole('button', { name: 'Anlegen' }));

    expect(await screen.findByRole('status')).toHaveTextContent('trainerin wurde als ADMIN angelegt.');
    expect(await screen.findByText('trainerin')).toBeInTheDocument();
    const post = calls.find(c => c.method === 'POST')!;
    expect(JSON.parse(String(post.init?.body))).toEqual({ username: 'trainerin', password: 'geheim123', role: 'ADMIN' });
  });
});

describe('Chat-Widget', () => {
  it('ist zugeklappt, öffnet sich und zeigt Tool-Aufrufe live samt Antwort', async () => {
    setCsrf(CSRF);
    const calls = mockFetch({
      'POST /agent/stream': () => sse([
        ['thinking', { text: 'Ich brauche die Rangliste.' }],
        ['tool_call', { id: 't1', tool: 'get_player_ranking', input: { limit: 1 } }],
        ['tool_result', { id: 't1', tool: 'get_player_ranking', result: '[{"name":"Lionel Messi"}]', error: false }],
        ['answer', { answer: '**Lionel Messi** ist vorn.', toolCalls: [{}], inputTokens: 1200, outputTokens: 80 }]
      ])
    });
    render(<ChatWidget />);
    expect(screen.queryByRole('dialog', { name: 'Assistent' })).toBeNull();
    await userEvent.click(screen.getByRole('button', { name: 'Assistent öffnen' }));
    const dialog = screen.getByRole('dialog', { name: 'Assistent' });

    await userEvent.type(within(dialog).getByLabelText('Frage an den Assistenten'), 'Wer ist der Beste?{Enter}');

    expect(await within(dialog).findByText('Ich brauche die Rangliste.')).toBeInTheDocument();
    expect(within(dialog).getByText('get_player_ranking')).toBeInTheDocument();
    expect(within(dialog).getByText(/1 Eintrag/)).toBeInTheDocument();
    expect(within(dialog).getByText('Lionel Messi', { selector: 'strong' })).toBeInTheDocument();
    expect(within(dialog).getByText(/1 Tool-Aufruf/)).toHaveTextContent(/1.200 Tokens rein/);

    const body = JSON.parse(String(calls[0].init?.body));
    expect(body).toEqual({ question: 'Wer ist der Beste?', history: [] });

    // Zweite Frage schickt die erste Runde als Verlauf mit
    await userEvent.type(within(dialog).getByLabelText('Frage an den Assistenten'), 'Und sein Team?{Enter}');
    await waitFor(() => expect(calls).toHaveLength(2));
    expect(JSON.parse(String(calls[1].init?.body)).history).toEqual([
      { question: 'Wer ist der Beste?', answer: '**Lionel Messi** ist vorn.' }
    ]);
  });

  it('zeigt Fehler wie das Rate-Limit verständlich an', async () => {
    mockFetch({ 'POST /agent/stream': () => json({ error: 'Zu viele Fragen: hoechstens 10 pro Minute.' }, 429) });
    render(<ChatWidget />);
    await userEvent.click(screen.getByRole('button', { name: 'Assistent öffnen' }));
    await userEvent.click(screen.getByRole('button', { name: 'Wer ist der beste Spieler?' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Zu viele Fragen');
  });
});
