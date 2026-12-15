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

export default function Register() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [preferredCurrency, setPreferredCurrency] = useState('USD');
  const [invalidFields, setInvalidFields] = useState({});
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    const trimmedName = fullName.trim();
    const trimmedEmail = email.trim();

    const nextInvalid = {
      fullName: trimmedName.length < 2,
      email: !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail),
      password: password.length < 6
    };
    setInvalidFields(nextInvalid);

    if (nextInvalid.fullName || nextInvalid.email || nextInvalid.password) {
      setError('Please fix the highlighted fields before continuing.');
      return;
    }

    setSubmitting(true);
    try {
      await register({
        fullName: trimmedName,
        email: trimmedEmail,
        password,
        preferredCurrency
      });
      navigate(sanitizeNextPath(searchParams.get('next')), { replace: true });
    } catch (err) {
      if (err.fieldErrors) {
        setInvalidFields({
          fullName: Boolean(err.fieldErrors.fullName),
          email: Boolean(err.fieldErrors.email),
          password: Boolean(err.fieldErrors.password)
        });
      }
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <>
      <section className="hero-section" style={{ backgroundColor: '#198754' }}>
        <div className="container">
          <h1>
            <i className="bi bi-person-plus me-2" />
            Create Your Account
          </h1>
          <p>Save your monthly budgets and track savings goals across sessions.</p>
        </div>
      </section>

      <section className="about-section">
        <div className="container">
          <div className="row justify-content-center">
            <div className="col-md-6 col-lg-5">
              <div className="card shadow-sm">
                <div className="card-header bg-success text-white">
                  <h5 className="mb-0">
                    <i className="bi bi-person-check me-2" />
                    Register
                  </h5>
                </div>
                <div className="card-body p-4">
                  <form onSubmit={handleSubmit} noValidate>
                    <div className="mb-3">
                      <label htmlFor="regName" className="form-label fw-bold">
                        Full Name
                      </label>
                      <input
                        type="text"
                        className={`form-control ${invalidFields.fullName ? 'is-invalid' : ''}`}
                        id="regName"
                        placeholder="e.g. Alex Morgan"
                        value={fullName}
                        onChange={(e) => {
                          setFullName(e.target.value);
                          setInvalidFields((p) => ({ ...p, fullName: false }));
                        }}
                        required
                      />
                      <div className="invalid-feedback">Please enter at least 2 characters.</div>
                    </div>

                    <div className="mb-3">
                      <label htmlFor="regEmail" className="form-label fw-bold">
                        Email Address
                      </label>
                      <input
                        type="email"
                        className={`form-control ${invalidFields.email ? 'is-invalid' : ''}`}
                        id="regEmail"
                        placeholder="you@example.com"
                        value={email}
                        onChange={(e) => {
                          setEmail(e.target.value);
                          setInvalidFields((p) => ({ ...p, email: false }));
                        }}
                        required
                      />
                      <div className="invalid-feedback">Please enter a valid email address.</div>
                    </div>

                    <div className="mb-3">
                      <label htmlFor="regPassword" className="form-label fw-bold">
                        Password
                      </label>
                      <input
                        type="password"
                        className={`form-control ${invalidFields.password ? 'is-invalid' : ''}`}
                        id="regPassword"
                        placeholder="At least 6 characters"
                        value={password}
                        onChange={(e) => {
                          setPassword(e.target.value);
                          setInvalidFields((p) => ({ ...p, password: false }));
                        }}
                        required
                      />
                      <div className="invalid-feedback">
                        Password must be at least 6 characters.
                      </div>
                    </div>

                    <div className="mb-4">
                      <label htmlFor="regCurrency" className="form-label fw-bold">
                        Preferred Currency
                      </label>
                      <select
                        id="regCurrency"
                        className="form-select"
                        value={preferredCurrency}
                        onChange={(e) => setPreferredCurrency(e.target.value)}
                      >
                        <option value="USD">USD ($)</option>
                        <option value="EUR">EUR (&euro;)</option>
                        <option value="GBP">GBP (&pound;)</option>
                        <option value="INR">INR (&#8377;)</option>
                      </select>
                    </div>

                    <div className="d-grid">
                      <button
                        type="submit"
                        className="btn btn-success btn-lg"
                        disabled={submitting}
                      >
                        <i className="bi bi-person-plus me-2" />
                        {submitting ? 'Creating Account...' : 'Create Account'}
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
                    <div className="alert alert-danger mt-3 mb-0">
                      <i className="bi bi-exclamation-triangle-fill me-2" />
                      {error}
                    </div>
                  )}

                  <p className="text-center text-muted mt-4 mb-0">
                    Already have an account?{' '}
                    <Link to="/login" className="fw-bold">
                      Sign in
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
