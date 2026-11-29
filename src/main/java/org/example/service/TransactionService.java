package org.example.service;

import org.example.entity.Transaction;
import org.example.exception.AccountNotFoundException;
import org.example.exception.ForbiddenException;
import org.example.repository.AccountOwnerRepository;
import org.example.repository.AccountRepository;
import org.example.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final AccountOwnerRepository ownerRepository;

    public TransactionService(TransactionRepository transactionRepository,
                              AccountRepository accountRepository,
                              AccountOwnerRepository ownerRepository) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.ownerRepository = ownerRepository;
    }

    // Newest first, only for an owner (account_owners) or ADMIN; AccountNotFoundException, ForbiddenException. @Transactional: no (readOnly optional).
    @Transactional(readOnly = true)
    public List<Transaction> getTransactionsForAccount(Integer accountId, Integer userId, String role) {
        if (!accountRepository.existsById(accountId)) {
            throw new AccountNotFoundException("Account " + accountId + " not found");
        }
        if (!"ADMIN".equals(role) && !ownerRepository.existsByAccountIdAndUserId(accountId, userId)) {
            throw new ForbiddenException("You do not own account " + accountId);
        }
        return transactionRepository.findByAccountIdOrderByCreatedAtDesc(accountId);
    }
}
