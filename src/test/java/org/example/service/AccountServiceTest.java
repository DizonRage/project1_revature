package org.example.service;

import org.example.entity.Account;
import org.example.entity.AccountOwner;
import org.example.entity.Transaction;
import org.example.entity.User;
import org.example.exception.AccountClosedException;
import org.example.exception.AccountNotFoundException;
import org.example.exception.AlreadyOwnerException;
import org.example.exception.ForbiddenException;
import org.example.exception.InsufficientFundsException;
import org.example.exception.InvalidAmountException;
import org.example.exception.InvalidTransferException;
import org.example.exception.UserNotFoundException;
import org.example.repository.AccountOwnerRepository;
import org.example.repository.AccountRepository;
import org.example.repository.TransactionRepository;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    private static final Integer USER_ID = 7;
    private static final String ROLE = "CUSTOMER";

    @Mock
    AccountRepository accountRepository;

    @Mock
    AccountOwnerRepository ownerRepository;

    @Mock
    TransactionRepository transactionRepository;

    @Mock
    UserRepository userRepository;

    @InjectMocks
    AccountService accountService;

    // deposit

    @Test
    void depositAddsAmountSavesAndRecordsTransaction() {
        Account account = stored(1, "100.00", "OPEN");
        owns(1);
        when(accountRepository.save(account)).thenReturn(account);

        Account result = accountService.deposit(1, money("25.50"), USER_ID, ROLE);

        assertSame(account, result);
        assertMoney("125.50", result.getBalance());
        verify(accountRepository).save(account);
        assertRecorded(new Transaction(1, "DEPOSIT", money("25.50")));
    }

    @Test
    void depositAllowsAdminWhoIsNotAnOwner() {
        Account account = stored(1, "100.00", "OPEN");
        when(accountRepository.save(account)).thenReturn(account);

        assertMoney("110.00", accountService.deposit(1, money("10"), USER_ID, "ADMIN").getBalance());

        verifyNoInteractions(ownerRepository);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0", "-5.00"})
    void depositRejectsInvalidAmount(String amount) {
        BigDecimal value = amount == null ? null : money(amount);

        assertThrows(InvalidAmountException.class, () -> accountService.deposit(1, value, USER_ID, ROLE));

        verifyNothingSaved();
    }

    @Test
    void depositRejectsMissingAccount() {
        missing(1);

        assertThrows(AccountNotFoundException.class, () -> accountService.deposit(1, money("10"), USER_ID, ROLE));

        verifyNothingSaved();
    }

    @Test
    void depositRejectsNonOwner() {
        Account account = stored(1, "100.00", "OPEN");

        assertThrows(ForbiddenException.class, () -> accountService.deposit(1, money("10"), USER_ID, ROLE));

        assertMoney("100.00", account.getBalance());
        verifyNothingSaved();
    }

    @Test
    void depositRejectsCancelledAccount() {
        Account account = stored(1, "100.00", "CANCELLED");
        owns(1);

        assertThrows(AccountClosedException.class, () -> accountService.deposit(1, money("10"), USER_ID, ROLE));

        assertMoney("100.00", account.getBalance());
        verifyNothingSaved();
    }

    // withdraw

    @Test
    void withdrawSubtractsAmountSavesAndRecordsTransaction() {
        Account account = stored(1, "100.00", "OPEN");
        owns(1);
        when(accountRepository.save(account)).thenReturn(account);

        Account result = accountService.withdraw(1, money("40.25"), USER_ID, ROLE);

        assertSame(account, result);
        assertMoney("59.75", result.getBalance());
        verify(accountRepository).save(account);
        assertRecorded(new Transaction(1, "WITHDRAWAL", money("40.25")));
    }

    @Test
    void withdrawAllowsEntireBalance() {
        Account account = stored(1, "100.00", "OPEN");
        owns(1);
        when(accountRepository.save(account)).thenReturn(account);

        assertMoney("0", accountService.withdraw(1, money("100"), USER_ID, ROLE).getBalance());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0", "-5.00"})
    void withdrawRejectsInvalidAmount(String amount) {
        BigDecimal value = amount == null ? null : money(amount);

        assertThrows(InvalidAmountException.class, () -> accountService.withdraw(1, value, USER_ID, ROLE));

        verifyNothingSaved();
    }

    @Test
    void withdrawRejectsMissingAccount() {
        missing(1);

        assertThrows(AccountNotFoundException.class, () -> accountService.withdraw(1, money("10"), USER_ID, ROLE));

        verifyNothingSaved();
    }

    @Test
    void withdrawRejectsNonOwner() {
        Account account = stored(1, "100.00", "OPEN");

        assertThrows(ForbiddenException.class, () -> accountService.withdraw(1, money("10"), USER_ID, ROLE));

        assertMoney("100.00", account.getBalance());
        verifyNothingSaved();
    }

    @Test
    void withdrawRejectsCancelledAccount() {
        stored(1, "100.00", "CANCELLED");
        owns(1);

        assertThrows(AccountClosedException.class, () -> accountService.withdraw(1, money("10"), USER_ID, ROLE));

        verifyNothingSaved();
    }

    @Test
    void withdrawRejectsInsufficientFunds() {
        Account account = stored(1, "100.00", "OPEN");
        owns(1);

        assertThrows(InsufficientFundsException.class, () -> accountService.withdraw(1, money("100.01"), USER_ID, ROLE));

        assertMoney("100.00", account.getBalance());
        verifyNothingSaved();
    }

    // transfer

    @Test
    void transferMovesFundsRecordsBothSidesAndReturnsSourceAccount() {
        Account from = stored(1, "100.00", "OPEN");
        Account to = stored(2, "50.00", "OPEN");
        owns(1);
        when(accountRepository.save(from)).thenReturn(from);
        when(accountRepository.save(to)).thenReturn(to);

        Account result = accountService.transfer(1, 2, money("30.00"), USER_ID, ROLE);

        assertSame(from, result);
        assertMoney("70.00", from.getBalance());
        assertMoney("80.00", to.getBalance());
        verify(accountRepository).save(from);
        verify(accountRepository).save(to);
        // Only the source account's ownership is checked.
        verify(ownerRepository, never()).existsByAccountIdAndUserId(2, USER_ID);
        assertRecorded(
                new Transaction(1, "TRANSFER_OUT", money("30.00")),
                new Transaction(2, "TRANSFER_IN", money("30.00")));
    }

    @Test
    void transferRejectsSameAccount() {
        // Distinct Integer objects outside the cache, so this fails if ids are compared with ==.
        Integer fromId = Integer.valueOf(1000);
        Integer toId = Integer.parseInt("1000");

        assertThrows(InvalidTransferException.class,
                () -> accountService.transfer(fromId, toId, money("10"), USER_ID, ROLE));

        verifyNothingSaved();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0", "-5.00"})
    void transferRejectsInvalidAmount(String amount) {
        BigDecimal value = amount == null ? null : money(amount);

        assertThrows(InvalidAmountException.class, () -> accountService.transfer(1, 2, value, USER_ID, ROLE));

        verifyNothingSaved();
    }

    @Test
    void transferRejectsMissingSourceAccount() {
        missing(1);

        assertThrows(AccountNotFoundException.class,
                () -> accountService.transfer(1, 2, money("10"), USER_ID, ROLE));

        verifyNothingSaved();
    }

    @Test
    void transferRejectsNonOwnerOfSourceAccount() {
        Account from = stored(1, "100.00", "OPEN");

        assertThrows(ForbiddenException.class,
                () -> accountService.transfer(1, 2, money("10"), USER_ID, ROLE));

        assertMoney("100.00", from.getBalance());
        verifyNothingSaved();
    }

    @Test
    void transferRejectsMissingDestinationAccount() {
        stored(1, "100.00", "OPEN");
        owns(1);
        missing(2);

        assertThrows(AccountNotFoundException.class,
                () -> accountService.transfer(1, 2, money("10"), USER_ID, ROLE));

        verifyNothingSaved();
    }

    @Test
    void transferRejectsCancelledSourceAccount() {
        stored(1, "100.00", "CANCELLED");
        owns(1);
        stored(2, "50.00", "OPEN");

        assertThrows(AccountClosedException.class,
                () -> accountService.transfer(1, 2, money("10"), USER_ID, ROLE));

        verifyNothingSaved();
    }

    @Test
    void transferRejectsCancelledDestinationAccount() {
        stored(1, "100.00", "OPEN");
        owns(1);
        stored(2, "50.00", "CANCELLED");

        assertThrows(AccountClosedException.class,
                () -> accountService.transfer(1, 2, money("10"), USER_ID, ROLE));

        verifyNothingSaved();
    }

    @Test
    void transferRejectsInsufficientFunds() {
        Account from = stored(1, "100.00", "OPEN");
        owns(1);
        Account to = stored(2, "50.00", "OPEN");

        assertThrows(InsufficientFundsException.class,
                () -> accountService.transfer(1, 2, money("100.01"), USER_ID, ROLE));

        assertMoney("100.00", from.getBalance());
        assertMoney("50.00", to.getBalance());
        verifyNothingSaved();
    }

    // getAccount

    @Test
    void getAccountReturnsOwnedAccount() {
        Account account = stored(1, "100.00", "OPEN");
        owns(1);

        assertSame(account, accountService.getAccount(1, USER_ID, ROLE));
    }

    @Test
    void getAccountAllowsAdmin() {
        Account account = stored(1, "100.00", "OPEN");

        assertSame(account, accountService.getAccount(1, USER_ID, "ADMIN"));
    }

    @Test
    void getAccountRejectsMissingAccount() {
        missing(1);

        assertThrows(AccountNotFoundException.class, () -> accountService.getAccount(1, USER_ID, ROLE));
    }

    @Test
    void getAccountRejectsNonOwner() {
        stored(1, "100.00", "OPEN");

        assertThrows(ForbiddenException.class, () -> accountService.getAccount(1, USER_ID, ROLE));
    }

    // addOwner

    @Test
    void addOwnerSavesOwnerRow() {
        stored(1, "100.00", "OPEN");
        owns(1);
        userExists("pat", 12);
        when(ownerRepository.save(any(AccountOwner.class))).thenAnswer(call -> call.getArgument(0));

        AccountOwner owner = accountService.addOwner(1, "pat", USER_ID, ROLE);

        assertEquals(1, owner.getAccountId());
        assertEquals(12, owner.getUserId());
    }

    @Test
    void addOwnerAllowsAdmin() {
        stored(1, "100.00", "OPEN");
        userExists("pat", 12);
        when(ownerRepository.save(any(AccountOwner.class))).thenAnswer(call -> call.getArgument(0));

        assertEquals(12, accountService.addOwner(1, "pat", USER_ID, "ADMIN").getUserId());
    }

    @Test
    void addOwnerRejectsMissingAccount() {
        missing(1);

        assertThrows(AccountNotFoundException.class, () -> accountService.addOwner(1, "pat", USER_ID, ROLE));

        verify(ownerRepository, never()).save(any());
    }

    @Test
    void addOwnerRejectsNonOwner() {
        stored(1, "100.00", "OPEN");

        assertThrows(ForbiddenException.class, () -> accountService.addOwner(1, "pat", USER_ID, ROLE));

        verifyNoInteractions(userRepository);
        verify(ownerRepository, never()).save(any());
    }

    @Test
    void addOwnerRejectsCancelledAccount() {
        stored(1, "100.00", "CANCELLED");
        owns(1);

        assertThrows(AccountClosedException.class, () -> accountService.addOwner(1, "pat", USER_ID, ROLE));

        verify(ownerRepository, never()).save(any());
    }

    @Test
    void addOwnerRejectsUnknownUser() {
        stored(1, "100.00", "OPEN");
        owns(1);
        when(userRepository.findByUsername("pat")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> accountService.addOwner(1, "pat", USER_ID, ROLE));

        verify(ownerRepository, never()).save(any());
    }

    @Test
    void addOwnerRejectsExistingOwner() {
        stored(1, "100.00", "OPEN");
        owns(1);
        userExists("pat", 12);
        when(ownerRepository.existsByAccountIdAndUserId(1, 12)).thenReturn(true);

        assertThrows(AlreadyOwnerException.class, () -> accountService.addOwner(1, "pat", USER_ID, ROLE));

        verify(ownerRepository, never()).save(any());
    }

    // listings

    @Test
    void getAccountsForUserReturnsOwnedAccountsOrderedById() {
        Account first = account(1, "10.00");
        Account second = account(2, "20.00");
        second.setStatus("CANCELLED");
        when(ownerRepository.findByUserId(USER_ID))
                .thenReturn(List.of(new AccountOwner(2, USER_ID), new AccountOwner(1, USER_ID)));
        when(accountRepository.findAllById(List.of(2, 1))).thenReturn(List.of(second, first));

        assertEquals(List.of(first, second), accountService.getAccountsForUser(USER_ID));
    }

    @Test
    void getAccountsForUserWithNoAccountsIsEmpty() {
        when(ownerRepository.findByUserId(USER_ID)).thenReturn(List.of());
        when(accountRepository.findAllById(List.of())).thenReturn(List.of());

        assertEquals(List.of(), accountService.getAccountsForUser(USER_ID));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void getAccountsWithoutStatusReturnsAll(String status) {
        List<Account> all = List.of(account(1, "10.00"));
        when(accountRepository.findAll(Sort.by("accountId"))).thenReturn(all);

        assertSame(all, accountService.getAccounts(status));
    }

    @Test
    void getAccountsFiltersByStatus() {
        List<Account> open = List.of(account(1, "10.00"));
        when(accountRepository.findByStatus("OPEN")).thenReturn(open);

        assertSame(open, accountService.getAccounts("OPEN"));
    }

    // updateAccountStatus

    @Test
    void updateAccountStatusCancelsWithoutDeleting() {
        Account account = stored(1, "100.00", "OPEN");
        when(accountRepository.save(account)).thenReturn(account);

        assertEquals("CANCELLED", accountService.updateAccountStatus(1, "CANCELLED").getStatus());

        verify(accountRepository, never()).delete(any());
        verify(accountRepository, never()).deleteById(any());
    }

    @Test
    void updateAccountStatusRejectsMissingAccount() {
        missing(1);

        assertThrows(AccountNotFoundException.class, () -> accountService.updateAccountStatus(1, "CANCELLED"));

        verifyNothingSaved();
    }

    @Test
    void updateAccountStatusRejectsAlreadyCancelledAccount() {
        stored(1, "100.00", "CANCELLED");

        assertThrows(AccountClosedException.class, () -> accountService.updateAccountStatus(1, "CANCELLED"));

        verifyNothingSaved();
    }

    private static Account account(int id, String balance) {
        return new Account(id, 1, "ACC-" + id, "CHECKING", money(balance));
    }

    private Account stored(int id, String balance, String status) {
        Account account = account(id, balance);
        account.setStatus(status);
        when(accountRepository.findById(id)).thenReturn(Optional.of(account));
        return account;
    }

    private void missing(int id) {
        when(accountRepository.findById(id)).thenReturn(Optional.empty());
    }

    private void owns(int accountId) {
        when(ownerRepository.existsByAccountIdAndUserId(accountId, USER_ID)).thenReturn(true);
    }

    private void userExists(String username, int id) {
        when(userRepository.findByUsername(username))
                .thenReturn(Optional.of(new User(id, username, "hash", "P", "Q", "p@example.com", "CUSTOMER")));
    }

    private void assertRecorded(Transaction... expected) {
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository, times(expected.length)).save(captor.capture());
        for (int i = 0; i < expected.length; i++) {
            Transaction actual = captor.getAllValues().get(i);
            assertEquals(expected[i].getAccountId(), actual.getAccountId());
            assertEquals(expected[i].getTransactionType(), actual.getTransactionType());
            assertMoney(expected[i].getAmount().toPlainString(), actual.getAmount());
        }
    }

    private void verifyNothingSaved() {
        verify(accountRepository, never()).save(any());
        verifyNoInteractions(transactionRepository);
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, money(expected).compareTo(actual), "expected " + expected + " but was " + actual);
    }
}
