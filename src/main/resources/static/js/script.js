// script.js - Global Interactions, API Helper, and Auth State for FinanceWise

window.getSelectedCurrency = () => {
    return localStorage.getItem('selectedCurrency') || 'USD';
};

const currencyConfig = {
    USD: { locale: 'en-US', currency: 'USD' },
    EUR: { locale: 'de-DE', currency: 'EUR' },
    GBP: { locale: 'en-GB', currency: 'GBP' },
    INR: { locale: 'en-IN', currency: 'INR' }
};

window.formatCurrencyWithCode = (amount, currencyCode) => {
    const curr = currencyCode || window.getSelectedCurrency();
    const config = currencyConfig[curr] || currencyConfig.USD;
    return new Intl.NumberFormat(config.locale, { style: 'currency', currency: config.currency }).format(amount);
};

window.formatCurrencyGlobal = (amount) => {
    return window.formatCurrencyWithCode(amount, window.getSelectedCurrency());
};

/**
 * Shared JSON fetch wrapper for calling the Spring Boot REST API.
 */
window.apiFetch = async (url, options = {}) => {
    const config = {
        credentials: 'same-origin',
        headers: {
            'Content-Type': 'application/json',
            ...(options.headers || {})
        },
        ...options
    };

    const response = await fetch(url, config);
    const contentType = response.headers.get('content-type') || '';
    const data = contentType.includes('application/json') ? await response.json() : null;

    if (!response.ok) {
        const err = new Error((data && data.message) || `Request failed (${response.status})`);
        err.status = response.status;
        err.fieldErrors = (data && data.fieldErrors) || {};
        throw err;
    }
    return data;
};

window.currentUser = null;

function renderAuthNavbar(user) {
    const navList = document.querySelector('#mainNav .navbar-nav');
    if (!navList) return;

    // Remove previous dynamic auth items if re-rendering
    navList.querySelectorAll('.auth-nav-item').forEach(el => el.remove());

    const currentPage = window.location.pathname.split('/').pop() || 'index.html';

    if (user && user.authenticated) {
        const userItem = document.createElement('li');
        userItem.className = 'nav-item dropdown ms-lg-3 mt-2 mt-lg-0 auth-nav-item';
        userItem.innerHTML = `
            <a class="nav-link dropdown-toggle text-success fw-semibold" href="#" role="button" data-bs-toggle="dropdown" aria-expanded="false">
                <i class="bi bi-person-circle me-1"></i>${escapeHtml(user.fullName)}
            </a>
            <ul class="dropdown-menu dropdown-menu-end dropdown-menu-dark">
                <li><span class="dropdown-item-text small text-muted">${escapeHtml(user.email)}</span></li>
                <li><hr class="dropdown-divider"></li>
                <li><a class="dropdown-item" href="budget-planner.html"><i class="bi bi-journal-check me-2"></i>Saved Budgets</a></li>
                <li><a class="dropdown-item" href="savings-planner.html"><i class="bi bi-piggy-bank me-2"></i>Saved Goals</a></li>
                <li><hr class="dropdown-divider"></li>
                <li><button class="dropdown-item text-danger" id="navLogoutBtn" type="button"><i class="bi bi-box-arrow-right me-2"></i>Sign Out</button></li>
            </ul>
        `;
        navList.appendChild(userItem);

        const logoutBtn = document.getElementById('navLogoutBtn');
        if (logoutBtn) {
            logoutBtn.addEventListener('click', async () => {
                try {
                    await window.apiFetch('/api/auth/logout', { method: 'POST' });
                } catch (_) {
                    // Ignore errors and reload cleanly
                }
                window.location.href = 'index.html';
            });
        }
    } else {
        const loginItem = document.createElement('li');
        loginItem.className = 'nav-item ms-lg-3 mt-2 mt-lg-0 auth-nav-item';
        loginItem.innerHTML = `<a class="nav-link ${currentPage === 'login.html' ? 'active' : ''}" href="login.html"><i class="bi bi-box-arrow-in-right me-1"></i>Sign In</a>`;

        const registerItem = document.createElement('li');
        registerItem.className = 'nav-item ms-lg-1 mt-2 mt-lg-0 auth-nav-item';
        registerItem.innerHTML = `<a class="btn btn-success btn-sm mt-1 mt-lg-1 px-3" href="register.html">Register</a>`;

        navList.appendChild(loginItem);
        navList.appendChild(registerItem);
    }
}

window.escapeHtml = (value) => {
    const div = document.createElement('div');
    div.textContent = value == null ? '' : String(value);
    return div.innerHTML;
};

async function loadAuthState() {
    try {
        const profile = await window.apiFetch('/api/auth/me', { method: 'GET' });
        window.currentUser = profile && profile.authenticated ? profile : null;
        if (window.currentUser && window.currentUser.preferredCurrency) {
            localStorage.setItem('selectedCurrency', window.currentUser.preferredCurrency);
            const selector = document.getElementById('currencySelector');
            if (selector) {
                selector.value = window.currentUser.preferredCurrency;
            }
        }
        renderAuthNavbar(profile);
    } catch (_) {
        window.currentUser = null;
        renderAuthNavbar(null);
    }
    window.dispatchEvent(new CustomEvent('authStateLoaded', { detail: window.currentUser }));
    return window.currentUser;
}

document.addEventListener('DOMContentLoaded', () => {
    // Scroll to Top Button Functionality
    const scrollTopBtn = document.getElementById('scrollTopBtn');
    if (scrollTopBtn) {
        window.addEventListener('scroll', () => {
            if (window.scrollY > 300) {
                scrollTopBtn.style.display = 'block';
                scrollTopBtn.style.opacity = '1';
            } else {
                scrollTopBtn.style.opacity = '0';
                setTimeout(() => {
                    if (window.scrollY <= 300) {
                        scrollTopBtn.style.display = 'none';
                    }
                }, 300);
            }
        });

        scrollTopBtn.addEventListener('click', () => {
            window.scrollTo({ top: 0, behavior: 'smooth' });
        });
    }

    // Dynamic Navigation Highlighting
    const currentPath = window.location.pathname.split('/').pop() || 'index.html';
    document.querySelectorAll('.navbar-nav .nav-link').forEach(link => {
        const linkPath = link.getAttribute('href');
        if (linkPath === currentPath) {
            link.classList.add('active');
        } else {
            link.classList.remove('active');
        }
    });

    // Initialize Currency Selector
    const currencySelector = document.getElementById('currencySelector');
    if (currencySelector) {
        currencySelector.value = window.getSelectedCurrency();
        currencySelector.addEventListener('change', async (e) => {
            const newCurrency = e.target.value;
            localStorage.setItem('selectedCurrency', newCurrency);
            if (window.currentUser) {
                try {
                    await window.apiFetch('/api/auth/currency', {
                        method: 'PATCH',
                        body: JSON.stringify({ currency: newCurrency })
                    });
                } catch (_) {
                    // Keep local selection even if preference sync fails
                }
            }
            window.dispatchEvent(new Event('currencyChange'));
        });
    }

    window.authStatePromise = loadAuthState();
});
