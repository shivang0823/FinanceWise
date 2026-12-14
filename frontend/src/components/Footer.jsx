import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

export default function Footer() {
  const [showScrollTop, setShowScrollTop] = useState(false);

  useEffect(() => {
    const onScroll = () => setShowScrollTop(window.scrollY > 300);
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  const scrollToTop = () => {
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  return (
    <>
      <footer>
        <div className="container">
          <div className="row">
            {/* Brand Info */}
            <div className="col-md-4 mb-4">
              <h5>
                <i className="bi bi-wallet2 text-success me-1" /> FinanceWise
              </h5>
              <p>
                FinanceWise is an interactive personal finance portal. We help you take control of
                your financial future by planning monthly budgets, tracking long-term savings goals,
                and calculating loan terms with easy-to-use digital tools.
              </p>
            </div>

            {/* Quick Links */}
            <div className="col-md-4 mb-4">
              <h5>Quick Links</h5>
              <ul>
                <li>
                  <Link to="/">
                    <i className="bi bi-house me-1" /> Home
                  </Link>
                </li>
                <li>
                  <Link to="/budget-planner">
                    <i className="bi bi-journal-check me-1" /> Budget Planner
                  </Link>
                </li>
                <li>
                  <Link to="/savings-planner">
                    <i className="bi bi-piggy-bank me-1" /> Savings Planner
                  </Link>
                </li>
                <li>
                  <Link to="/calculators">
                    <i className="bi bi-calculator me-1" /> Financial Calculators
                  </Link>
                </li>
                <li>
                  <Link to="/contact">
                    <i className="bi bi-envelope me-1" /> Contact
                  </Link>
                </li>
              </ul>
            </div>

            {/* Social Media */}
            <div className="col-md-4 mb-4">
              <h5>Follow Us</h5>
              <div className="social-icons">
                <a href="https://facebook.com" target="_blank" rel="noreferrer" aria-label="Facebook">
                  <i className="bi bi-facebook" />
                </a>
                <a href="https://twitter.com" target="_blank" rel="noreferrer" aria-label="Twitter">
                  <i className="bi bi-twitter-x" />
                </a>
                <a href="https://instagram.com" target="_blank" rel="noreferrer" aria-label="Instagram">
                  <i className="bi bi-instagram" />
                </a>
                <a href="https://linkedin.com" target="_blank" rel="noreferrer" aria-label="LinkedIn">
                  <i className="bi bi-linkedin" />
                </a>
              </div>
            </div>
          </div>

          <div className="footer-bottom">
            <p className="mb-0">&copy; 2026 FinanceWise. All Rights Reserved.</p>
          </div>
        </div>
      </footer>

      {showScrollTop && (
        <button id="scrollTopBtn" type="button" title="Go to top" onClick={scrollToTop}>
          <i className="bi bi-arrow-up" />
        </button>
      )}
    </>
  );
}
