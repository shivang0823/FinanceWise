// budget.js - Monthly Budget Planner Logic (backed by Spring Boot REST API)

let lastBudgetResult = null;
let savedBudgetsCache = [];

function readBudgetPayload() {
    const numOrZero = (id) => {
        const val = parseFloat(document.getElementById(id).value);
        return Number.isNaN(val) ? 0 : val;
    };

    const incomeRaw = document.getElementById('income').value.trim();
    const incomeVal = parseFloat(incomeRaw);

    return {
        planName: (document.getElementById('planName')?.value || '').trim(),
        currency: window.getSelectedCurrency(),
        income: incomeRaw === '' || Number.isNaN(incomeVal) ? null : incomeVal,
        rent: numOrZero('rent'),
        food: numOrZero('food'),
        transport: numOrZero('transport'),
        entertainment: numOrZero('entertainment'),
        other: numOrZero('other')
    };
}

function renderBudgetSummary(data) {
    lastBudgetResult = data;
    const formatCurrency = (val) => window.formatCurrencyWithCode(val, data.currency || window.getSelectedCurrency());

    document.getElementById('resultIncome').innerText = formatCurrency(data.income);
    document.getElementById('resultExpenses').innerText = formatCurrency(data.totalExpenses);

    const savingsElement = document.getElementById('resultSavings');
    savingsElement.innerText = formatCurrency(data.remainingSavings);

    document.getElementById('tRent').innerText = formatCurrency(data.rent);
    document.getElementById('tFood').innerText = formatCurrency(data.food);
    document.getElementById('tTransport').innerText = formatCurrency(data.transport);
    document.getElementById('tEntertain').innerText = formatCurrency(data.entertainment);
    document.getElementById('tOther').innerText = formatCurrency(data.other);

    const savingsCard = document.getElementById('savingsCard');
    const savingsAlert = document.getElementById('savingsAlert');

    if (data.status === 'SURPLUS') {
        savingsCard.className = 'card text-center border-success';
        savingsElement.className = 'card-title text-success fw-bold';
        savingsAlert.className = 'alert alert-success mt-3';
        savingsAlert.innerHTML = `<i class="bi bi-check-circle-fill me-2"></i><strong>Great job!</strong> You are saving <strong>${Number(data.savingsPercent).toFixed(1)}%</strong> of your income (${formatCurrency(data.remainingSavings)}).`;
    } else if (data.status === 'BALANCED') {
        savingsCard.className = 'card text-center border-warning';
        savingsElement.className = 'card-title text-warning fw-bold';
        savingsAlert.className = 'alert alert-warning mt-3';
        savingsAlert.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-2"></i><strong>Balanced budget.</strong> Your expenses match your income exactly. Try cutting wants to build savings.`;
    } else {
        savingsCard.className = 'card text-center border-danger';
        savingsElement.className = 'card-title text-danger fw-bold';
        savingsAlert.className = 'alert alert-danger mt-3';
        const deficitPct = Math.abs(Number(data.savingsPercent)).toFixed(1);
        savingsAlert.innerHTML = `<i class="bi bi-x-circle-fill me-2"></i><strong>Deficit warning!</strong> You are overspending by <strong>${deficitPct}%</strong> (${formatCurrency(Math.abs(data.remainingSavings))}). Consider reducing expenses.`;
    }

    document.getElementById('budgetResults').style.display = 'block';
}

function showBudgetError(message) {
    const budgetError = document.getElementById('budgetError');
    budgetError.innerText = message;
    budgetError.style.display = 'block';
    document.getElementById('budgetResults').style.display = 'none';
}

