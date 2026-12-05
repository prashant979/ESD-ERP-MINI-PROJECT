import { useState } from 'react';
import { Link, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import { TOKEN_KEY } from '../api/client.js';
import { initials } from '../utils/format.js';

export default function Layout() {
  const { employee, logout, isAdmin } = useAuth();
  const navigate = useNavigate();
  const [copied, setCopied] = useState(false);

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  // Handy for testing the API in Swagger UI (Authorize -> paste token).
  const copyToken = async () => {
    try {
      await navigator.clipboard.writeText(localStorage.getItem(TOKEN_KEY) || '');
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      window.prompt('Copy your API token:', localStorage.getItem(TOKEN_KEY) || '');
    }
  };

  return (
    <div className="app-shell">
      <header className="topbar">
        <Link to="/offers" className="brand">
          <span className="brand-mark">AE</span>
          <span>
            <strong>Academic ERP</strong>
            <small>Placement Cell · Outreach</small>
          </span>
        </Link>
        <div className="topbar-user">
          {employee?.pictureUrl ? (
            <img className="avatar" src={employee.pictureUrl} alt="" referrerPolicy="no-referrer" />
          ) : (
            <span className="avatar" title={employee?.email}>
              {initials(employee?.fullName)}
            </span>
          )}
          <span className="user-meta">
            <strong>
              {employee?.fullName}{' '}
              <span className={`role-pill ${isAdmin ? 'role-admin' : 'role-user'}`}>
                {employee?.role}
              </span>
            </strong>
            <small>{employee?.email}</small>
          </span>
          <button type="button" className="btn btn-ghost btn-small" onClick={copyToken} title="For Swagger UI">
            {copied ? 'Copied ✓' : 'Copy API token'}
          </button>
          <button type="button" className="btn btn-ghost" onClick={handleLogout}>
            Log out
          </button>
        </div>
      </header>
      <main className="content">
        <Outlet />
      </main>
    </div>
  );
}
