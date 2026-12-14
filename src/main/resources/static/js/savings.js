// savings.js - Savings Goal Planner Logic (backed by Spring Boot REST API)

let lastSavingsResult = null;
let savedGoalsCache = [];

function formatCompletionDate(isoDateStr) {
    const [year, month, day] = isoDateStr.split('-').map(Number);
    const date = new Date(year, month - 1, day);
    return date.toLocaleDateString('en-US', { year: 'numeric', month: 'long' });
}

function renderSavingsResult(data) {
    lastSavingsResult = data;
    const formatCurrency = (val) => window.formatCurrencyWithCode(val, data.currency || window.getSelectedCurrency());
    const completionDateStr = formatCompletionDate(data.estimatedCompletionDate);

    document.getElementById('displayGoalName').innerText = data.goalName;
    document.getElementById('displayGoalAmount').innerText = formatCurrency(data.goalAmount);
    document.getElementById('displayMonths').innerText = `${data.monthsRequired} Month${data.monthsRequired > 1 ? 's' : ''}`;
    document.getElementById('displayDate').innerText = completionDateStr;
    document.getElementById('displayMonthly').innerText = formatCurrency(data.monthlySaving);

    const progressPercent = Number(data.progressPercent).toFixed(1);
    const progressPercentEl = document.getElementById('progressPercent');
    const progressBar = document.getElementById('savingsProgress');

    progressPercentEl.innerText = `${progressPercent}%`;
    progressBar.style.width = `${progressPercent}%`;
    progressBar.setAttribute('aria-valuenow', progressPercent);

    const completionMessage = document.getElementById('completionMessage');
    completionMessage.innerHTML = `<i class="bi bi-info-circle-fill me-2"></i>To buy your <strong>${window.escapeHtml(data.goalName)}</strong>, you will need to save <strong>${formatCurrency(data.monthlySaving)}</strong> per month for the next <strong>${data.monthsRequired} month${data.monthsRequired > 1 ? 's' : ''}</strong>. You will reach your target around <strong>${completionDateStr}</strong>!`;

    document.getElementById('savingsResults').style.display = 'block';
}

function showSavingsError(message) {
    const savingsError = document.getElementById('savingsError');
    savingsError.className = 'alert alert-danger mt-3';
    savingsError.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-2"></i>${window.escapeHtml(message)}`;
    savingsError.style.display = 'block';
    document.getElementById('savingsResults').style.display = 'none';
}

function validateAndBuildSavingsPayload() {
    const goalNameInput = document.getElementById('goalName');
    const goalAmountInput = document.getElementById('goalAmount');
    const monthlySavingInput = document.getElementById('monthlySaving');
    const savingsError = document.getElementById('savingsError');

    savingsError.style.display = 'none';
    savingsError.innerHTML = '';
    [goalNameInput, goalAmountInput, monthlySavingInput].forEach(el => el.classList.remove('is-invalid'));

    const goalName = goalNameInput.value.trim();
    const goalAmount = parseFloat(goalAmountInput.value);
    const monthlySaving = parseFloat(monthlySavingInput.value);

    let hasErrors = false;
    if (!goalName) { goalNameInput.classList.add('is-invalid'); hasErrors = true; }
    if (Number.isNaN(goalAmount) || goalAmount <= 0) { goalAmountInput.classList.add('is-invalid'); hasErrors = true; }
    if (Number.isNaN(monthlySaving) || monthlySaving <= 0) { monthlySavingInput.classList.add('is-invalid'); hasErrors = true; }

    if (hasErrors) {
        showSavingsError('Please fill in all fields with valid positive numbers.');
        return null;
    }

    return {
        goalName,
        currency: window.getSelectedCurrency(),
        goalAmount,
        monthlySaving
    };
}