async function calculateBudget() {
    const incomeInput = document.getElementById('income');
    const budgetError = document.getElementById('budgetError');
    budgetError.style.display = 'none';
    incomeInput.classList.remove('is-invalid');

    const payload = readBudgetPayload();
    if (payload.income === null || payload.income <= 0) {
        incomeInput.classList.add('is-invalid');
        showBudgetError('Please enter your monthly income (greater than 0) before calculating.');
        return;
    }

    try {
        const result = await window.apiFetch('/api/budget/calculate', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
        renderBudgetSummary(result);
    } catch (err) {
        if (err.fieldErrors && err.fieldErrors.income) {
            incomeInput.classList.add('is-invalid');
        }
        showBudgetError(err.message);
    }
}

async function saveBudgetPlan() {
    const incomeInput = document.getElementById('income');
    const budgetError = document.getElementById('budgetError');
    budgetError.style.display = 'none';
    incomeInput.classList.remove('is-invalid');

    if (!window.currentUser) {
        window.location.href = 'login.html?next=budget-planner.html';
        return;
    }

    const payload = readBudgetPayload();
    if (payload.income === null || payload.income <= 0) {
        incomeInput.classList.add('is-invalid');
        showBudgetError('Please enter your monthly income (greater than 0) before saving.');
        return;
    }

    try {
        const saved = await window.apiFetch('/api/budget/plans', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
        renderBudgetSummary(saved);
        await loadSavedBudgets();
    } catch (err) {
        if (err.status === 401) {
            window.location.href = 'login.html?next=budget-planner.html';
            return;
        }
        showBudgetError(err.message);
    }
}

function resetBudget() {
    document.getElementById('budgetForm').reset();
    document.getElementById('income').classList.remove('is-invalid');
    document.getElementById('budgetError').style.display = 'none';
    document.getElementById('budgetResults').style.display = 'none';
    lastBudgetResult = null;
}

function loadBudgetIntoForm(planId) {
    const plan = savedBudgetsCache.find(p => p.id === planId);
    if (!plan) return;

    if (document.getElementById('planName')) document.getElementById('planName').value = plan.planName || '';
    document.getElementById('income').value = plan.income;
    document.getElementById('rent').value = plan.rent;
    document.getElementById('food').value = plan.food;
    document.getElementById('transport').value = plan.transport;
    document.getElementById('entertainment').value = plan.entertainment;
    document.getElementById('other').value = plan.other;
    document.getElementById('budgetError').style.display = 'none';
    renderBudgetSummary(plan);
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

async function deleteBudgetPlan(planId) {
    try {
        await window.apiFetch(`/api/budget/plans/${planId}`, { method: 'DELETE' });
        await loadSavedBudgets();
    } catch (err) {
        showBudgetError(err.message);
    }
}

async function loadSavedBudgets() {
    const container = document.getElementById('savedBudgetsContainer');
    const countBadge = document.getElementById('savedBudgetsCount');
    if (!container) return;

    if (!window.currentUser) {
        countBadge.innerText = '0';
        container.innerHTML = `
            <div class="d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-2">
                <span class="text-muted">Sign in to save your monthly budget plans to MySQL and view them anytime.</span>
                <div>
                    <a href="login.html?next=budget-planner.html" class="btn btn-sm btn-primary me-2">Sign In</a>
                    <a href="register.html?next=budget-planner.html" class="btn btn-sm btn-outline-success">Create Account</a>
                </div>
            </div>`;
        return;
    }

    try {
        const plans = await window.apiFetch('/api/budget/plans', { method: 'GET' });
        savedBudgetsCache = plans;
        countBadge.innerText = String(plans.length);

        if (plans.length === 0) {
            container.innerHTML = '<p class="text-muted mb-0">No saved budget plans yet. Fill out the form above and click <strong>Save Budget Plan</strong>.</p>';
            return;
        }

        const rows = plans.map(plan => {
            const fmt = (val) => window.formatCurrencyWithCode(val, plan.currency);
            const badgeClass = plan.status === 'SURPLUS' ? 'bg-success' : (plan.status === 'BALANCED' ? 'bg-warning text-dark' : 'bg-danger');
            const created = plan.createdAt ? new Date(plan.createdAt).toLocaleDateString() : '';
            return `
                <tr>
                    <td class="fw-semibold">${window.escapeHtml(plan.planName)}</td>
                    <td>${fmt(plan.income)}</td>
                    <td>${fmt(plan.totalExpenses)}</td>
                    <td class="fw-bold">${fmt(plan.remainingSavings)}</td>
                    <td><span class="badge ${badgeClass}">${window.escapeHtml(plan.status)}</span></td>
                    <td class="text-muted small">${window.escapeHtml(created)}</td>
                    <td class="text-end">
                        <button class="btn btn-sm btn-outline-primary me-1" onclick="loadBudgetIntoForm(${plan.id})">Load</button>
                        <button class="btn btn-sm btn-outline-danger" onclick="deleteBudgetPlan(${plan.id})">Delete</button>
                    </td>
                </tr>`;
        }).join('');

        container.innerHTML = `
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0">
                    <thead class="table-light">
                        <tr>
                            <th>Plan</th>
                            <th>Income</th>
                            <th>Expenses</th>
                            <th>Savings</th>
                            <th>Status</th>
                            <th>Saved</th>
                            <th class="text-end">Actions</th>
                        </tr>
                    </thead>
                    <tbody>${rows}</tbody>
                </table>
            </div>`;
    } catch (err) {
        container.innerHTML = `<div class="alert alert-danger mb-0">${window.escapeHtml(err.message)}</div>`;
    }
}

window.addEventListener('authStateLoaded', () => {
    loadSavedBudgets();
});

window.addEventListener('currencyChange', () => {
    if (document.getElementById('budgetResults').style.display === 'block' && lastBudgetResult) {
        lastBudgetResult.currency = window.getSelectedCurrency();
        renderBudgetSummary(lastBudgetResult);
    }
});
