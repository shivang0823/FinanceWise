// calculator.js - Financial Calculators Logic (backed by Spring Boot REST API)

const formatUSD = (val) => window.formatCurrencyGlobal(val);

let lastEmi = null;
let lastSi = null;
let lastCi = null;
let lastSplit = null;

function renderEmi(data) {
    lastEmi = data;
    document.getElementById('emiMonthly').innerHTML = `<strong>Monthly EMI:</strong> <span class="text-primary fw-bold">${formatUSD(data.monthlyEmi)}</span>`;
    document.getElementById('emiTotal').innerHTML = `<strong>Total Payment:</strong> ${formatUSD(data.totalPayment)}`;
    document.getElementById('emiInterest').innerHTML = `<strong>Total Interest:</strong> ${formatUSD(data.totalInterest)}`;
    document.getElementById('emiResult').style.display = 'block';
}

function renderSi(data) {
    lastSi = data;
    document.getElementById('siInterest').innerHTML = `<strong>Interest Earned:</strong> <span class="text-success fw-bold">${formatUSD(data.interestEarned)}</span>`;
    document.getElementById('siTotal').innerHTML = `<strong>Total Amount:</strong> ${formatUSD(data.totalAmount)}`;
    document.getElementById('siResult').style.display = 'block';
}

function renderCi(data) {
    lastCi = data;
    document.getElementById('ciInterest').innerHTML = `<strong>Interest Earned:</strong> <span class="text-warning fw-bold text-dark">${formatUSD(data.interestEarned)}</span>`;
    document.getElementById('ciTotal').innerHTML = `<strong>Total Amount (Accumulated):</strong> ${formatUSD(data.totalAmount)}`;
    document.getElementById('ciResult').style.display = 'block';
}

function renderBudgetSplit(data) {
    lastSplit = data;
    document.getElementById('bNeeds').innerHTML = `<strong>Needs (50%):</strong> <span class="text-primary fw-bold">${formatUSD(data.needs)}</span> (Housing, Groceries, Bills)`;
    document.getElementById('bWants').innerHTML = `<strong>Wants (30%):</strong> <span class="text-warning fw-bold text-dark">${formatUSD(data.wants)}</span> (Dining out, Hobby, Travel)`;
    document.getElementById('bSavings').innerHTML = `<strong>Savings / Debt (20%):</strong> <span class="text-success fw-bold">${formatUSD(data.savings)}</span> (Emergency fund, Investments)`;
    document.getElementById('budgetSplitResult').style.display = 'block';
    document.getElementById('budgetProgress').style.display = 'block';
}

// ========================================================
// 1. EMI Calculator
// ========================================================
async function calculateEMI() {
    const principalInput = document.getElementById('emiPrincipal');
    const rateInput = document.getElementById('emiRate');
    const yearsInput = document.getElementById('emiYears');
    const resultBox = document.getElementById('emiResult');
    const errorBox = document.getElementById('emiError');

    errorBox.style.display = 'none';
    resultBox.style.display = 'none';
    [principalInput, rateInput, yearsInput].forEach(el => el.classList.remove('is-invalid'));

    const principal = parseFloat(principalInput.value);
    const annualRate = parseFloat(rateInput.value);
    const years = parseFloat(yearsInput.value);

    let hasError = false;
    if (Number.isNaN(principal) || principal <= 0) { principalInput.classList.add('is-invalid'); hasError = true; }
    if (Number.isNaN(annualRate) || annualRate <= 0) { rateInput.classList.add('is-invalid'); hasError = true; }
    if (Number.isNaN(years) || years <= 0) { yearsInput.classList.add('is-invalid'); hasError = true; }

    if (hasError) {
        errorBox.innerText = 'Please enter valid positive numbers in all fields.';
        errorBox.style.display = 'block';
        return;
    }

    try {
        const result = await window.apiFetch('/api/calculators/emi', {
            method: 'POST',
            body: JSON.stringify({ principal, annualRate, years })
        });
        renderEmi(result);
    } catch (err) {
        errorBox.innerText = err.message;
        errorBox.style.display = 'block';
    }
}