async function calculateSavings() {
    const payload = validateAndBuildSavingsPayload();
    if (!payload) return;

    try {
        const result = await window.apiFetch('/api/savings/calculate', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
        renderSavingsResult(result);
    } catch (err) {
        showSavingsError(err.message);
    }
}

async function saveSavingsGoal() {
    if (!window.currentUser) {
        window.location.href = 'login.html?next=savings-planner.html';
        return;
    }

    const payload = validateAndBuildSavingsPayload();
    if (!payload) return;

    try {
        const saved = await window.apiFetch('/api/savings/goals', {
            method: 'POST',
            body: JSON.stringify(payload)
        });
        renderSavingsResult(saved);
        await loadSavedGoals();
    } catch (err) {
        if (err.status === 401) {
            window.location.href = 'login.html?next=savings-planner.html';
            return;
        }
        showSavingsError(err.message);
    }
}

function resetSavings() {
    document.getElementById('savingsForm').reset();
    document.getElementById('goalName').classList.remove('is-invalid');
    document.getElementById('goalAmount').classList.remove('is-invalid');
    document.getElementById('monthlySaving').classList.remove('is-invalid');
    document.getElementById('savingsError').style.display = 'none';
    document.getElementById('savingsResults').style.display = 'none';
    lastSavingsResult = null;
}

function loadGoalIntoForm(goalId) {
    const goal = savedGoalsCache.find(g => g.id === goalId);
    if (!goal) return;

    document.getElementById('goalName').value = goal.goalName;
    document.getElementById('goalAmount').value = goal.goalAmount;
    document.getElementById('monthlySaving').value = goal.monthlySaving;
    document.getElementById('savingsError').style.display = 'none';
    renderSavingsResult(goal);
    window.scrollTo({ top: 0, behavior: 'smooth' });
}

async function deleteSavingsGoal(goalId) {
    try {
        await window.apiFetch(`/api/savings/goals/${goalId}`, { method: 'DELETE' });
        await loadSavedGoals();
    } catch (err) {
        showSavingsError(err.message);
    }
}

async function loadSavedGoals() {
    const container = document.getElementById('savedGoalsContainer');
    const countBadge = document.getElementById('savedGoalsCount');
    if (!container) return;

    if (!window.currentUser) {
        countBadge.innerText = '0';
        container.innerHTML = `
            <div class="d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-2">
                <span class="text-muted">Sign in to save your savings goals to MySQL and track them across sessions.</span>
                <div>
                    <a href="login.html?next=savings-planner.html" class="btn btn-sm btn-primary me-2">Sign In</a>
                    <a href="register.html?next=savings-planner.html" class="btn btn-sm btn-outline-success">Create Account</a>
                </div>
            </div>`;
        return;
    }

    try {
        const goals = await window.apiFetch('/api/savings/goals', { method: 'GET' });
        savedGoalsCache = goals;
        countBadge.innerText = String(goals.length);

        if (goals.length === 0) {
            container.innerHTML = '<p class="text-muted mb-0">No saved savings goals yet. Enter a goal above and click <strong>Save Savings Goal</strong>.</p>';
            return;
        }

        const rows = goals.map(goal => {
            const fmt = (val) => window.formatCurrencyWithCode(val, goal.currency);
            return `
                <tr>
                    <td class="fw-semibold">${window.escapeHtml(goal.goalName)}</td>
                    <td>${fmt(goal.goalAmount)}</td>
                    <td>${fmt(goal.monthlySaving)}/mo</td>
                    <td><span class="badge bg-primary">${goal.monthsRequired} mo</span></td>
                    <td>${window.escapeHtml(formatCompletionDate(goal.estimatedCompletionDate))}</td>
                    <td class="text-end">
                        <button class="btn btn-sm btn-outline-primary me-1" onclick="loadGoalIntoForm(${goal.id})">Load</button>
                        <button class="btn btn-sm btn-outline-danger" onclick="deleteSavingsGoal(${goal.id})">Delete</button>
                    </td>
                </tr>`;
        }).join('');

        container.innerHTML = `
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0">
                    <thead class="table-light">
                        <tr>
                            <th>Goal</th>
                            <th>Target</th>
                            <th>Monthly</th>
                            <th>Duration</th>
                            <th>Target Date</th>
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
    loadSavedGoals();
});

window.addEventListener('currencyChange', () => {
    if (document.getElementById('savingsResults').style.display === 'block' && lastSavingsResult) {
        lastSavingsResult.currency = window.getSelectedCurrency();
        renderSavingsResult(lastSavingsResult);
    }
});
