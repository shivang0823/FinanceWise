import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch } from '../api/apiClient';
import AiCoachPanel from '../components/AiCoachPanel';
import { useAuth } from '../context/AuthContext';
import { useCurrency } from '../context/CurrencyContext';

function statusBadgeClass(status) {
  if (status === 'SURPLUS') return 'bg-success';
  if (status === 'BALANCED') return 'bg-warning text-dark';
  if (status === 'DEFICIT') return 'bg-danger';
  return 'bg-secondary';
}

export default function Dashboard() {
  const { user } = useAuth();
  const { formatCurrency, currency } = useCurrency();
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    async function loadSummary() {
      setLoading(true);
      setError('');
      try {
        const data = await apiFetch('/api/dashboard/summary', { method: 'GET' });
        if (active) setSummary(data);
      } catch (err) {
        if (active) setError(err.message);
      } finally {
        if (active) setLoading(false);
      }
    }
    loadSummary();
    return () => {
      active = false;
    };
  }, []);

  const fundingProgress =
    summary && Number(summary.totalTargetSavings) > 0
      ? Math.min(
          100,
          (Number(summary.totalSavedSoFar) * 100) / Number(summary.totalTargetSavings)
        ).toFixed(1)
      : '0.0';

  return (
    <>
      <section className="hero-section">
        <div className="container">
          <h1>
            <i className="bi bi-speedometer2 me-2" />
            Financial Dashboard
          </h1>
          <p>
            Welcome back, <strong>{user?.fullName}</strong>. Here is your aggregated budget and
            savings overview ({currency}).
          </p>
        </div>
      </section>

      <section className="about-section">
        <div className="container">
          {loading && (
            <div className="text-center py-5">
              <div className="spinner-border text-primary" role="status">
                <span className="visually-hidden">Loading dashboard...</span>
              </div>
              <p className="text-muted mt-3">Loading your financial summary...</p>
            </div>
          )}

          {error && <div className="alert alert-danger">{error}</div>}

          {!loading && !error && summary && (
            <>
              {/* KPI Summary Cards */}
              <div className="row g-4 mb-4">
                <div className="col-md-6 col-lg-4">
                  <div className="card shadow-sm h-100 border-primary">
                    <div className="card-body">
                      <div className="d-flex justify-content-between align-items-center mb-2">
                        <span className="text-muted small fw-bold text-uppercase">
                          Saved Budget Plans
                        </span>
                        <i className="bi bi-journal-check fs-4 text-primary" />
                      </div>
                      <h2 className="fw-bold text-primary mb-1">{summary.totalBudgetPlans}</h2>
                      <div className="small text-muted">
                        Latest status:{' '}
                        <span className={`badge ${statusBadgeClass(summary.latestBudgetStatus)}`}>
                          {summary.latestBudgetStatus}
                        </span>
                      </div>
                    </div>
                  </div>
                </div>

                <div className="col-md-6 col-lg-4">
                  <div className="card shadow-sm h-100 border-success">
                    <div className="card-body">
                      <div className="d-flex justify-content-between align-items-center mb-2">
                        <span className="text-muted small fw-bold text-uppercase">
                          Average Savings Rate
                        </span>
                        <i className="bi bi-graph-up-arrow fs-4 text-success" />
                      </div>
                      <h2 className="fw-bold text-success mb-1">
                        {Number(summary.averageSavingsRate).toFixed(1)}%
                      </h2>
                      <div className="small text-muted">Across your saved monthly budgets</div>
                    </div>
                  </div>
                </div>

                <div className="col-md-6 col-lg-4">
                  <div className="card shadow-sm h-100 border-info">
                    <div className="card-body">
                      <div className="d-flex justify-content-between align-items-center mb-2">
                        <span className="text-muted small fw-bold text-uppercase">
                          Active Savings Goals
                        </span>
                        <i className="bi bi-piggy-bank fs-4 text-info" />
                      </div>
                      <h2 className="fw-bold text-info mb-1">{summary.totalSavingsGoals}</h2>
                      <div className="small text-muted">Goals tracked in your account</div>
                    </div>
                  </div>
                </div>

                <div className="col-md-6">
                  <div className="card shadow-sm h-100">
                    <div className="card-body">
                      <div className="d-flex justify-content-between align-items-center mb-2">
                        <span className="text-muted small fw-bold text-uppercase">
                          Total Saved So Far
                        </span>
                        <i className="bi bi-wallet2 fs-4 text-success" />
                      </div>
                      <h3 className="fw-bold text-success mb-0">
                        {formatCurrency(summary.totalSavedSoFar)}
                      </h3>
                    </div>
                  </div>
                </div>

                <div className="col-md-6">
                  <div className="card shadow-sm h-100">
                    <div className="card-body">
                      <div className="d-flex justify-content-between align-items-center mb-2">
                        <span className="text-muted small fw-bold text-uppercase">
                          Total Target Savings
                        </span>
                        <i className="bi bi-bullseye fs-4 text-primary" />
                      </div>
                      <h3 className="fw-bold text-primary mb-0">
                        {formatCurrency(summary.totalTargetSavings)}
                      </h3>
                    </div>
                  </div>
                </div>
              </div>

              {/* Overall Savings Progress */}
              <div className="card shadow-sm mb-5">
                <div className="card-body">
                  <div className="d-flex justify-content-between align-items-center mb-2">
                    <h6 className="fw-bold mb-0">Overall Savings Goal Progress</h6>
                    <span className="fw-bold text-success">{fundingProgress}%</span>
                  </div>
                  <div className="progress" style={{ height: '22px' }}>
                    <div
                      className="progress-bar bg-success progress-bar-striped"
                      role="progressbar"
                      style={{ width: `${fundingProgress}%` }}
                      aria-valuenow={fundingProgress}
                      aria-valuemin="0"
                      aria-valuemax="100"
                    >
                      {fundingProgress}%
                    </div>
                  </div>
                  <small className="text-muted d-block mt-2">
                    {formatCurrency(summary.totalSavedSoFar)} saved out of{' '}
                    {formatCurrency(summary.totalTargetSavings)} target across all goals.
                  </small>
                </div>
              </div>

              {/* AI Financial Coach Panel (Phase 5.5) */}
              <AiCoachPanel />

              {/* Quick Actions */}
              <h4 className="fw-bold mb-3">Quick Actions</h4>
              <div className="row g-4">
                <div className="col-md-4">
                  <div className="feature-card h-100">
                    <i className="bi bi-journal-plus icon text-primary" />
                    <h5>Manage Budgets</h5>
                    <p>Create, edit, or compare monthly income and expense plans.</p>
                    <Link to="/budget-planner" className="btn btn-primary mt-2">
                      Go to Budget Planner
                    </Link>
                  </div>
                </div>

                <div className="col-md-4">
                  <div className="feature-card h-100">
                    <i className="bi bi-cash-stack icon text-success" />
                    <h5>Track &amp; Fund Goals</h5>
                    <p>Log deposits to your savings goals and watch completion dates shrink.</p>
                    <Link to="/savings-planner" className="btn btn-success mt-2">
                      Go to Savings Planner
                    </Link>
                  </div>
                </div>

                <div className="col-md-4">
                  <div className="feature-card h-100">
                    <i className="bi bi-calculator icon text-warning" />
                    <h5>Run Financial Math</h5>
                    <p>Estimate loan EMIs, simple/compound interest, and 50-30-20 splits.</p>
                    <Link to="/calculators" className="btn btn-warning mt-2">
                      Open Calculators
                    </Link>
                  </div>
                </div>
              </div>
            </>
          )}
        </div>
      </section>
    </>
  );
}
