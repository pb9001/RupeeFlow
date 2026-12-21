package com.rupeeflow.backend.service;

import com.rupeeflow.backend.repository.EmailOperationLockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** Shared serialization point for every password operation for an email identity. */
@Service
public class EmailOperationLockService {
    private final EmailOperationLockRepository locks;

    public EmailOperationLockService(EmailOperationLockRepository locks) {
        this.locks = locks;
    }

    /**
     * Must be called inside the caller's transaction; the row lock remains held
     * until that transaction commits or rolls back, including when no counterpart
     * account row exists yet.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockNormalizedEmail(String email) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        locks.ensure(normalized);
        if (locks.lock(normalized) == null) {
            throw new IllegalStateException("Email operation lock row could not be acquired");
        }
    }
}
