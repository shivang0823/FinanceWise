import { Link } from 'react-router-dom';
import ContactForm from '../components/ContactForm';
import { useAuth } from '../context/AuthContext';

export default function Home() {
  const { isAuthenticated } = useAuth();

  return (
    <>
      {/* Hero Section */}
      <section className="hero-section" id="home">
        <div className="container">
          <h1>Your Personal Finance Guide</h1>
          <p>
            Plan your budget, set savings goals, and use our simple calculators
            <br />
            to take control of your financial future.
          </p>
          <div className="d-flex flex-wrap justify-content-center gap-2">
            {isAuthenticated && (
              <Link to="/dashboard" className="btn btn-success btn-lg">
                <i className="bi bi-speedometer2 me-2" />
                Open Dashboard
              </Link>
            )}
            <Link to="/budget-planner" className="btn btn-light btn-lg">
              Start Budget Planner
            </Link>
            <Link to="/calculators" className="btn btn-outline-light btn-lg">
              Try Calculators
            </Link>
          </div>
        </div>
      </section>

      {/* About Section */}
      <section className="about-section" id="about">
        <div className="container">
          <div className="row align-items-center">
            <div className="col-md-12">
              <h2 className="fw-bold text-primary mb-3">About FinanceWise</h2>
              <p>
                FinanceWise is a personal finance portal built with Java 21, Spring Boot, MySQL, and
                React. It brings together everyday money management tools in one clean, responsive
                experience.
              </p>
              <p>
                The goal is to help you understand basic money management through interactive tools
                like budget planners, savings goal trackers, and financial calculators — all backed
                by persistent user accounts.
              </p>

              <ul className="list-group list-group-flush mt-3">
                <li className="list-group-item">
                  <i className="bi bi-check-circle-fill text-success me-2" />
                  Plan and update monthly budgets
                </li>
                <li className="list-group-item">
                  <i className="bi bi-check-circle-fill text-success me-2" />
                  Set savings goals and log incremental deposits
                </li>
                <li className="list-group-item">
                  <i className="bi bi-check-circle-fill text-success me-2" />
                  Calculate EMI, simple &amp; compound interest, and 50-30-20 splits
                </li>
                <li className="list-group-item">
                  <i className="bi bi-check-circle-fill text-success me-2" />
                  Track your overall financial summary on your personal dashboard
                </li>
              </ul>
            </div>
          </div>
        </div>
      </section>

      {/* Features Section */}
      <section className="section-muted" id="features">
        <div className="container">
          <div className="section-heading">
            <h2>What We Offer</h2>
            <p>Three interactive tools to help you manage your money better.</p>
          </div>

          <div className="row g-4">
            <div className="col-md-4">
              <div className="feature-card h-100">
                <i className="bi bi-journal-check icon" />
                <h4>Budget Planner</h4>
                <p>
                  Enter your monthly income and expenses to find out how much you save each month,
                  and save or edit plans anytime.
                </p>
                <Link to="/budget-planner" className="btn btn-primary mt-3">
                  Open Budget Planner
                </Link>
              </div>
            </div>

            <div className="col-md-4">
              <div className="feature-card h-100">
                <i className="bi bi-piggy-bank icon" />
                <h4>Savings Goal Planner</h4>
                <p>
                  Set a savings target and monthly contribution, estimate your completion date, and
                  log deposits toward your target.
                </p>
                <Link to="/savings-planner" className="btn btn-success mt-3">
                  Open Savings Planner
                </Link>
              </div>
            </div>

            <div className="col-md-4">
              <div className="feature-card h-100">
                <i className="bi bi-calculator icon" />
                <h4>Financial Calculators</h4>
                <p>
                  Four useful calculators: EMI, Simple Interest, Compound Interest, and 50-30-20
                  Budget Rule with instant results.
                </p>
                <Link to="/calculators" className="btn btn-warning mt-3">
                  Open Calculators
                </Link>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Embedded Contact Form Section (No iframe) */}
      <section className="about-section" id="contact-section">
        <div className="container">
          <div className="section-heading">
            <h2>Have Questions?</h2>
            <p>
              We are happy to help. Reach out to our team for any queries about the tools or
              features.
            </p>
          </div>
          <div className="row justify-content-center">
            <div className="col-lg-8">
              <ContactForm />
            </div>
          </div>
        </div>
      </section>

      {/* Testimonials Section */}
      <section className="section-muted" id="testimonials">
        <div className="container">
          <div className="section-heading">
            <h2>What Our Users Say</h2>
            <p>Hear from people who used FinanceWise to improve their finances.</p>
          </div>

          <div className="row g-4">
            <div className="col-md-4">
              <div className="testimonial-card h-100">
                <img
                  src="https://placehold.co/80x80/0d6efd/white?text=SK"
                  alt="Profile photo of Sarah K."
                />
                <h6>Sarah K.</h6>
                <p className="designation">Marketing Executive</p>
                <p className="review">
                  &ldquo;FinanceWise helped me realize I was spending 40% of my income on wants.
                  After using the budget planner, I started saving $300 more every month!&rdquo;
                </p>
              </div>
            </div>

            <div className="col-md-4">
              <div className="testimonial-card h-100">
                <img
                  src="https://placehold.co/80x80/198754/white?text=RM"
                  alt="Profile photo of Rahul M."
                />
                <h6>Rahul M.</h6>
                <p className="designation">Software Engineer</p>
                <p className="review">
                  &ldquo;The EMI calculator saved me hours of manual math before taking my car loan.
                  Clean, simple, and accurate. Exactly what I needed.&rdquo;
                </p>
              </div>
            </div>

            <div className="col-md-4">
              <div className="testimonial-card h-100">
                <img
                  src="https://placehold.co/80x80/ffc107/white?text=PA"
                  alt="Profile photo of Priya A."
                />
                <h6>Priya A.</h6>
                <p className="designation">College Student</p>
                <p className="review">
                  &ldquo;The savings goal planner showed me I could save for a new laptop in just 8
                  months. It actually motivated me to cut unnecessary spending!&rdquo;
                </p>
              </div>
            </div>
          </div>
        </div>
      </section>
    </>
  );
}
