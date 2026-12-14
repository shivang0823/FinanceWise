import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { apiFetch } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';
import { useCurrency } from '../context/CurrencyContext';

const EMPTY_FORM = {
  planName: '',
  income: '',
  rent: '',
  food: '',
  transport: '',
  entertainment: '',
  other: ''
};

export default function BudgetPlanner() {
  const { isAuthenticated } = useAuth();
  const { currency, formatCurrency } = useCurrency();
  const navigate = useNavigate();

  const [form, setForm] = useState(EMPTY_FORM);
  const [editingPlanId, setEditingPlanId] = useState(null);
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const [incomeInvalid, setIncomeInvalid] = useState(false);

  const [savedPlans, setSavedPlans] = useState([]);
  const [plansLoading, setPlansLoading] = useState(false);
  const [plansError, setPlansError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadSavedBudgets = useCallback(async () => {
    if (!isAuthenticated) {
      setSavedPlans([]);
      return;
    }
    setPlansLoading(true);
    setPlansError('');
    try {
      const plans = await apiFetch('/api/budget/plans', { method: 'GET' });
      setSavedPlans(plans || []);
    } catch (err) {
      setPlansError(err.message);
    } finally {
      setPlansLoading(false);
    }
  }, [isAuthenticated]);

  useEffect(() => {
    loadSavedBudgets();
  }, [loadSavedBudgets]);

  const handleField = (field) => (e) => {
    setForm((prev) => ({ ...prev, [field]: e.target.value }));
    if (field === 'income') setIncomeInvalid(false);
  };

  const buildPayload = () => {
    const numOrZero = (val) => {
      const parsed = parseFloat(val);
      return Number.isNaN(parsed) ? 0 : parsed;
    };
    const incomeParsed = parseFloat(String(form.income).trim());
    return {
      planName: form.planName.trim(),
      currency,
      income: String(form.income).trim() === '' || Number.isNaN(incomeParsed) ? null : incomeParsed,
      rent: numOrZero(form.rent),
      food: numOrZero(form.food),
      transport: numOrZero(form.transport),
      entertainment: numOrZero(form.entertainment),
      other: numOrZero(form.other)
    };
  };

  const validateIncome = (payload, actionLabel) => {
    if (payload.income === null || payload.income <= 0) {
      setIncomeInvalid(true);
      setError(`Please enter your monthly income (greater than 0) before ${actionLabel}.`);
      setResult(null);
      return false;
    }
    return true;
  };

  const handleCalculate = async () => {
    setError('');
    setIncomeInvalid(false);
    const payload = buildPayload();
    if (!validateIncome(payload, 'calculating')) return;

    setSubmitting(true);
    try {
      const computed = await apiFetch('/api/budget/calculate', {
        method: 'POST',
        body: JSON.stringify(payload)
      });
      setResult(computed);
    } catch (err) {
      if (err.fieldErrors?.income) setIncomeInvalid(true);
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleSaveOrUpdate = async () => {
    setError('');
    setIncomeInvalid(false);

    if (!isAuthenticated) {
      navigate('/login?next=/budget-planner');
      return;
    }

    const payload = buildPayload();
    if (!validateIncome(payload, editingPlanId ? 'updating' : 'saving')) return;

    setSubmitting(true);
    try {
      const isEditing = editingPlanId !== null;
      const saved = await apiFetch(
        isEditing ? `/api/budget/plans/${editingPlanId}` : '/api/budget/plans',
        {
          method: isEditing ? 'PUT' : 'POST',
          body: JSON.stringify(payload)
        }
      );
      setResult(saved);
      setEditingPlanId(saved.id);
      await loadSavedBudgets();
    } catch (err) {
      if (err.status === 401) {
        navigate('/login?next=/budget-planner');
        return;
      }
      if (err.fieldErrors?.income) setIncomeInvalid(true);
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleReset = () => {
    setForm(EMPTY_FORM);
    setEditingPlanId(null);
    setResult(null);
    setError('');
    setIncomeInvalid(false);
  };

  const handleEditLoad = (plan) => {
    setForm({
      planName: plan.planName || '',
      income: String(plan.income),
      rent: String(plan.rent),
      food: String(plan.food),
      transport: String(plan.transport),
      entertainment: String(plan.entertainment),
      other: String(plan.other)
    });
    setEditingPlanId(plan.id);
    setResult(plan);
    setError('');
    setIncomeInvalid(false);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleDelete = async (planId) => {
    setError('');
    try {
      await apiFetch(`/api/budget/plans/${planId}`, { method: 'DELETE' });
      if (editingPlanId === planId) {
        setEditingPlanId(null);
      }
      await loadSavedBudgets();
    } catch (err) {
      setError(err.message);
    }
  };

  const displayCurrency = result?.currency || currency;

  return (
    <>
      <section className="hero-section">
        <div className="container">
          <h1>
            <i className="bi bi-journal-check me-2" />
            Budget Planner
          </h1>
          <p>
            Enter your monthly income and expenses below.
            <br />
            We&apos;ll calculate your total spending and how much you save.
          </p>
        </div>
      </section>

      <section className="budget-form-section">
        <div className="container">
          <div className="row justify-content-center">
            {/* Input Form */}
            <div className="col-lg-7">
              <div className="card shadow-sm">
                <div className="card-header bg-primary text-white d-flex justify-content-between align-items-center">
                  <h5 className="mb-0">
                    <i className="bi bi-pencil-square me-2" />
                    {editingPlanId ? 'Edit Monthly Budget Plan' : 'Monthly Budget Form'}
                  </h5>
                  {editingPlanId && (
                    <span className="badge bg-light text-primary">Editing #{editingPlanId}</span>
                  )}
                </div>
                <div className="card-body">
                  <form onSubmit={(e) => e.preventDefault()} noValidate>
                    <div className="mb-3">
                      <label htmlFor="planName" className="form-label fw-bold">
                        <i className="bi bi-tag text-primary me-1" /> Budget Plan Name{' '}
                        <span className="text-muted fw-normal small">(optional)</span>
                      </label>
                      <input
                        type="text"
                        className="form-control"
                        id="planName"
                        placeholder="e.g. April 2026 Budget"
                        value={form.planName}
                        onChange={handleField('planName')}
                      />
                    </div>

                    <div className="mb-3">
                      <label htmlFor="income" className="form-label fw-bold">
                        <i className="bi bi-cash-coin text-success me-1" /> Monthly Income ({currency})
                      </label>
                      <input
                        type="number"
                        className={`form-control ${incomeInvalid ? 'is-invalid' : ''}`}
                        id="income"
                        placeholder="e.g. 3000"
                        min="0"
                        value={form.income}
                        onChange={handleField('income')}
                      />
                    </div>

                    <hr />
                    <p className="text-muted fw-bold mb-3">Monthly Expenses</p>

                    <div className="mb-3">
                      <label htmlFor="rent" className="form-label">
                        <i className="bi bi-house me-1" /> Rent ({currency})
                      </label>
                      <input
                        type="number"
                        className="form-control"
                        id="rent"
                        placeholder="e.g. 800"
                        min="0"
                        value={form.rent}
                        onChange={handleField('rent')}
                      />
                    </div>

                    <div className="mb-3">
                      <label htmlFor="food" className="form-label">
                        <i className="bi bi-cart me-1" /> Food / Groceries ({currency})
                      </label>
                      <input
                        type="number"
                        className="form-control"
                        id="food"
                        placeholder="e.g. 300"
                        min="0"
                        value={form.food}
                        onChange={handleField('food')}
                      />
                    </div>

                    <div className="mb-3">
                      <label htmlFor="transport" className="form-label">
                        <i className="bi bi-bus-front me-1" /> Transportation ({currency})
                      </label>
                      <input
                        type="number"
                        className="form-control"
                        id="transport"
                        placeholder="e.g. 150"
                        min="0"
                        value={form.transport}
                        onChange={handleField('transport')}
                      />
                    </div>

                    <div className="mb-3">
                      <label htmlFor="entertainment" className="form-label">
                        <i className="bi bi-film me-1" /> Entertainment ({currency})
                      </label>
                      <input
                        type="number"
                        className="form-control"
                        id="entertainment"
                        placeholder="e.g. 100"
                        min="0"
                        value={form.entertainment}
                        onChange={handleField('entertainment')}
                      />
                    </div>

                    <div className="mb-4">
                      <label htmlFor="other" className="form-label">
                        <i className="bi bi-three-dots me-1" /> Other Expenses ({currency})
                      </label>
                      <input
                        type="number"
                        className="form-control"
                        id="other"
                        placeholder="e.g. 200"
                        min="0"
                        value={form.other}
                        onChange={handleField('other')}
                      />
                    </div>

                    <div className="d-grid gap-2">
                      <button
                        type="button"
                        className="btn btn-primary btn-lg"
                        disabled={submitting}
                        onClick={handleCalculate}
                      >
                        <i className="bi bi-calculator me-2" />
                        Calculate Budget
                      </button>

                      <button
                        type="button"
                        className="btn btn-success"
                        disabled={submitting}
                        onClick={handleSaveOrUpdate}
                      >
                        <i className="bi bi-cloud-arrow-up me-2" />
                        {editingPlanId ? 'Update Saved Plan' : 'Save Budget Plan'}
                      </button>

                      {editingPlanId && (
                        <button
                          type="button"
                          className="btn btn-outline-warning"
                          onClick={() => setEditingPlanId(null)}
                        >
                          <i className="bi bi-x-circle me-2" />
                          Cancel Edit (Save as New)
                        </button>
                      )}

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

                  {error && <div className="alert alert-danger mt-3 mb-0">{error}</div>}
                </div>
              </div>
            </div>

            {/* Results Column */}
            {result && (
              <div className="col-lg-5 mt-4 mt-lg-0">
                <h5 className="fw-bold text-primary mb-3">
                  <i className="bi bi-bar-chart-fill me-2" />
                  Your Budget Summary
                </h5>

                <div className="row g-3">
                  <div className="col-6">
                    <div className="card text-center border-primary">
                      <div className="card-body">
                        <i className="bi bi-cash-coin fs-3 text-primary" />
                        <p className="card-text text-muted small mt-1">Total Income</p>
                        <h5 className="card-title text-primary fw-bold">
                          {formatCurrency(result.income, displayCurrency)}
                        </h5>
                      </div>
                    </div>
                  </div>

                  <div className="col-6">
                    <div className="card text-center border-danger">
                      <div className="card-body">
                        <i className="bi bi-receipt fs-3 text-danger" />
                        <p className="card-text text-muted small mt-1">Total Expenses</p>
                        <h5 className="card-title text-danger fw-bold">
                          {formatCurrency(result.totalExpenses, displayCurrency)}
                        </h5>
                      </div>
                    </div>
                  </div>

                  <div className="col-12">
                    <div
                      className={`card text-center ${
                        result.status === 'SURPLUS'
                          ? 'border-success'
                          : result.status === 'BALANCED'
                          ? 'border-warning'
                          : 'border-danger'
                      }`}
                    >
                      <div className="card-body">
                        <i
                          className={`bi bi-piggy-bank fs-3 ${
                            result.status === 'SURPLUS'
                              ? 'text-success'
                              : result.status === 'BALANCED'
                              ? 'text-warning'
                              : 'text-danger'
                          }`}
                        />
                        <p className="card-text text-muted small mt-1">
                          Remaining Balance / Savings
                        </p>
                        <h5
                          className={`card-title fw-bold ${
                            result.status === 'SURPLUS'
                              ? 'text-success'
                              : result.status === 'BALANCED'
                              ? 'text-warning'
                              : 'text-danger'
                          }`}
                        >
                          {formatCurrency(result.remainingSavings, displayCurrency)}
                        </h5>
                      </div>
                    </div>
                  </div>
                </div>

                <div className="card mt-3">
                  <div className="card-header fw-bold">Expense Breakdown</div>
                  <div className="card-body p-0">
                    <table className="table table-striped mb-0">
                      <thead className="table-dark">
                        <tr>
                          <th>Category</th>
                          <th>Amount</th>
                        </tr>
                      </thead>
                      <tbody>
                        <tr>
                          <td>Rent</td>
                          <td>{formatCurrency(result.rent, displayCurrency)}</td>
                        </tr>
                        <tr>
                          <td>Food</td>
                          <td>{formatCurrency(result.food, displayCurrency)}</td>
                        </tr>
                        <tr>
                          <td>Transport</td>
                          <td>{formatCurrency(result.transport, displayCurrency)}</td>
                        </tr>
                        <tr>
                          <td>Entertainment</td>
                          <td>{formatCurrency(result.entertainment, displayCurrency)}</td>
                        </tr>
                        <tr>
                          <td>Other</td>
                          <td>{formatCurrency(result.other, displayCurrency)}</td>
                        </tr>
                      </tbody>
                    </table>
                  </div>
                </div>

                {result.status === 'SURPLUS' && (
                  <div className="alert alert-success mt-3">
                    <i className="bi bi-check-circle-fill me-2" />
                    <strong>Great job!</strong> You are saving{' '}
                    <strong>{Number(result.savingsPercent).toFixed(1)}%</strong> of your income (
                    {formatCurrency(result.remainingSavings, displayCurrency)}).
                  </div>
                )}

                {result.status === 'BALANCED' && (
                  <div className="alert alert-warning mt-3">
                    <i className="bi bi-exclamation-triangle-fill me-2" />
                    <strong>Balanced budget.</strong> Your expenses match your income exactly. Try
                    cutting wants to build savings.
                  </div>
                )}

                {result.status === 'DEFICIT' && (
                  <div className="alert alert-danger mt-3">
                    <i className="bi bi-x-circle-fill me-2" />
                    <strong>Deficit warning!</strong> You are overspending by{' '}
                    <strong>{Math.abs(Number(result.savingsPercent)).toFixed(1)}%</strong> (
                    {formatCurrency(Math.abs(result.remainingSavings), displayCurrency)}). Consider
                    reducing expenses.
                  </div>
                )}
              </div>
            )}
          </div>

          {/* Saved Budget Plans History */}
          <div className="row mt-5">
            <div className="col-12">
              <div className="card shadow-sm">
                <div className="card-header bg-dark text-white d-flex justify-content-between align-items-center">
                  <h5 className="mb-0">
                    <i className="bi bi-clock-history me-2" />
                    Saved Budget Plans
                  </h5>
                  <span className="badge bg-secondary">{savedPlans.length}</span>
                </div>
                <div className="card-body">
                  {!isAuthenticated ? (
                    <div className="d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-2">
                      <span className="text-muted">
                        Sign in to save your monthly budget plans to MySQL and view or edit them
                        anytime.
                      </span>
                      <div>
                        <Link
                          to="/login?next=/budget-planner"
                          className="btn btn-sm btn-primary me-2"
                        >
                          Sign In
                        </Link>
                        <Link
                          to="/register?next=/budget-planner"
                          className="btn btn-sm btn-outline-success"
                        >
                          Create Account
                        </Link>
                      </div>
                    </div>
                  ) : plansLoading ? (
                    <p className="text-muted mb-0">Loading saved budget plans...</p>
                  ) : plansError ? (
                    <div className="alert alert-danger mb-0">{plansError}</div>
                  ) : savedPlans.length === 0 ? (
                    <p className="text-muted mb-0">
                      No saved budget plans yet. Fill out the form above and click{' '}
                      <strong>Save Budget Plan</strong>.
                    </p>
                  ) : (
                    <div className="table-responsive">
                      <table className="table table-hover align-middle mb-0">
                        <thead>
                          <tr>
                            <th>Plan</th>
                            <th>Income</th>
                            <th>Expenses</th>
                            <th>Savings</th>
                            <th>Status</th>
                            <th>Saved</th>
                            <th className="text-end">Actions</th>
                          </tr>
                        </thead>
                        <tbody>
                          {savedPlans.map((plan) => {
                            const badgeClass =
                              plan.status === 'SURPLUS'
                                ? 'bg-success'
                                : plan.status === 'BALANCED'
                                ? 'bg-warning text-dark'
                                : 'bg-danger';
                            return (
                              <tr key={plan.id}>
                                <td className="fw-semibold">{plan.planName}</td>
                                <td>{formatCurrency(plan.income, plan.currency)}</td>
                                <td>{formatCurrency(plan.totalExpenses, plan.currency)}</td>
                                <td className="fw-bold">
                                  {formatCurrency(plan.remainingSavings, plan.currency)}
                                </td>
                                <td>
                                  <span className={`badge ${badgeClass}`}>{plan.status}</span>
                                </td>
                                <td className="text-muted small">
                                  {plan.createdAt
                                    ? new Date(plan.createdAt).toLocaleDateString()
                                    : ''}
                                </td>
                                <td className="text-end">
                                  <button
                                    type="button"
                                    className="btn btn-sm btn-outline-primary me-1"
                                    onClick={() => handleEditLoad(plan)}
                                  >
                                    Edit
                                  </button>
                                  <button
                                    type="button"
                                    className="btn btn-sm btn-outline-danger"
                                    onClick={() => handleDelete(plan.id)}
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
    </>
  );
}
