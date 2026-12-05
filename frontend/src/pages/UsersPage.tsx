import { useState, type FormEvent } from 'react';
import { Trash2, UserPlus } from 'lucide-react';
import { useUserMutations, useUsers, type Role } from '../api/hooks';
import { useAuth } from '../auth/AuthContext';
import { Badge, Card, ErrorState, Field, FormError, LoadingState } from '../components/ui';

export function UsersPage() {
  const { me } = useAuth();
  const users = useUsers(true);
  const { create, changeRole, remove } = useUserMutations();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState<Role>('USER');
  const [created, setCreated] = useState('');

  const submit = (e: FormEvent) => {
    e.preventDefault();
    setCreated('');
    create.mutate({ username: username.trim(), password, role }, {
      onSuccess: u => {
        setCreated(`${u.username} wurde als ${u.role} angelegt.`);
        setUsername('');
        setPassword('');
        setRole('USER');
      }
    });
  };

  const rowError = changeRole.error ?? remove.error;

  return (
    <div className="page grid-2 grid-users">
      <Card title="Benutzer" actions={<span className="muted small">{users.data?.length ?? 0} Konten</span>} className="card-flush">
        {users.isLoading && <LoadingState />}
        {users.error && <ErrorState error={users.error} onRetry={() => users.refetch()} />}
        {users.data && (
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>Benutzername</th><th>Rolle</th><th className="num">Aktion</th></tr></thead>
              <tbody>
                {users.data.map(u => {
                  const self = u.username === me?.username;
                  return (
                    <tr key={u.id} className="no-hover">
                      <td><span className="strong">{u.username}</span> {self && <Badge>du</Badge>}</td>
                      <td>
                        <select value={u.role} disabled={self || changeRole.isPending} aria-label={`Rolle von ${u.username}`}
                          onChange={e => changeRole.mutate({ id: u.id, role: e.target.value as Role })}>
                          <option value="USER">USER – lesen, Assistent</option>
                          <option value="ADMIN">ADMIN – alles</option>
                        </select>
                      </td>
                      <td className="num">
                        <button className="icon-btn danger" disabled={self || remove.isPending}
                          aria-label={`${u.username} löschen`} title={self ? 'Eigenes Konto' : 'Löschen'}
                          onClick={() => { if (window.confirm(`Benutzer ${u.username} löschen?`)) remove.mutate(u.id); }}>
                          <Trash2 size={16} />
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        <div className="card-pad"><FormError error={rowError} />
          <p className="muted small">Bei Rollenwechsel oder Löschen wird der Benutzer sofort abgemeldet; die neue Rolle gilt ab seiner nächsten Anmeldung.</p></div>
      </Card>

      <Card title={<><UserPlus size={16} aria-hidden="true" /> Benutzer anlegen</>}>
        <form className="form" onSubmit={submit}>
          <Field label="Benutzername" hint="3–50 Zeichen: Buchstaben, Ziffern, Punkt, - und _">
            <input value={username} onChange={e => setUsername(e.target.value)} required minLength={3} maxLength={50}
              pattern="[A-Za-z0-9._\-]+" autoComplete="off" />
          </Field>
          <Field label="Startpasswort" hint="Mindestens 8 Zeichen">
            <input type="password" value={password} onChange={e => setPassword(e.target.value)} required
              minLength={8} maxLength={72} autoComplete="new-password" />
          </Field>
          <Field label="Rolle">
            <select value={role} onChange={e => setRole(e.target.value as Role)}>
              <option value="USER">USER – darf lesen und den Assistenten nutzen</option>
              <option value="ADMIN">ADMIN – darf zusätzlich alles ändern</option>
            </select>
          </Field>
          <FormError error={create.error} />
          {created && <div className="form-success" role="status">{created}</div>}
          <button className="btn btn-primary" disabled={create.isPending}>Anlegen</button>
        </form>
      </Card>
    </div>
  );
}
