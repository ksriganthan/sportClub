import { useEffect, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { BookOpen, LayoutDashboard, LogOut, RefreshCw, Shield, Trophy, UserCog, Users } from 'lucide-react';
import { useAuth } from './auth/AuthContext';
import { useClub } from './api/hooks';
import { LoginPage } from './pages/LoginPage';
import { DashboardPage } from './pages/DashboardPage';
import { PlayersPage } from './pages/PlayersPage';
import { TeamsPage } from './pages/TeamsPage';
import { UsersPage } from './pages/UsersPage';
import { ChatWidget } from './components/ChatWidget';
import { PlayerDrawer } from './components/PlayerDrawer';
import { Badge, LoadingState } from './components/ui';

export type Route = 'uebersicht' | 'spieler' | 'teams' | 'benutzer';

interface NavItem { route: Route; label: string; icon: ReactNode; adminOnly?: boolean }

const NAV: NavItem[] = [
  { route: 'uebersicht', label: 'Übersicht', icon: <LayoutDashboard size={18} /> },
  { route: 'spieler', label: 'Spieler', icon: <Users size={18} /> },
  { route: 'teams', label: 'Teams', icon: <Shield size={18} /> },
  { route: 'benutzer', label: 'Benutzer', icon: <UserCog size={18} />, adminOnly: true }
];

/** Hash-Routing (#/spieler): die API liegt auf denselben Pfaden (/players …), deshalb kein History-Routing. */
export function parseRoute(hash: string): Route {
  const r = hash.replace(/^#\/?/, '').split('/')[0];
  return (NAV.some(n => n.route === r) ? r : 'uebersicht') as Route;
}

function useHashRoute(): Route {
  const [route, setRoute] = useState<Route>(() => parseRoute(window.location.hash));
  useEffect(() => {
    const onChange = () => setRoute(parseRoute(window.location.hash));
    window.addEventListener('hashchange', onChange);
    return () => window.removeEventListener('hashchange', onChange);
  }, []);
  return route;
}

export function App() {
  const { me, loading } = useAuth();
  if (loading) return <div className="splash"><LoadingState label="Sport Club wird geladen …" /></div>;
  if (!me) return <LoginPage />;
  return <Shell />;
}

function Shell() {
  const { me, isAdmin, logout } = useAuth();
  const queryClient = useQueryClient();
  const route = useHashRoute();
  const club = useClub();
  const [playerId, setPlayerId] = useState<number | null>(null);
  const [refreshing, setRefreshing] = useState(false);

  const nav = NAV.filter(n => !n.adminOnly || isAdmin);
  const current = nav.find(n => n.route === route) ?? nav[0];

  const refresh = async () => {
    setRefreshing(true);
    await queryClient.invalidateQueries({ predicate: q => q.queryKey[0] !== 'me' });
    setRefreshing(false);
  };

  let page: ReactNode;
  switch (current.route) {
    case 'spieler': page = <PlayersPage isAdmin={isAdmin} onOpenPlayer={setPlayerId} />; break;
    case 'teams': page = <TeamsPage onOpenPlayer={setPlayerId} />; break;
    case 'benutzer': page = <UsersPage />; break;
    default: page = <DashboardPage onOpenPlayer={setPlayerId} />;
  }

  return (
    <div className="app">
      <aside className="sidebar">
        <a className="brand" href="#/uebersicht"><span className="brand-mark"><Trophy size={18} /></span>Sport Club</a>
        <nav className="nav" aria-label="Hauptnavigation">
          {nav.map(n => (
            <a key={n.route} href={`#/${n.route}`} className={n.route === current.route ? 'active' : ''}
              aria-current={n.route === current.route ? 'page' : undefined}>
              {n.icon}<span>{n.label}</span>
            </a>
          ))}
        </nav>
        {isAdmin && (
          <div className="sidebar-tools">
            <span className="sidebar-caption">Admin-Werkzeuge</span>
            <a href="/swagger-ui.html" target="_blank" rel="noopener"><BookOpen size={16} /><span>API (Swagger)</span></a>
          </div>
        )}
        <div className="sidebar-foot">La Liga 2014/15 · Bilder: Wikimedia Commons</div>
      </aside>

      <div className="main">
        <header className="topbar">
          <h1>{current.label}</h1>
          <div className="topbar-actions">
            <button className="icon-btn" onClick={refresh} disabled={refreshing} title="Daten neu laden" aria-label="Daten neu laden">
              <RefreshCw size={17} className={refreshing ? 'spin' : ''} />
            </button>
            <span className="user-chip">
              <span className="user-initial" aria-hidden="true">{me!.username[0]?.toUpperCase()}</span>
              <span className="user-name">{me!.username}</span>
              <Badge tone={isAdmin ? 'accent' : 'neutral'}>{isAdmin ? 'ADMIN' : 'USER'}</Badge>
            </span>
            <button className="btn btn-ghost" onClick={logout}><LogOut size={16} aria-hidden="true" /><span className="hide-sm">Abmelden</span></button>
          </div>
        </header>
        <main className="content">{page}</main>
      </div>

      {club.model && (
        <PlayerDrawer playerId={playerId} model={club.model} isAdmin={isAdmin} onClose={() => setPlayerId(null)} />
      )}
      <ChatWidget />
    </div>
  );
}
