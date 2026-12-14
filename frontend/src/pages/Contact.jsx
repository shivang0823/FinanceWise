import { Link } from 'react-router-dom';
import ContactForm from '../components/ContactForm';

export default function Contact() {
  return (
    <>
      <section className="hero-section" style={{ backgroundColor: '#dc3545' }}>
        <div className="container">
          <h1>
            <i className="bi bi-envelope me-2" />
            Contact Us
          </h1>
          <p>
            Have a question or suggestion? Fill out the form below
            <br />
            and we will get back to you within 24 hours.
          </p>
        </div>
      </section>

      <section className="about-section">
        <div className="container">
          <div className="row g-4">
            {/* Left: Reusable Contact Form */}
            <div className="col-md-7">
              <ContactForm />
            </div>

            {/* Right: Contact Info */}
            <div className="col-md-5">
              <h4 className="fw-bold text-danger mb-4">
                <i className="bi bi-info-circle me-2" />
                Our Contact Details
              </h4>

              <div className="contact-info-box">
                <h5>Get In Touch</h5>

                <div className="contact-info-item">
                  <i className="bi bi-envelope-fill" />
                  <div>
                    <strong>Email</strong>
                    <br />
                    <span>support@financewise.com</span>
                    <br />
                    <span className="text-muted small">We reply within 24 hours</span>
                  </div>
                </div>

                <div className="contact-info-item mb-0">
                  <i className="bi bi-geo-alt-fill" />
                  <div>
                    <strong>Address</strong>
                    <br />
                    <span>123 FinanceWise Avenue,</span>
                    <br />
                    <span>Suite 400</span>
                  </div>
                </div>
              </div>

              <div className="card mt-4 border-success">
                <div className="card-body">
                  <h6 className="card-title fw-bold text-success">
                    <i className="bi bi-clock me-2" />
                    Support Hours
                  </h6>
                  <table className="table table-sm mb-0">
                    <tbody>
                      <tr>
                        <td>Monday &ndash; Friday</td>
                        <td>9:00 AM &ndash; 6:00 PM</td>
                      </tr>
                      <tr>
                        <td>Saturday</td>
                        <td>10:00 AM &ndash; 2:00 PM</td>
                      </tr>
                      <tr>
                        <td>Sunday</td>
                        <td>Closed</td>
                      </tr>
                    </tbody>
                  </table>
                </div>
              </div>

              <div className="mt-4">
                <Link to="/" className="btn btn-outline-danger">
                  <i className="bi bi-house-door-fill me-2" />
                  Back to Home
                </Link>
              </div>
            </div>
          </div>
        </div>
      </section>
    </>
  );
}
