// auth.js - Login & Registration Form Handlers

function getRedirectTarget() {
    const params = new URLSearchParams(window.location.search);
    const next = params.get('next');
    if (next && /^[a-zA-Z0-9\-]+\.html$/.test(next)) {
        return next;
    }
    return 'budget-planner.html';
}

function showAuthError(alertEl, message) {
    alertEl.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-2"></i>${window.escapeHtml(message)}`;
    alertEl.style.display = 'block';
}

document.addEventListener('DOMContentLoaded', () => {
    const loginForm = document.getElementById('loginForm');
    if (loginForm) {
        loginForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const emailInput = document.getElementById('loginEmail');
            const passwordInput = document.getElementById('loginPassword');
            const errorAlert = document.getElementById('loginError');
            const submitBtn = document.getElementById('loginSubmitBtn');

            errorAlert.style.display = 'none';
            [emailInput, passwordInput].forEach(el => el.classList.remove('is-invalid'));

            const email = emailInput.value.trim();
            const password = passwordInput.value;

            if (!email || !password) {
                if (!email) emailInput.classList.add('is-invalid');
                if (!password) passwordInput.classList.add('is-invalid');
                showAuthError(errorAlert, 'Please enter both your email and password.');
                return;
            }

            submitBtn.disabled = true;
            try {
                await window.apiFetch('/api/auth/login', {
                    method: 'POST',
                    body: JSON.stringify({ email, password })
                });
                window.location.href = getRedirectTarget();
            } catch (err) {
                showAuthError(errorAlert, err.message);
            } finally {
                submitBtn.disabled = false;
            }
        });
    }

    const registerForm = document.getElementById('registerForm');
    if (registerForm) {
        registerForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const fullNameInput = document.getElementById('regName');
            const emailInput = document.getElementById('regEmail');
            const passwordInput = document.getElementById('regPassword');
            const currencyInput = document.getElementById('regCurrency');
            const errorAlert = document.getElementById('registerError');
            const submitBtn = document.getElementById('registerSubmitBtn');

            errorAlert.style.display = 'none';
            [fullNameInput, emailInput, passwordInput].forEach(el => el.classList.remove('is-invalid'));

            const fullName = fullNameInput.value.trim();
            const email = emailInput.value.trim();
            const password = passwordInput.value;
            const preferredCurrency = currencyInput ? currencyInput.value : 'USD';

            let invalid = false;
            if (fullName.length < 2) { fullNameInput.classList.add('is-invalid'); invalid = true; }
            if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) { emailInput.classList.add('is-invalid'); invalid = true; }
            if (password.length < 6) { passwordInput.classList.add('is-invalid'); invalid = true; }

            if (invalid) {
                showAuthError(errorAlert, 'Please fix the highlighted fields before continuing.');
                return;
            }

            submitBtn.disabled = true;
            try {
                await window.apiFetch('/api/auth/register', {
                    method: 'POST',
                    body: JSON.stringify({ fullName, email, password, preferredCurrency })
                });
                window.location.href = getRedirectTarget();
            } catch (err) {
                if (err.fieldErrors) {
                    if (err.fieldErrors.fullName) fullNameInput.classList.add('is-invalid');
                    if (err.fieldErrors.email) emailInput.classList.add('is-invalid');
                    if (err.fieldErrors.password) passwordInput.classList.add('is-invalid');
                }
                showAuthError(errorAlert, err.message);
            } finally {
                submitBtn.disabled = false;
            }
        });
    }
});
