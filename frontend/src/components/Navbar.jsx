import { useEffect, useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useCurrency } from '../context/CurrencyContext';

export default function Navbar() {
  const { user, isAuthenticated, logout } = useAuth();
  const { currency, currencies, changeCurrency } = useCurrency();
  const navigate = useNavigate();

  const [darkMode, setDarkMode] = useState(() => localStorage.getItem('theme') === 'dark');

  useEffect(() => {
    document.documentElement.setAttribute('data-bs-theme', darkMode ? 'dark' : 'light');
    document.body.classList.toggle('dark-mode', darkMode);
    localStorage.setItem('theme', darkMode ? 'dark' : 'light');
  }, [darkMode]);

  const handleLogout = async () => {
    await logout();
    navigate('/');
  };

  return (
    <header>
      <nav className="navbar navbar-expand-lg navbar-dark bg-dark sticky-top">
        <div className="container">
          <Link className="navbar-brand d-flex align-items-center" to="/">
            <img
              src="/images/logo.png"
              alt="FinanceWise Logo"
              height="35"
              className="d-inline-block align-text-top"
            />
          </Link>

          <button
            className="navbar-toggler"
            type="button"
            data-bs-toggle="collapse"
            data-bs-target="#mainNav"
            aria-controls="mainNav"
            aria-expanded="false"
            aria-label="Toggle navigation"
          >
            <span className="navbar-toggler-icon" />
          </button>

          <div className="collapse navbar-collapse" id="mainNav">
            <ul className="navbar-nav ms-auto mb-2 mb-lg-0 align-items-lg-center">
              <li className="nav-item">
                <NavLink className="nav-link" to="/" end>
                  Home
                </NavLink>
              </li>
              {isAuthenticated && (
                <li className="nav-item">
                  <NavLink className="nav-link" to="/dashboard">
                    Dashboard
                  </NavLink>
                </li>
              )}
              <li className="nav-item">
                <NavLink className="nav-link" to="/budget-planner">
                  Budget Planner
                </NavLink>
              </li>
              <li className="nav-item">
                <NavLink className="nav-link" to="/savings-planner">
                  Savings Planner
                </NavLink>
              </li>
              <li className="nav-item">
                <NavLink className="nav-link" to="/calculators">
                  Calculators
                </NavLink>
              </li>
              <li className="nav-item">
                <NavLink className="nav-link" to="/contact">
                  Contact
                </NavLink>
              </li>

              {/* Currency Selector */}
              <li className="nav-item ms-lg-3 mt-2 mt-lg-0">
                <select
                  id="currencySelector"
                  aria-label="Select currency"
                  className="form-select form-select-sm bg-dark text-white border-secondary"
                  style={{ width: 'auto' }}
                  value={currency}
                  onChange={(e) => changeCurrency(e.target.value)}
                >
                  {Object.entries(currencies).map(([code, meta]) => (
                    <option key={code} value={code}>
                      {meta.label}
                    </option>
                  ))}
                </select>
              </li>

              {/* Dark Mode Toggle */}
              <li className="nav-item ms-lg-2 mt-2 mt-lg-0">
                <button
                  type="button"
                  className="btn btn-sm btn-outline-secondary text-white border-secondary"
                  onClick={() => setDarkMode((prev) => !prev)}
                  title={darkMode ? 'Switch to light mode' : 'Switch to dark mode'}
                  aria-label="Toggle dark mode"
                >
                  <i className={`bi ${darkMode ? 'bi-sun-fill text-warning' : 'bi-moon-stars-fill'}`} />
                </button>
              </li>

              {/* Authentication Controls */}
              {isAuthenticated ? (
                <li className="nav-item dropdown ms-lg-3 mt-2 mt-lg-0">
                  <button
                    className="btn btn-link nav-link dropdown-toggle text-success fw-semibold"
                    type="button"
                    data-bs-toggle="dropdown"
                    aria-expanded="false"
                  >
                    <i className="bi bi-person-circle me-1" />
                    {user.fullName}
                  </button>
                  <ul className="dropdown-menu dropdown-menu-end dropdown-menu-dark">
                    <li>
                      <span className="dropdown-item-text small text-muted">{user.email}</span>
                    </li>
                    <li>
                      <hr className="dropdown-divider" />
                    </li>
                    <li>
                      <Link className="dropdown-item" to="/dashboard">
                        <i className="bi bi-speedometer2 me-2" />
                        Dashboard
                      </Link>
                    </li>
                    <li>
                      <Link className="dropdown-item" to="/budget-planner">
                        <i className="bi bi-journal-check me-2" />
                        Saved Budgets
                      </Link>
                    </li>
                    <li>
                      <Link className="dropdown-item" to="/savings-planner">
                        <i className="bi bi-piggy-bank me-2" />
                        Saved Goals
                      </Link>
                    </li>
                    <li>
                      <hr className="dropdown-divider" />
                    </li>
                    <li>
                      <button
                        className="dropdown-item text-danger"
                        type="button"
                        onClick={handleLogout}
                      >
                        <i className="bi bi-box-arrow-right me-2" />
                        Sign Out
                      </button>
                    </li>
                  </ul>
                </li>
              ) : (
                <>
                  <li className="nav-item ms-lg-3 mt-2 mt-lg-0">
                    <NavLink className="nav-link" to="/login">
                      <i className="bi bi-box-arrow-in-right me-1" />
                      Sign In
                    </NavLink>
                  </li>
                  <li className="nav-item ms-lg-1 mt-2 mt-lg-0">
                    <Link className="btn btn-success btn-sm px-3" to="/register">
                      Register
                    </Link>
                  </li>
                </>
              )}
            </ul>
          </div>
        </div>
      </nav>
    </header>
  );
}
