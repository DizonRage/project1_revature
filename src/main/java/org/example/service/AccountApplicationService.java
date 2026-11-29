package org.example.service;

import org.example.entity.Account;
import org.example.entity.AccountApplication;
import org.example.entity.AccountOwner;
import org.example.exception.ApplicationNotFoundException;
import org.example.exception.InvalidApplicationStateException;
import org.example.repository.AccountApplicationRepository;
import org.example.repository.AccountOwnerRepository;
import org.example.repository.AccountRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;

@Service
public class AccountApplicationService {

    private static final String PENDING = "PENDING";
    private static final String APPROVED = "APPROVED";
    private static final String DENIED = "DENIED";

    private final AccountApplicationRepository applicationRepository;
    private final AccountRepository accountRepository;
    private final AccountOwnerRepository ownerRepository;
    private final SecureRandom random = new SecureRandom();

    public AccountApplicationService(AccountApplicationRepository applicationRepository,
                                     AccountRepository accountRepository,
                                     AccountOwnerRepository ownerRepository) {
        this.applicationRepository = applicationRepository;
        this.accountRepository = accountRepository;
        this.ownerRepository = ownerRepository;
    }

    // Create a PENDING application with userId as applicant and no approver; no business exceptions. @Transactional: no (single insert).
    public AccountApplication submitApplication(Integer userId, String accountType) {
        return applicationRepository.save(new AccountApplication(userId, accountType));
    }

    // Return only applications whose applicant is userId; no exceptions. @Transactional: no.
    public List<AccountApplication> getApplicationsForUser(Integer userId) {
        return applicationRepository.findByApplicantId(userId);
    }

    // Admin listing: all applications when status is null or blank, otherwise only that status; no exceptions. @Transactional: no.
    public List<AccountApplication> getApplications(String status) {
        if (status == null || status.isBlank()) {
            return applicationRepository.findAll(Sort.by("applicationId"));
        }
        return applicationRepository.findByStatus(status);
    }

    // Only PENDING can become APPROVED or DENIED; record approverId; APPROVED also creates the OPEN account and its owner row. ApplicationNotFoundException, InvalidApplicationStateException. @Transactional: yes.
    @Transactional
    public AccountApplication decideApplication(Integer applicationId, String status, Integer approverId) {
        AccountApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ApplicationNotFoundException("Application " + applicationId + " not found"));
        if (!PENDING.equals(application.getStatus())) {
            throw new InvalidApplicationStateException(
                    "Application " + applicationId + " is already " + application.getStatus());
        }
        if (!APPROVED.equals(status) && !DENIED.equals(status)) {
            throw new InvalidApplicationStateException("Application status must be APPROVED or DENIED");
        }
        application.setStatus(status);
        application.setApproverId(approverId);
        AccountApplication saved = applicationRepository.save(application);
        if (APPROVED.equals(status)) {
            openAccount(saved);
        }
        return saved;
    }

    private void openAccount(AccountApplication application) {
        Account account = accountRepository.save(new Account(
                application.getApplicationId(),
                newAccountNumber(),
                application.getAccountType(),
                new BigDecimal("0.00")));
        ownerRepository.save(new AccountOwner(account.getAccountId(), application.getApplicantId()));
    }

    /** Random 10-digit number, redrawn until unused; the unique constraint backs this up. */
    private String newAccountNumber() {
        String number;
        do {
            number = String.format("%010d", random.nextLong(10_000_000_000L));
        } while (accountRepository.existsByAccountNumber(number));
        return number;
    }
}
