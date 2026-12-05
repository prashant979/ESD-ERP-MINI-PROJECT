import { useState } from 'react';
import { Navigate, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { GoogleLogin } from '@react-oauth/google';
import { useAuth } from '../context/AuthContext.jsx';
import { errorMessage } from '../api/client.js';
import Alert from '../components/Alert.jsx';

const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID || '';
const clientIdMissing = !clientId || clientId.startsWith('YOUR_CLIENT_ID');

export default function LoginPage() {
  const { loginWithGoogle, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [params] = useSearchParams();

  const [error, setError] = useState(
    params.get('expired') ? 'Your session has expired. Please sign in again.' : ''
  );
  const [submitting, setSubmitting] = useState(false);

  if (isAuthenticated) {
    return <Navigate to="/offers" replace />;
  }

  const handleSuccess = async (response) => {
    if (!response?.credential) {
      setError('Google did not return a sign-in token. Please try again.');
      return;
    }
    setError('');
    setSubmitting(true);
    try {
      await loginWithGoogle(response.credential);
      navigate(location.state?.from?.pathname || '/offers', { replace: true });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="login-page">
      <section className="login-hero">
        <span className="brand-mark brand-mark-lg">AE</span>
        <h1>Placement Student Selection</h1>
        <p>
          Review organisation offers, see who is eligible and who has applied, and select students
          for each offer.
        </p>
        <ul className="role-legend">
          {/* <li>
            <span className="role-pill role-admin">ADMIN</span> view and select students
          </li> */}
          {/* <li>
            <span className="role-pill role-user">USER</span> view only
          </li> */}
        </ul>
        <p className="login-note">Outreach department employees only.</p>
      </section>

      <div className="login-card">
        <h2>Sign in</h2>
        <p className="text-muted login-sub">Use the Google account registered with the Outreach office.</p>
        <Alert onClose={error ? () => setError('') : undefined}>{error}</Alert>

        {clientIdMissing ? (
          <Alert>
            Google Client ID is not configured. Set VITE_GOOGLE_CLIENT_ID in frontend/.env and
            restart <code>npm run dev</code>.
          </Alert>
        ) : (
          <div className={`google-btn ${submitting ? 'is-busy' : ''}`}>
            <GoogleLogin
              onSuccess={handleSuccess}
              onError={() => setError('Google sign-in was cancelled or failed. Please try again.')}
              theme="outline"
              size="large"
              text="signin_with"
              shape="rectangular"
              width="320"
            />
          </div>
        )}
        {submitting && <p className="text-muted">Verifying your account…</p>}
      </div>
    </div>
  );
}
