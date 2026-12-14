package com.financewise.service;

import com.financewise.dto.ContactRequest;
import com.financewise.dto.ContactResponse;
import com.financewise.entity.ContactMessage;
import com.financewise.repository.ContactMessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Validates and persists contact form inquiries in MySQL.
 */
@Service
public class ContactService {

    private final ContactMessageRepository contactMessageRepository;

    public ContactService(ContactMessageRepository contactMessageRepository) {
        this.contactMessageRepository = contactMessageRepository;
    }

    @Transactional
    public ContactResponse submitMessage(ContactRequest request) {
        ContactMessage entity = new ContactMessage();
        entity.setName(request.name().trim());
        entity.setEmail(request.email().trim());
        entity.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        entity.setSubject(request.subject().trim());
        entity.setMessage(request.message().trim());

        ContactMessage saved = contactMessageRepository.save(entity);
        return new ContactResponse(
                saved.getId(),
                "Message sent successfully! Thank you for reaching out.",
                saved.getCreatedAt()
        );
    }
}
