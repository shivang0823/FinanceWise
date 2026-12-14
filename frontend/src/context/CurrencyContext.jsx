import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { apiFetch } from '../api/apiClient';
import { useAuth } from './AuthContext';

const CURRENCY_CONFIG = {
  USD: { locale: 'en-US', currency: 'USD', label: 'USD ($)' },
  EUR: { locale: 'de-DE', currency: 'EUR', label: 'EUR (€)' },
  GBP: { locale: 'en-GB', currency: 'GBP', label: 'GBP (£)' },
  INR: { locale: 'en-IN', currency: 'INR', label: 'INR (₹)' }
};

const CurrencyContext = createContext(null);

export function CurrencyProvider({ children }) {
  const { user, updateLocalCurrency } = useAuth();
  const [currency, setCurrency] = useState(() => {
    const saved = localStorage.getItem('selectedCurrency');
    return saved && CURRENCY_CONFIG[saved] ? saved : 'USD';
  });

  // Sync currency with authenticated user profile when session loads/changes
  useEffect(() => {
    if (user?.preferredCurrency && CURRENCY_CONFIG[user.preferredCurrency]) {
      setCurrency(user.preferredCurrency);
      localStorage.setItem('selectedCurrency', user.preferredCurrency);
    }
  }, [user?.preferredCurrency]);

  const changeCurrency = useCallback(
    async (newCurrency) => {
      if (!CURRENCY_CONFIG[newCurrency]) return;
      setCurrency(newCurrency);
      localStorage.setItem('selectedCurrency', newCurrency);

      if (user && user.authenticated) {
        try {
          await apiFetch('/api/auth/currency', {
            method: 'PATCH',
            body: JSON.stringify({ currency: newCurrency })
          });
          updateLocalCurrency(newCurrency);
        } catch {
          // Retain local selection if server sync fails
        }
      }
    },
    [user, updateLocalCurrency]
  );

  const formatCurrency = useCallback(
    (amount, currencyCode) => {
      const code = currencyCode && CURRENCY_CONFIG[currencyCode] ? currencyCode : currency;
      const config = CURRENCY_CONFIG[code] || CURRENCY_CONFIG.USD;
      const numeric = Number(amount ?? 0);
      return new Intl.NumberFormat(config.locale, {
        style: 'currency',
        currency: config.currency
      }).format(Number.isNaN(numeric) ? 0 : numeric);
    },
    [currency]
  );

  return (
    <CurrencyContext.Provider
      value={{
        currency,
        currencies: CURRENCY_CONFIG,
        changeCurrency,
        formatCurrency
      }}
    >
      {children}
    </CurrencyContext.Provider>
  );
}

export function useCurrency() {
  const context = useContext(CurrencyContext);
  if (!context) {
    throw new Error('useCurrency must be used within a CurrencyProvider');
  }
  return context;
}
