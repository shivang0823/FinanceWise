// validation.js - Contact Form Validation and Backend Submission Logic

async function validateContact() {
    const nameInput = document.getElementById('contactName');
    const emailInput = document.getElementById('contactEmail');
    const phoneInput = document.getElementById('contactPhone');
    const subjectInput = document.getElementById('contactSubject');
    const messageInput = document.getElementById('contactMessage');
    const successAlert = document.getElementById('contactSuccess');

    const name = nameInput.value.trim();
    const email = emailInput.value.trim();
    const phone = phoneInput.value.trim();
    const subject = subjectInput.value.trim();
    const message = messageInput.value.trim();

    let isValid = true;

    const setFieldStatus = (element, valid) => {
        if (valid) {
            element.classList.remove('is-invalid');
            element.classList.add('is-valid');
        } else {
            element.classList.remove('is-valid');
            element.classList.add('is-invalid');
            isValid = false;
        }
    };

    setFieldStatus(nameInput, name.length >= 3);
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    setFieldStatus(emailInput, emailRegex.test(email));

    if (phone.length > 0) {
        const phoneRegex = /^\+?[0-9\s\-()]{7,15}$/;
        setFieldStatus(phoneInput, phoneRegex.test(phone));
    } else {
        phoneInput.classList.remove('is-invalid');
        phoneInput.classList.add('is-valid');
    }

    setFieldStatus(subjectInput, subject.length >= 4);
    setFieldStatus(messageInput, message.length >= 20);

    if (!isValid) {
        successAlert.style.display = 'none';
        return;
    }

    try {
        await window.apiFetch('/api/contact', {
            method: 'POST',
            body: JSON.stringify({ name, email, phone, subject, message })
        });

        successAlert.className = 'alert alert-success mt-3';
        successAlert.innerHTML = `<i class="bi bi-check-circle-fill me-2"></i><strong>Message sent successfully!</strong> Thank you for reaching out. We will reply to your email within 24 hours.`;
        successAlert.style.display = 'block';
        successAlert.scrollIntoView({ behavior: 'smooth' });

        setTimeout(() => {
            document.getElementById('contactForm').reset();
            [nameInput, emailInput, phoneInput, subjectInput, messageInput].forEach(input => {
                input.classList.remove('is-valid', 'is-invalid');
            });
        }, 3000);
    } catch (err) {
        if (err.fieldErrors) {
            if (err.fieldErrors.name) setFieldStatus(nameInput, false);
            if (err.fieldErrors.email) setFieldStatus(emailInput, false);
            if (err.fieldErrors.phone) setFieldStatus(phoneInput, false);
            if (err.fieldErrors.subject) setFieldStatus(subjectInput, false);
            if (err.fieldErrors.message) setFieldStatus(messageInput, false);
        }
        successAlert.className = 'alert alert-danger mt-3';
        successAlert.innerHTML = `<i class="bi bi-exclamation-triangle-fill me-2"></i>${window.escapeHtml(err.message)}`;
        successAlert.style.display = 'block';
    }
}
