import { useState } from 'react';
import { apiFetch } from '../api/apiClient';
import { useCurrency } from '../context/CurrencyContext';

export default function Calculators() {
  const { currency, formatCurrency } = useCurrency();

  // 1. EMI State
  const [emi, setEmi] = useState({ principal: '', rate: '', years: '' });
  const [emiResult, setEmiResult] = useState(null);
  const [emiError, setEmiError] = useState('');
  const [emiInvalid, setEmiInvalid] = useState({});

  // 2. Simple Interest State
  const [si, setSi] = useState({ principal: '', rate: '', years: '' });
  const [siResult, setSiResult] = useState(null);
  const [siError, setSiError] = useState('');
  const [siInvalid, setSiInvalid] = useState({});

  // 3. Compound Interest State
  const [ci, setCi] = useState({ principal: '', rate: '', years: '', frequency: '4' });
  const [ciResult, setCiResult] = useState(null);
  const [ciError, setCiError] = useState('');
  const [ciInvalid, setCiInvalid] = useState({});

  // 4. 50-30-20 Budget Split State
  const [splitIncome, setSplitIncome] = useState('');
  const [splitResult, setSplitResult] = useState(null);
  const [splitError, setSplitError] = useState('');
  const [splitInvalid, setSplitInvalid] = useState(false);

  const calculateEMI = async () => {
    setEmiError('');
    setEmiResult(null);
    const p = parseFloat(emi.principal);
    const r = parseFloat(emi.rate);
    const y = parseFloat(emi.years);
    const invalid = {
      principal: Number.isNaN(p) || p <= 0,
      rate: Number.isNaN(r) || r <= 0,
      years: Number.isNaN(y) || y <= 0
    };
    setEmiInvalid(invalid);
    if (invalid.principal || invalid.rate || invalid.years) {
      setEmiError('Please enter valid positive numbers in all fields.');
      return;
    }
    try {
      const data = await apiFetch('/api/calculators/emi', {
        method: 'POST',
        body: JSON.stringify({ principal: p, annualRate: r, years: y })
      });
      setEmiResult(data);
    } catch (err) {
      setEmiError(err.message);
    }
  };

  const calculateSI = async () => {
    setSiError('');
    setSiResult(null);
    const p = parseFloat(si.principal);
    const r = parseFloat(si.rate);
    const y = parseFloat(si.years);
    const invalid = {
      principal: Number.isNaN(p) || p <= 0,
      rate: Number.isNaN(r) || r <= 0,
      years: Number.isNaN(y) || y <= 0
    };
    setSiInvalid(invalid);
    if (invalid.principal || invalid.rate || invalid.years) {
      setSiError('Please enter valid positive numbers in all fields.');
      return;
    }
    try {
      const data = await apiFetch('/api/calculators/simple-interest', {
        method: 'POST',
        body: JSON.stringify({ principal: p, annualRate: r, years: y })
      });
      setSiResult(data);
    } catch (err) {
      setSiError(err.message);
    }
  };

  const calculateCI = async () => {
    setCiError('');
    setCiResult(null);
    const p = parseFloat(ci.principal);
    const r = parseFloat(ci.rate);
    const y = parseFloat(ci.years);
    const f = parseInt(ci.frequency, 10);
    const invalid = {
      principal: Number.isNaN(p) || p <= 0,
      rate: Number.isNaN(r) || r <= 0,
      years: Number.isNaN(y) || y <= 0
    };
    setCiInvalid(invalid);
    if (invalid.principal || invalid.rate || invalid.years) {
      setCiError('Please enter valid positive numbers in all fields.');
      return;
    }
    try {
      const data = await apiFetch('/api/calculators/compound-interest', {
        method: 'POST',
        body: JSON.stringify({ principal: p, annualRate: r, years: y, frequency: f })
      });
      setCiResult(data);
    } catch (err) {
      setCiError(err.message);
    }
  };

  const calculateBudgetSplit = async () => {
    setSplitError('');
    setSplitResult(null);
    setSplitInvalid(false);
    const income = parseFloat(splitIncome);
    if (Number.isNaN(income) || income <= 0) {
      setSplitInvalid(true);
      setSplitError('Please enter a valid monthly net income.');
      return;
    }
    try {
      const data = await apiFetch('/api/calculators/budget-split', {
        method: 'POST',
        body: JSON.stringify({ income })
      });
      setSplitResult(data);
    } catch (err) {
      setSplitError(err.message);
    }
  };

  return (
    <>
      <section className="hero-section" style={{ backgroundColor: '#6f42c1' }}>
        <div className="container">
          <h1>
            <i className="bi bi-calculator me-2" />
            Financial Calculators
          </h1>
          <p>
            Four simple beginner-friendly calculators to help you plan
            <br />
            your loans, interest, and budget splits.
          </p>
        </div>
      </section>

      <section className="about-section">
        <div className="container">
          <div className="section-heading">
            <h2>Choose a Calculator</h2>
            <p>Enter your values and click the Calculate button to see instant results.</p>
          </div>

          <div className="row g-4">
            {/* 1. EMI Calculator */}
            <div className="col-md-6">
              <div className="calc-card h-100">
                <h5>
                  <i className="bi bi-bank2 me-2 text-primary" />
                  1. EMI Calculator
                </h5>
                <p className="text-muted small">
                  EMI = Equated Monthly Installment. This is the fixed amount you pay every month to
                  repay a loan.
                  <br />
                  <strong>Formula:</strong> EMI = [P &times; r &times; (1+r)<sup>n</sup>] /
                  [(1+r)<sup>n</sup> &ndash; 1]
                </p>

                <div className="mb-3">
                  <label htmlFor="emiPrincipal" className="form-label">
                    Loan Amount (Principal) ({currency})
                  </label>
                  <input
                    type="number"
                    className={`form-control ${emiInvalid.principal ? 'is-invalid' : ''}`}
                    id="emiPrincipal"
                    placeholder="e.g. 100000"
                    min="1"
                    value={emi.principal}
                    onChange={(e) => setEmi((p) => ({ ...p, principal: e.target.value }))}
                  />
                </div>

                <div className="mb-3">
                  <label htmlFor="emiRate" className="form-label">
                    Annual Interest Rate (%)
                  </label>
                  <input
                    type="number"
                    className={`form-control ${emiInvalid.rate ? 'is-invalid' : ''}`}
                    id="emiRate"
                    placeholder="e.g. 8.5"
                    step="0.1"
                    min="0.1"
                    value={emi.rate}
                    onChange={(e) => setEmi((p) => ({ ...p, rate: e.target.value }))}
                  />
                </div>

                <div className="mb-3">
                  <label htmlFor="emiYears" className="form-label">
                    Loan Tenure (Years)
                  </label>
                  <input
                    type="number"
                    className={`form-control ${emiInvalid.years ? 'is-invalid' : ''}`}
                    id="emiYears"
                    placeholder="e.g. 5"
                    min="1"
                    value={emi.years}
                    onChange={(e) => setEmi((p) => ({ ...p, years: e.target.value }))}
                  />
                </div>

                <button type="button" className="btn btn-primary w-100" onClick={calculateEMI}>
                  <i className="bi bi-calculator me-2" />
                  Calculate EMI
                </button>

                {emiResult && (
                  <div className="result-box d-block">
                    <p>
                      <strong>Monthly EMI:</strong>{' '}
                      <span className="text-primary fw-bold">
                        {formatCurrency(emiResult.monthlyEmi)}
                      </span>
                    </p>
                    <p>
                      <strong>Total Payment:</strong> {formatCurrency(emiResult.totalPayment)}
                    </p>
                    <p>
                      <strong>Total Interest:</strong> {formatCurrency(emiResult.totalInterest)}
                    </p>
                  </div>
                )}

                {emiError && <div className="alert alert-danger mt-2 mb-0">{emiError}</div>}
              </div>
            </div>

            {/* 2. Simple Interest Calculator */}
            <div className="col-md-6">
              <div className="calc-card h-100">
                <h5>
                  <i className="bi bi-percent me-2 text-success" />
                  2. Simple Interest Calculator
                </h5>
                <p className="text-muted small">
                  Simple Interest is calculated only on the original principal amount.
                  <br />
                  <strong>Formula:</strong> SI = (Principal &times; Rate &times; Time) / 100
                </p>

                <div className="mb-3">
                  <label htmlFor="siPrincipal" className="form-label">
                    Principal Amount ({currency})
                  </label>
                  <input
                    type="number"
                    className={`form-control ${siInvalid.principal ? 'is-invalid' : ''}`}
                    id="siPrincipal"
                    placeholder="e.g. 5000"
                    min="1"
                    value={si.principal}
                    onChange={(e) => setSi((p) => ({ ...p, principal: e.target.value }))}
                  />
                </div>

                <div className="mb-3">
                  <label htmlFor="siRate" className="form-label">
                    Annual Interest Rate (%)
                  </label>
                  <input
                    type="number"
                    className={`form-control ${siInvalid.rate ? 'is-invalid' : ''}`}
                    id="siRate"
                    placeholder="e.g. 6"
                    step="0.1"
                    min="0.1"
                    value={si.rate}
                    onChange={(e) => setSi((p) => ({ ...p, rate: e.target.value }))}
                  />
                </div>

                <div className="mb-3">
                  <label htmlFor="siTime" className="form-label">
                    Time Period (Years)
                  </label>
                  <input
                    type="number"
                    className={`form-control ${siInvalid.years ? 'is-invalid' : ''}`}
                    id="siTime"
                    placeholder="e.g. 3"
                    min="1"
                    value={si.years}
                    onChange={(e) => setSi((p) => ({ ...p, years: e.target.value }))}
                  />
                </div>

                <button type="button" className="btn btn-success w-100" onClick={calculateSI}>
                  <i className="bi bi-calculator me-2" />
                  Calculate Simple Interest
                </button>

                {siResult && (
                  <div className="result-box d-block">
                    <p>
                      <strong>Interest Earned:</strong>{' '}
                      <span className="text-success fw-bold">
                        {formatCurrency(siResult.interestEarned)}
                      </span>
                    </p>
                    <p>
                      <strong>Total Amount:</strong> {formatCurrency(siResult.totalAmount)}
                    </p>
                  </div>
                )}

                {siError && <div className="alert alert-danger mt-2 mb-0">{siError}</div>}
              </div>
            </div>

            {/* 3. Compound Interest Calculator */}
            <div className="col-md-6">
              <div className="calc-card h-100">
                <h5>
                  <i className="bi bi-graph-up-arrow me-2 text-warning" />
                  3. Compound Interest Calculator
                </h5>
                <p className="text-muted small">
                  Compound Interest is calculated on the principal AND on the interest earned so
                  far.
                  <br />
                  <strong>Formula:</strong> A = P &times; (1 + r/n)<sup>nt</sup>, CI = A &ndash; P
                </p>

                <div className="mb-3">
                  <label htmlFor="ciPrincipal" className="form-label">
                    Principal Amount ({currency})
                  </label>
                  <input
                    type="number"
                    className={`form-control ${ciInvalid.principal ? 'is-invalid' : ''}`}
                    id="ciPrincipal"
                    placeholder="e.g. 10000"
                    min="1"
                    value={ci.principal}
                    onChange={(e) => setCi((p) => ({ ...p, principal: e.target.value }))}
                  />
                </div>

                <div className="mb-3">
                  <label htmlFor="ciRate" className="form-label">
                    Annual Interest Rate (%)
                  </label>
                  <input
                    type="number"
                    className={`form-control ${ciInvalid.rate ? 'is-invalid' : ''}`}
                    id="ciRate"
                    placeholder="e.g. 7"
                    step="0.1"
                    min="0.1"
                    value={ci.rate}
                    onChange={(e) => setCi((p) => ({ ...p, rate: e.target.value }))}
                  />
                </div>

                <div className="mb-3">
                  <label htmlFor="ciTime" className="form-label">
                    Time Period (Years)
                  </label>
                  <input
                    type="number"
                    className={`form-control ${ciInvalid.years ? 'is-invalid' : ''}`}
                    id="ciTime"
                    placeholder="e.g. 5"
                    min="1"
                    value={ci.years}
                    onChange={(e) => setCi((p) => ({ ...p, years: e.target.value }))}
                  />
                </div>

                <div className="mb-3">
                  <label htmlFor="ciFrequency" className="form-label">
                    Compounding Frequency
                  </label>
                  <select
                    className="form-select"
                    id="ciFrequency"
                    value={ci.frequency}
                    onChange={(e) => setCi((p) => ({ ...p, frequency: e.target.value }))}
                  >
                    <option value="1">Annually (Once per year)</option>
                    <option value="2">Semi-Annually (Twice per year)</option>
                    <option value="4">Quarterly (4 times per year)</option>
                    <option value="12">Monthly (12 times per year)</option>
                  </select>
                </div>

                <button
                  type="button"
                  className="btn btn-warning w-100 text-dark"
                  onClick={calculateCI}
                >
                  <i className="bi bi-calculator me-2" />
                  Calculate Compound Interest
                </button>

                {ciResult && (
                  <div className="result-box d-block">
                    <p>
                      <strong>Interest Earned:</strong>{' '}
                      <span className="text-success fw-bold">
                        {formatCurrency(ciResult.interestEarned)}
                      </span>
                    </p>
                    <p>
                      <strong>Total Amount (Accumulated):</strong>{' '}
                      {formatCurrency(ciResult.totalAmount)}
                    </p>
                  </div>
                )}

                {ciError && <div className="alert alert-danger mt-2 mb-0">{ciError}</div>}
              </div>
            </div>

            {/* 4. 50-30-20 Budget Split */}
            <div className="col-md-6">
              <div className="calc-card h-100">
                <h5>
                  <i className="bi bi-pie-chart me-2 text-danger" />
                  4. 50-30-20 Budget Calculator
                </h5>
                <p className="text-muted small">
                  The 50-30-20 rule divides your monthly income into three categories:{' '}
                  <strong>50% Needs</strong>, <strong>30% Wants</strong>,{' '}
                  <strong>20% Savings</strong>.
                </p>

                <div className="mb-4">
                  <label htmlFor="budgetIncome" className="form-label">
                    Monthly Net Income ({currency})
                  </label>
                  <input
                    type="number"
                    className={`form-control ${splitInvalid ? 'is-invalid' : ''}`}
                    id="budgetIncome"
                    placeholder="e.g. 4000"
                    min="1"
                    value={splitIncome}
                    onChange={(e) => {
                      setSplitIncome(e.target.value);
                      setSplitInvalid(false);
                    }}
                  />
                </div>

                <button
                  type="button"
                  className="btn btn-danger w-100"
                  onClick={calculateBudgetSplit}
                >
                  <i className="bi bi-pie-chart me-2" />
                  Calculate 50-30-20 Split
                </button>

                {splitResult && (
                  <>
                    <div className="result-box d-block">
                      <p>
                        <strong>Needs (50%):</strong>{' '}
                        <span className="text-primary fw-bold">
                          {formatCurrency(splitResult.needs)}
                        </span>{' '}
                        (Housing, Groceries, Bills)
                      </p>
                      <p>
                        <strong>Wants (30%):</strong>{' '}
                        <span className="text-warning fw-bold">
                          {formatCurrency(splitResult.wants)}
                        </span>{' '}
                        (Dining out, Hobby, Travel)
                      </p>
                      <p>
                        <strong>Savings / Debt (20%):</strong>{' '}
                        <span className="text-success fw-bold">
                          {formatCurrency(splitResult.savings)}
                        </span>{' '}
                        (Emergency fund, Investments)
                      </p>
                    </div>

                    <div className="mt-3">
                      <div className="progress" style={{ height: '25px' }}>
                        <div className="progress-bar bg-primary" style={{ width: '50%' }}>
                          50% Needs
                        </div>
                        <div
                          className="progress-bar bg-warning text-dark"
                          style={{ width: '30%' }}
                        >
                          30% Wants
                        </div>
                        <div className="progress-bar bg-success" style={{ width: '20%' }}>
                          20% Savings
                        </div>
                      </div>
                    </div>
                  </>
                )}

                {splitError && <div className="alert alert-danger mt-2 mb-0">{splitError}</div>}
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Formula Reference Table */}
      <section className="section-muted">
        <div className="container">
          <div className="section-heading">
            <h2>Formula Reference Table</h2>
            <p>Quick reference for all formulas used in the calculators above.</p>
          </div>
          <div className="table-responsive">
            <table className="table table-bordered table-hover table-striped">
              <thead className="table-dark text-center">
                <tr>
                  <th>#</th>
                  <th>Calculator</th>
                  <th>Formula</th>
                  <th>Variables</th>
                </tr>
              </thead>
              <tbody>
                <tr>
                  <td>1</td>
                  <td>EMI</td>
                  <td>
                    EMI = [P &times; r &times; (1+r)<sup>n</sup>] / [(1+r)<sup>n</sup> &ndash; 1]
                  </td>
                  <td>P=Principal, r=Monthly Rate, n=Months</td>
                </tr>
                <tr>
                  <td>2</td>
                  <td>Simple Interest</td>
                  <td>SI = (P &times; R &times; T) / 100</td>
                  <td>P=Principal, R=Rate, T=Time (years)</td>
                </tr>
                <tr>
                  <td>3</td>
                  <td>Compound Interest</td>
                  <td>
                    A = P &times; (1 + r/n)<sup>nt</sup>
                  </td>
                  <td>P=Principal, r=Rate, n=Frequency, t=Time</td>
                </tr>
                <tr>
                  <td>4</td>
                  <td>50-30-20 Budget</td>
                  <td>Needs=50%, Wants=30%, Savings=20%</td>
                  <td>Based on monthly net income</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>
    </>
  );
}
