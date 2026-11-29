package org.example.service;

import org.example.entity.Transaction;
import org.example.exception.AccountNotFoundException;
import org.example.exception.ForbiddenException;
import org.example.repository.AccountOwnerRepository;
import org.example.repository.AccountRepository;
import org.example.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    private static final Integer USER_ID = 7;

    @Mock
    TransactionRepository transactionRepository;

    @Mock
    AccountRepository accountRepository;

    @Mock
    AccountOwnerRepository ownerRepository;

    @InjectMocks
    TransactionService transactionService;

    @Test
    void ownerGetsTransactionsNewestFirst() {
        when(accountRepository.existsById(3)).thenReturn(true);
        when(ownerRepository.existsByAccountIdAndUserId(3, USER_ID)).thenReturn(true);
        List<Transaction> history = history();

        assertSame(history, transactionService.getTransactionsForAccount(3, USER_ID, "CUSTOMER"));
    }

    @Test
    void adminGetsTransactionsWithoutOwningAccount() {
        when(accountRepository.existsById(3)).thenReturn(true);
        List<Transaction> history = history();

        assertSame(history, transactionService.getTransactionsForAccount(3, USER_ID, "ADMIN"));
        verifyNoInteractions(ownerRepository);
    }

    @Test
    void rejectsMissingAccount() {
        assertThrows(AccountNotFoundException.class,
                () -> transactionService.getTransactionsForAccount(3, USER_ID, "CUSTOMER"));

        verifyNoInteractions(transactionRepository);
    }

    @Test
    void rejectsNonOwner() {
        when(accountRepository.existsById(3)).thenReturn(true);

        assertThrows(ForbiddenException.class,
                () -> transactionService.getTransactionsForAccount(3, USER_ID, "CUSTOMER"));

        verifyNoInteractions(transactionRepository);
    }

    private List<Transaction> history() {
        List<Transaction> history = List.of(new Transaction(11, 3, "DEPOSIT", new BigDecimal("25.50")));
        when(transactionRepository.findByAccountIdOrderByCreatedAtDesc(3)).thenReturn(history);
        return history;
    }
}