// ========================================================
// 2. Simple Interest Calculator
// ========================================================
async function calculateSI() {
    const principalInput = document.getElementById('siPrincipal');
    const rateInput = document.getElementById('siRate');
    const timeInput = document.getElementById('siTime');
    const resultBox = document.getElementById('siResult');
    const errorBox = document.getElementById('siError');

    errorBox.style.display = 'none';
    resultBox.style.display = 'none';
    [principalInput, rateInput, timeInput].forEach(el => el.classList.remove('is-invalid'));

    const principal = parseFloat(principalInput.value);
    const annualRate = parseFloat(rateInput.value);
    const years = parseFloat(timeInput.value);

    let hasError = false;
    if (Number.isNaN(principal) || principal <= 0) { principalInput.classList.add('is-invalid'); hasError = true; }
    if (Number.isNaN(annualRate) || annualRate <= 0) { rateInput.classList.add('is-invalid'); hasError = true; }
    if (Number.isNaN(years) || years <= 0) { timeInput.classList.add('is-invalid'); hasError = true; }

    if (hasError) {
        errorBox.innerText = 'Please enter valid positive numbers in all fields.';
        errorBox.style.display = 'block';
        return;
    }

    try {
        const result = await window.apiFetch('/api/calculators/simple-interest', {
            method: 'POST',
            body: JSON.stringify({ principal, annualRate, years })
        });
        renderSi(result);
    } catch (err) {
        errorBox.innerText = err.message;
        errorBox.style.display = 'block';
    }
}

// ========================================================
// 3. Compound Interest Calculator
// ========================================================
async function calculateCI() {
    const principalInput = document.getElementById('ciPrincipal');
    const rateInput = document.getElementById('ciRate');
    const timeInput = document.getElementById('ciTime');
    const freqSelect = document.getElementById('ciFrequency');
    const resultBox = document.getElementById('ciResult');
    const errorBox = document.getElementById('ciError');

    errorBox.style.display = 'none';
    resultBox.style.display = 'none';
    [principalInput, rateInput, timeInput].forEach(el => el.classList.remove('is-invalid'));

    const principal = parseFloat(principalInput.value);
    const annualRate = parseFloat(rateInput.value);
    const years = parseFloat(timeInput.value);
    const frequency = parseInt(freqSelect.value, 10);

    let hasError = false;
    if (Number.isNaN(principal) || principal <= 0) { principalInput.classList.add('is-invalid'); hasError = true; }
    if (Number.isNaN(annualRate) || annualRate <= 0) { rateInput.classList.add('is-invalid'); hasError = true; }
    if (Number.isNaN(years) || years <= 0) { timeInput.classList.add('is-invalid'); hasError = true; }

    if (hasError) {
        errorBox.innerText = 'Please enter valid positive numbers in all fields.';
        errorBox.style.display = 'block';
        return;
    }

    try {
        const result = await window.apiFetch('/api/calculators/compound-interest', {
            method: 'POST',
            body: JSON.stringify({ principal, annualRate, years, frequency })
        });
        renderCi(result);
    } catch (err) {
        errorBox.innerText = err.message;
        errorBox.style.display = 'block';
    }
}

// ========================================================
// 4. 50-30-20 Budget Calculator
// ========================================================
async function calculateBudgetSplit() {
    const incomeInput = document.getElementById('budgetIncome');
    const resultBox = document.getElementById('budgetSplitResult');
    const progressDiv = document.getElementById('budgetProgress');
    const errorBox = document.getElementById('budgetSplitError');

    errorBox.style.display = 'none';
    resultBox.style.display = 'none';
    progressDiv.style.display = 'none';
    incomeInput.classList.remove('is-invalid');

    const income = parseFloat(incomeInput.value);
    if (Number.isNaN(income) || income <= 0) {
        incomeInput.classList.add('is-invalid');
        errorBox.innerText = 'Please enter a valid monthly net income.';
        errorBox.style.display = 'block';
        return;
    }

    try {
        const result = await window.apiFetch('/api/calculators/budget-split', {
            method: 'POST',
            body: JSON.stringify({ income })
        });
        renderBudgetSplit(result);
    } catch (err) {
        errorBox.innerText = err.message;
        errorBox.style.display = 'block';
    }
}

// Re-format visible results when currency selection changes
window.addEventListener('currencyChange', () => {
    if (document.getElementById('emiResult').style.display === 'block' && lastEmi) renderEmi(lastEmi);
    if (document.getElementById('siResult').style.display === 'block' && lastSi) renderSi(lastSi);
    if (document.getElementById('ciResult').style.display === 'block' && lastCi) renderCi(lastCi);
    if (document.getElementById('budgetSplitResult').style.display === 'block' && lastSplit) renderBudgetSplit(lastSplit);
});
