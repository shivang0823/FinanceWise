import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { apiFetch } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';
import { useCurrency } from '../context/CurrencyContext';

function formatCompletionDate(isoDateStr) {
  if (!isoDateStr) return '-';
  const [year, month, day] = isoDateStr.split('-').map(Number);
  const date = new Date(year, month - 1, day);
  return date.toLocaleDateString('en-US', { year: 'numeric', month: 'long' });
}

export default function SavingsPlanner() {
  const { isAuthenticated } = useAuth();
  const { currency, formatCurrency } = useCurrency();
  const navigate = useNavigate();

  const [goalName, setGoalName] = useState('');
  const [goalAmount, setGoalAmount] = useState('');
  const [monthlySaving, setMonthlySaving] = useState('');
  const [invalidFields, setInvalidFields] = useState({});
  const [error, setError] = useState('');
  const [result, setResult] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const [savedGoals, setSavedGoals] = useState([]);
  const [goalsLoading, setGoalsLoading] = useState(false);
  const [goalsError, setGoalsError] = useState('');
  const [depositInputs, setDepositInputs] = useState({});
  const [depositBusyId, setDepositBusyId] = useState(null);

  const loadSavedGoals = useCallback(async () => {
    if (!isAuthenticated) {
      setSavedGoals([]);
      return;
    }
    setGoalsLoading(true);
    setGoalsError('');
    try {
      const goals = await apiFetch('/api/savings/goals', { method: 'GET' });
      setSavedGoals(goals || []);
    } catch (err) {
      setGoalsError(err.message);
    } finally {
      setGoalsLoading(false);
    }
  }, [isAuthenticated]);

  useEffect(() => {
    loadSavedGoals();
  }, [loadSavedGoals]);

  const validateAndBuildPayload = () => {
    setError('');
    const name = goalName.trim();
    const amount = parseFloat(goalAmount);
    const monthly = parseFloat(monthlySaving);

    const nextInvalid = {
      goalName: !name,
      goalAmount: Number.isNaN(amount) || amount <= 0,
      monthlySaving: Number.isNaN(monthly) || monthly <= 0
    };
    setInvalidFields(nextInvalid);

    if (nextInvalid.goalName || nextInvalid.goalAmount || nextInvalid.monthlySaving) {
      setError('Please fill in all fields with valid positive numbers.');
      setResult(null);
      return null;
    }

    return {
      goalName: name,
      currency,
      goalAmount: amount,
      monthlySaving: monthly
    };
  };

  const handleCalculate = async () => {
    const payload = validateAndBuildPayload();
    if (!payload) return;

    setSubmitting(true);
    try {
      const computed = await apiFetch('/api/savings/calculate', {
        method: 'POST',
        body: JSON.stringify(payload)
      });
      setResult(computed);
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleSave = async () => {
    if (!isAuthenticated) {
      navigate('/login?next=/savings-planner');
      return;
    }
    const payload = validateAndBuildPayload();
    if (!payload) return;

    setSubmitting(true);
    try {
      const saved = await apiFetch('/api/savings/goals', {
        method: 'POST',
        body: JSON.stringify(payload)
      });
      setResult(saved);
      await loadSavedGoals();
    } catch (err) {
      if (err.status === 401) {
        navigate('/login?next=/savings-planner');
        return;
      }
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleReset = () => {
    setGoalName('');
    setGoalAmount('');
    setMonthlySaving('');
    setInvalidFields({});
    setError('');
    setResult(null);
  };

  const handleLoadIntoForm = (goal) => {
    setGoalName(goal.goalName);
    setGoalAmount(String(goal.goalAmount));
    setMonthlySaving(String(goal.monthlySaving));
    setInvalidFields({});
    setError('');
    setResult(goal);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleDeleteGoal = async (goalId) => {
    setError('');
    try {
      await apiFetch(`/api/savings/goals/${goalId}`, { method: 'DELETE' });
      await loadSavedGoals();
    } catch (err) {
      setError(err.message);
    }
  };

  const handleDeposit = async (goalId) => {
    const rawAmount = parseFloat(depositInputs[goalId]);
    if (Number.isNaN(rawAmount) || rawAmount <= 0) {
      setGoalsError('Please enter a valid positive deposit amount.');
      return;
    }

    setGoalsError('');
    setDepositBusyId(goalId);
    try {
      const updated = await apiFetch(`/api/savings/goals/${goalId}/contribute`, {
        method: 'PATCH',
        body: JSON.stringify({ amountAdded: rawAmount })
      });
      setDepositInputs((prev) => ({ ...prev, [goalId]: '' }));
      setResult(updated);
      await loadSavedGoals();
    } catch (err) {
      setGoalsError(err.message);
    } finally {
      setDepositBusyId(null);
    }
  };

  const displayCurrency = result?.currency || currency;
  const progressPct = result ? Number(result.progressPercent).toFixed(1) : '0.0';

  return (
    <>
      <section className="hero-section" style={{ backgroundColor: '#198754' }}>
        <div className="container">
          <h1>
            <i className="bi bi-piggy-bank me-2" />
            Savings Goal Planner
          </h1>
          <p>
            Enter your savings goal and monthly contribution.
            <br />
            We&apos;ll tell you exactly how many months you need to reach your target.
          </p>
        </div>
      </section>

      <section className="savings-form-section">
        <div className="container">
          <div className="row justify-content-center">
            {/* Form Column */}
            <div className="col-lg-6">
              <div className="card shadow-sm">
                <div className="card-header bg-success text-white">
                  <h5 className="mb-0">
                    <i className="bi bi-pencil-square me-2" />
                    Set Your Savings Goal
                  </h5>
                </div>
                <div className="card-body">
                  <form onSubmit={(e) => e.preventDefault()} noValidate>
                    <div className="mb-3">
                      <label htmlFor="goalName" className="form-label fw-bold">
                        <i className="bi bi-flag me-1" /> Goal Name
                      </label>
                      <input
                        type="text"
                        className={`form-control ${invalidFields.goalName ? 'is-invalid' : ''}`}
                        id="goalName"
                        placeholder="e.g. New Laptop, Vacation, Car"
                        value={goalName}
                        onChange={(e) => {
                          setGoalName(e.target.value);
                          setInvalidFields((p) => ({ ...p, goalName: false }));
                        }}
                      />
                    </div>

                    <div className="mb-3">
                      <label htmlFor="goalAmount" className="form-label fw-bold">
                        <i className="bi bi-cash-stack me-1" /> Goal Amount ({currency})
                      </label>
                      <input
                        type="number"
                        className={`form-control ${invalidFields.goalAmount ? 'is-invalid' : ''}`}
                        id="goalAmount"
                        placeholder="e.g. 2000"
                        min="1"
                        value={goalAmount}
                        onChange={(e) => {
                          setGoalAmount(e.target.value);
                          setInvalidFields((p) => ({ ...p, goalAmount: false }));
                        }}
                      />
                    </div>

                    <div className="mb-4">
                      <label htmlFor="monthlySaving" className="form-label fw-bold">
                        <i className="bi bi-calendar-check me-1" /> Monthly Saving Amount ({currency}
                        )
                      </label>
                      <input
                        type="number"
                        className={`form-control ${
                          invalidFields.monthlySaving ? 'is-invalid' : ''
                        }`}
                        id="monthlySaving"
                        placeholder="e.g. 200"
                        min="1"
                        value={monthlySaving}
                        onChange={(e) => {
                          setMonthlySaving(e.target.value);
                          setInvalidFields((p) => ({ ...p, monthlySaving: false }));
                        }}
                      />
                    </div>

                    <div className="d-grid gap-2">
                      <button
                        type="button"
                        className="btn btn-success btn-lg"
                        disabled={submitting}
                        onClick={handleCalculate}
                      >
                        <i className="bi bi-calculator me-2" />
                        Calculate
                      </button>

                      <button
                        type="button"
                        className="btn btn-primary"
                        disabled={submitting}
                        onClick={handleSave}
                      >
                        <i className="bi bi-bookmark-plus me-2" />
                        Save Savings Goal
                      </button>

                      <button
                        type="button"
                        className="btn btn-outline-secondary"
                        onClick={handleReset}
                      >
                        <i className="bi bi-arrow-counterclockwise me-2" />
                        Reset
                      </button>
                    </div>
                  </form>

                  {error && (
                    <div className="alert alert-danger mt-3 mb-0">
                      <i className="bi bi-exclamation-triangle-fill me-2" />
                      {error}
                    </div>
                  )}
                </div>
              </div>
            </div>

            {/* Results Column */}
            {result && (
              <div className="col-lg-6 mt-4 mt-lg-0">
                <h5 className="fw-bold text-success mb-4">
                  <i className="bi bi-trophy me-2" />
                  Your Savings Plan
                </h5>

                <div className="alert alert-success">
                  <strong>Goal:</strong> {result.goalName}
                </div>

                <div className="row g-3 mb-4">
                  <div className="col-6">
                    <div className="card text-center border-success">
                      <div className="card-body">
                        <i className="bi bi-bullseye fs-3 text-success" />
                        <p className="card-text text-muted small mt-1">Goal Amount</p>
                        <h5 className="fw-bold text-success">
                          {formatCurrency(result.goalAmount, displayCurrency)}
                        </h5>
                      </div>
                    </div>
                  </div>

                  <div className="col-6">
                    <div className="card text-center border-primary">
                      <div className="card-body">
                        <i className="bi bi-calendar2-month fs-3 text-primary" />
                        <p className="card-text text-muted small mt-1">Months Remaining</p>
                        <h5 className="fw-bold text-primary">
                          {result.monthsRequired} Month{result.monthsRequired === 1 ? '' : 's'}
                        </h5>
                      </div>
                    </div>
                  </div>

                  {result.savedAmount !== undefined && (
                    <div className="col-6">
                      <div className="card text-center border-info">
                        <div className="card-body">
                          <i className="bi bi-wallet2 fs-3 text-info" />
                          <p className="card-text text-muted small mt-1">Saved So Far</p>
                          <h5 className="fw-bold text-info">
                            {formatCurrency(result.savedAmount, displayCurrency)}
                          </h5>
                        </div>
                      </div>
                    </div>
                  )}

                  <div className={result.savedAmount !== undefined ? 'col-6' : 'col-12'}>
                    <div className="card text-center border-warning">
                      <div className="card-body">
                        <i className="bi bi-calendar-range fs-3 text-warning" />
                        <p className="card-text text-muted small mt-1">Estimated Completion</p>
                        <h5 className="fw-bold text-warning">
                          {formatCompletionDate(result.estimatedCompletionDate)}
                        </h5>
                      </div>
                    </div>
                  </div>
                </div>

                <div className="mb-3">
                  <div className="d-flex justify-content-between">
                    <span className="text-muted small">Progress Tracker</span>
                    <span className="text-muted small">{progressPct}%</span>
                  </div>
                  <div className="progress mt-1" style={{ height: '20px' }}>
                    <div
                      className="progress-bar bg-success progress-bar-striped progress-bar-animated"
                      role="progressbar"
                      style={{ width: `${progressPct}%` }}
                      aria-valuenow={progressPct}
                      aria-valuemin="0"
                      aria-valuemax="100"
                    />
                  </div>
                  <small className="text-muted">
                    Save <strong>{formatCurrency(result.monthlySaving, displayCurrency)}</strong>
                    /month to reach your goal.
                  </small>
                </div>

                <div className="alert alert-info mt-3">
                  <i className="bi bi-info-circle-fill me-2" />
                  {result.monthsRequired === 0 ? (
                    <>
                      Congratulations! You have fully funded your <strong>{result.goalName}</strong>{' '}
                      goal!
                    </>
                  ) : (
                    <>
                      To reach your <strong>{result.goalName}</strong> goal, save{' '}
                      <strong>{formatCurrency(result.monthlySaving, displayCurrency)}</strong> per
                      month for the next{' '}
                      <strong>
                        {result.monthsRequired} month{result.monthsRequired === 1 ? '' : 's'}
                      </strong>
                      . Estimated completion:{' '}
                      <strong>{formatCompletionDate(result.estimatedCompletionDate)}</strong>!
                    </>
                  )}
                </div>
              </div>
            )}
          </div>

          {/* Single Clean Saved Savings Goals Card */}
          <div className="row mt-5">
            <div className="col-12">
              <div className="card shadow-sm">
                <div className="card-header bg-dark text-white d-flex justify-content-between align-items-center">
                  <h5 className="mb-0">
                    <i className="bi bi-bookmark-star me-2" />
                    Saved Savings Goals
                  </h5>
                  <span className="badge bg-secondary">{savedGoals.length}</span>
                </div>
                <div className="card-body">
                  {goalsError && <div className="alert alert-danger">{goalsError}</div>}

                  {!isAuthenticated ? (
                    <div className="d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-2">
                      <span className="text-muted">
                        Sign in to save your savings goals to MySQL, log deposits, and track them
                        across sessions.
                      </span>
                      <div>
                        <Link
                          to="/login?next=/savings-planner"
                          className="btn btn-sm btn-primary me-2"
                        >
                          Sign In
                        </Link>
                        <Link
                          to="/register?next=/savings-planner"
                          className="btn btn-sm btn-outline-success"
                        >
                          Create Account
                        </Link>
                      </div>
                    </div>
                  ) : goalsLoading ? (
                    <p className="text-muted mb-0">Loading saved savings goals...</p>
                  ) : savedGoals.length === 0 ? (
                    <p className="text-muted mb-0">
                      No saved savings goals yet. Enter a goal above and click{' '}
                      <strong>Save Savings Goal</strong>.
                    </p>
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-hover align-middle mb-0">
                        <thead>
                          <tr>
                            <th>Goal</th>
                            <th>Target</th>
                            <th>Saved / Progress</th>
                            <th>Monthly</th>
                            <th>Remaining</th>
                            <th>Target Date</th>
                            <th>Log Deposit</th>
                            <th className="text-end">Actions</th>
                          </tr>
                        </thead>
                        <tbody>
                          {savedGoals.map((goal) => {
                            const pct = Number(goal.progressPercent || 0).toFixed(1);
                            return (
                              <tr key={goal.id}>
                                <td className="fw-semibold">{goal.goalName}</td>
                                <td>{formatCurrency(goal.goalAmount, goal.currency)}</td>
                                <td style={{ minWidth: '150px' }}>
                                  <div className="small fw-semibold">
                                    {formatCurrency(goal.savedAmount || 0, goal.currency)} ({pct}%)
                                  </div>
                                  <div className="progress mt-1" style={{ height: '8px' }}>
                                    <div
                                      className="progress-bar bg-success"
                                      style={{ width: `${pct}%` }}
                                    />
                                  </div>
                                </td>
                                <td>{formatCurrency(goal.monthlySaving, goal.currency)}/mo</td>
                                <td>
                                  <span
                                    className={`badge ${
                                      goal.monthsRequired === 0 ? 'bg-success' : 'bg-primary'
                                    }`}
                                  >
                                    {goal.monthsRequired === 0
                                      ? 'Completed'
                                      : `${goal.monthsRequired} mo`}
                                  </span>
                                </td>
                                <td>{formatCompletionDate(goal.estimatedCompletionDate)}</td>
                                <td style={{ minWidth: '185px' }}>
                                  <div className="input-group input-group-sm">
                                    <input
                                      type="number"
                                      min="0.01"
                                      step="0.01"
                                      className="form-control"
                                      placeholder="Amount"
                                      aria-label={`Deposit amount for ${goal.goalName}`}
                                      value={depositInputs[goal.id] ?? ''}
                                      onChange={(e) =>
                                        setDepositInputs((prev) => ({
                                          ...prev,
                                          [goal.id]: e.target.value
                                        }))
                                      }
                                    />
                                    <button
                                      type="button"
                                      className="btn btn-success"
                                      disabled={depositBusyId === goal.id}
                                      onClick={() => handleDeposit(goal.id)}
                                    >
                                      {depositBusyId === goal.id ? '...' : '+ Deposit'}
                                    </button>
                                  </div>
                                </td>
                                <td className="text-end text-nowrap">
                                  <button
                                    type="button"
                                    className="btn btn-sm btn-outline-primary me-1"
                                    onClick={() => handleLoadIntoForm(goal)}
                                  >
                                    Load
                                  </button>
                                  <button
                                    type="button"
                                    className="btn btn-sm btn-outline-danger"
                                    onClick={() => handleDeleteGoal(goal.id)}
                                  >
                                    Delete
                                  </button>
                                </td>
                              </tr>
                            );
                          })}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* How It Works */}
      <section className="section-muted">
        <div className="container">
          <div className="section-heading">
            <h2>How the Savings Planner Works</h2>
            <p>Three simple steps to track your savings goal.</p>
          </div>
          <div className="row justify-content-center">
            <div className="col-md-6">
              <ol className="list-group list-group-numbered">
                <li className="list-group-item d-flex justify-content-between align-items-start">
                  <div className="ms-2 me-auto">
                    <div className="fw-bold">Enter your goal name</div>
                    What are you saving for? New phone, vacation, emergency fund.
                  </div>
                </li>
                <li className="list-group-item d-flex justify-content-between align-items-start">
                  <div className="ms-2 me-auto">
                    <div className="fw-bold">Enter the goal amount</div>
                    How much total money do you need?
                  </div>
                </li>
                <li className="list-group-item d-flex justify-content-between align-items-start">
                  <div className="ms-2 me-auto">
                    <div className="fw-bold">Enter your monthly saving &amp; log deposits</div>
                    Save the goal and add incremental deposits as your fund grows.
                  </div>
                </li>
              </ol>
            </div>
          </div>
        </div>
      </section>
    </>
  );
}
