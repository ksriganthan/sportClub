import { useState, type FormEvent } from 'react';
import { LogIn, Trophy } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';

export function LoginPage() {
  const { login } = useAuth();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      await login(username.trim(), password);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Anmeldung fehlgeschlagen');
      setPassword('');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="login-screen">
      <div className="login-aside" aria-hidden="true">
        <div className="brand brand-lg"><span className="brand-mark"><Trophy size={22} /></span>Sport Club</div>
        <p>Kader, Ranglisten und Transfers der La Liga 2014/15, mit einem KI-Assistenten, der seine Zahlen live aus der Datenbank holt.</p>
      </div>
      <form className="login-card" onSubmit={submit} aria-labelledby="login-title">
        <h1 id="login-title">Anmelden</h1>
        <p className="muted">Bitte melde dich mit deinem Benutzerkonto an.</p>
        <label className="field">
          <span className="field-label">Benutzername</span>
          <input value={username} onChange={e => setUsername(e.target.value)} autoComplete="username" required autoFocus />
        </label>
        <label className="field">
          <span className="field-label">Passwort</span>
          <input type="password" value={password} onChange={e => setPassword(e.target.value)}
            autoComplete="current-password" required />
        </label>
        {error && <div className="form-error" role="alert">{error}</div>}
        <button className="btn btn-primary btn-block" disabled={busy}>
          <LogIn size={16} aria-hidden="true" />{busy ? 'Wird angemeldet …' : 'Anmelden'}
        </button>
      </form>
    </div>
  );
}
