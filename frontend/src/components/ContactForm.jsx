import { useState } from 'react';
import { apiFetch } from '../api/apiClient';

const INITIAL_FORM = {
  name: '',
  email: '',
  phone: '',
  subject: '',
  message: ''
};

export default function ContactForm() {
  const [form, setForm] = useState(INITIAL_FORM);
  const [fieldStatus, setFieldStatus] = useState({});
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState(null);

  const handleChange = (field) => (e) => {
    setForm((prev) => ({ ...prev, [field]: e.target.value }));
    setFieldStatus((prev) => ({ ...prev, [field]: undefined }));
  };

  const validateClient = () => {
    const name = form.name.trim();
    const email = form.email.trim();
    const phone = form.phone.trim();
    const subject = form.subject.trim();
    const message = form.message.trim();

    const nextStatus = {
      name: name.length >= 3 ? 'valid' : 'invalid',
      email: /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) ? 'valid' : 'invalid',
      phone:
        phone.length === 0 || /^\+?[0-9\s\-()]{7,15}$/.test(phone) ? 'valid' : 'invalid',
      subject: subject.length >= 4 ? 'valid' : 'invalid',
      message: message.length >= 20 ? 'valid' : 'invalid'
    };

    setFieldStatus(nextStatus);
    return Object.values(nextStatus).every((status) => status === 'valid');
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setFeedback(null);

    if (!validateClient()) {
      return;
    }

    setSubmitting(true);
    try {
      await apiFetch('/api/contact', {
        method: 'POST',
        body: JSON.stringify({
          name: form.name.trim(),
          email: form.email.trim(),
          phone: form.phone.trim(),
          subject: form.subject.trim(),
          message: form.message.trim()
        })
      });

      setFeedback({
        type: 'success',
        text: 'Message sent successfully! Thank you for reaching out. We will reply to your email within 24 hours.'
      });

      setTimeout(() => {
        setForm(INITIAL_FORM);
        setFieldStatus({});
      }, 3000);
    } catch (err) {
      if (err.fieldErrors && Object.keys(err.fieldErrors).length > 0) {
        setFieldStatus((prev) => {
          const updated = { ...prev };
          Object.keys(err.fieldErrors).forEach((key) => {
            updated[key] = 'invalid';
          });
          return updated;
        });
      }
      setFeedback({
        type: err.isRateLimited || err.status === 429 ? 'warning' : 'danger',
        text: err.message
      });
    } finally {
      setSubmitting(false);
    }
  };

  const inputClass = (field) => {
    if (fieldStatus[field] === 'valid') return 'form-control is-valid';
    if (fieldStatus[field] === 'invalid') return 'form-control is-invalid';
    return 'form-control';
  };

  return (
    <div className="card shadow-sm text-start">
      <div className="card-header bg-danger text-white">
        <h5 className="mb-0">
          <i className="bi bi-send me-2" />
          Send Us a Message
        </h5>
      </div>
      <div className="card-body">
        <form onSubmit={handleSubmit} noValidate>
          <div className="mb-3">
            <label htmlFor="contactName" className="form-label fw-bold">
              Full Name *
            </label>
            <input
              type="text"
              className={inputClass('name')}
              id="contactName"
              placeholder="e.g. John Smith"
              value={form.name}
              onChange={handleChange('name')}
            />
            <div className="invalid-feedback">
              Please enter your full name (at least 3 characters).
            </div>
          </div>

          <div className="mb-3">
            <label htmlFor="contactEmail" className="form-label fw-bold">
              Email Address *
            </label>
            <input
              type="email"
              className={inputClass('email')}
              id="contactEmail"
              placeholder="e.g. john@example.com"
              value={form.email}
              onChange={handleChange('email')}
            />
            <div className="invalid-feedback">
              Please enter a valid email address (e.g. name@example.com).
            </div>
          </div>

          <div className="mb-3">
            <label htmlFor="contactPhone" className="form-label fw-bold">
              Phone Number
            </label>
            <input
              type="tel"
              className={inputClass('phone')}
              id="contactPhone"
              placeholder="e.g. +1 555-123-4567"
              value={form.phone}
              onChange={handleChange('phone')}
            />
            <div className="form-text text-muted">Optional, but helps us reach you faster.</div>
            <div className="invalid-feedback">
              Phone number must contain only digits and be 7-15 characters long.
            </div>
          </div>

          <div className="mb-3">
            <label htmlFor="contactSubject" className="form-label fw-bold">
              Subject *
            </label>
            <input
              type="text"
              className={inputClass('subject')}
              id="contactSubject"
              placeholder="e.g. Question about EMI Calculator"
              value={form.subject}
              onChange={handleChange('subject')}
            />
            <div className="invalid-feedback">
              Please enter a subject (at least 4 characters).
            </div>
          </div>

          <div className="mb-4">
            <label htmlFor="contactMessage" className="form-label fw-bold">
              Message *
            </label>
            <textarea
              className={inputClass('message')}
              id="contactMessage"
              rows="5"
              placeholder="Type your message here..."
              value={form.message}
              onChange={handleChange('message')}
            />
            <div className="invalid-feedback">
              Please enter a message (at least 20 characters).
            </div>
          </div>

          <div className="d-grid">
            <button type="submit" className="btn btn-danger btn-lg" disabled={submitting}>
              <i className="bi bi-send me-2" />
              {submitting ? 'Sending...' : 'Send Message'}
            </button>
          </div>
        </form>

        {feedback && (
          <div className={`alert alert-${feedback.type} mt-3 mb-0`}>
            <i
              className={`bi ${
                feedback.type === 'success'
                  ? 'bi-check-circle-fill'
                  : feedback.type === 'warning'
                  ? 'bi-hourglass-split'
                  : 'bi-exclamation-triangle-fill'
              } me-2`}
            />
            {feedback.text}
          </div>
        )}
      </div>
    </div>
  );
}
