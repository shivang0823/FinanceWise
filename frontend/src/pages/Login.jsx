import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { API_BASE_URL } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';

function sanitizeNextPath(rawNext) {
  if (rawNext && /^\/[a-zA-Z0-9\-/]*$/.test(rawNext) && !rawNext.startsWith('//')) {
    return rawNext;
  }
  return '/dashboard';
}

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [invalidFields, setInvalidFields] = useState({});
  const [error, setError] = useState(() =>
    searchParams.get('error') === 'oauth_failed'
      ? 'GitHub sign-in failed or was cancelled. Please try again.'
      : ''
  );
  const [rateLimited, setRateLimited] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setRateLimited(false);
    const trimmedEmail = email.trim();

    if (!trimmedEmail || !password) {
      setInvalidFields({
        email: !trimmedEmail,
        password: !password
      });
      setError('Please enter both your email and password.');
      return;
    }

    setInvalidFields({});
    setSubmitting(true);
    try {
      await login({ email: trimmedEmail, password });
      navigate(sanitizeNextPath(searchParams.get('next')), { replace: true });
    } catch (err) {
      setRateLimited(Boolean(err.isRateLimited || err.status === 429));
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <>
      <section className="hero-section">
        <div className="container">
          <h1>
            <i className="bi bi-box-arrow-in-right me-2" />
            Sign In to FinanceWise
          </h1>
          <p>Access your saved monthly budgets, savings goals, and financial dashboard.</p>
        </div>
      </section>

      <section className="about-section">
        <div className="container">
          <div className="row justify-content-center">
            <div className="col-md-6 col-lg-5">
              <div className="card shadow-sm">
                <div className="card-header bg-primary text-white">
                  <h5 className="mb-0">
                    <i className="bi bi-shield-lock me-2" />
                    Account Sign In
                  </h5>
                </div>
                <div className="card-body p-4">
                  <form onSubmit={handleSubmit} noValidate>
                    <div className="mb-3">
                      <label htmlFor="loginEmail" className="form-label fw-bold">
                        Email Address
                      </label>
                      <input
                        type="email"
                        className={`form-control ${invalidFields.email ? 'is-invalid' : ''}`}
                        id="loginEmail"
                        placeholder="you@example.com"
                        value={email}
                        onChange={(e) => {
                          setEmail(e.target.value);
                          setInvalidFields((p) => ({ ...p, email: false }));
                        }}
                        required
                      />
                    </div>

                    <div className="mb-4">
                      <label htmlFor="loginPassword" className="form-label fw-bold">
                        Password
                      </label>
                      <input
                        type="password"
                        className={`form-control ${invalidFields.password ? 'is-invalid' : ''}`}
                        id="loginPassword"
                        placeholder="Enter your password"
                        value={password}
                        onChange={(e) => {
                          setPassword(e.target.value);
                          setInvalidFields((p) => ({ ...p, password: false }));
                        }}
                        required
                      />
                    </div>

                    <div className="d-grid">
                      <button
                        type="submit"
                        className="btn btn-primary btn-lg"
                        disabled={submitting}
                      >
                        <i className="bi bi-box-arrow-in-right me-2" />
                        {submitting ? 'Signing In...' : 'Sign In'}
                      </button>
                    </div>
                  </form>

                  <div className="d-flex align-items-center my-3">
                    <hr className="flex-grow-1" />
                    <span className="px-2 text-muted small text-uppercase">or</span>
                    <hr className="flex-grow-1" />
                  </div>

                  <div className="d-grid">
                    <a
                      href={`${API_BASE_URL}/oauth2/authorization/github`}
                      className="btn btn-dark btn-lg"
                    >
                      <i className="bi bi-github me-2" />
                      Continue with GitHub
                    </a>
                  </div>

                  {error && (
                    <div className={`alert ${rateLimited ? 'alert-warning' : 'alert-danger'} mt-3 mb-0`}>
                      <i
                        className={`bi ${
                          rateLimited ? 'bi-hourglass-split' : 'bi-exclamation-triangle-fill'
                        } me-2`}
                      />
                      {error}
                    </div>
                  )}

                  <p className="text-center text-muted mt-4 mb-0">
                    New to FinanceWise?{' '}
                    <Link to="/register" className="fw-bold">
                      Create an account
                    </Link>
                  </p>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>
    </>
  );
}
