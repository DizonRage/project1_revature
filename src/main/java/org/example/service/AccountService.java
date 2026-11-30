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
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@Service
public class AccountService {

    private static final String CANCELLED = "CANCELLED";

    private final AccountRepository accountRepository;
    private final AccountOwnerRepository ownerRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public AccountService(AccountRepository accountRepository,
                          AccountOwnerRepository ownerRepository,
                          TransactionRepository transactionRepository,
                          UserRepository userRepository) {
        this.accountRepository = accountRepository;
        this.ownerRepository = ownerRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Account deposit(Integer accountId, BigDecimal amount, Integer userId, String role) {
        requirePositive(amount);
        Account account = findAccount(accountId);
        requireOwnerOrAdmin(accountId, userId, role);
        requireNotCancelled(account);
        account.setBalance(account.getBalance().add(amount));
        Account saved = accountRepository.save(account);
        recordTransaction(accountId, "DEPOSIT", amount);
        return saved;
    }

    @Transactional
    public Account withdraw(Integer accountId, BigDecimal amount, Integer userId, String role) {
        requirePositive(amount);
        Account account = findAccount(accountId);
        requireOwnerOrAdmin(accountId, userId, role);
        requireNotCancelled(account);
        requireSufficientFunds(account, amount);
        account.setBalance(account.getBalance().subtract(amount));
        Account saved = accountRepository.save(account);
        recordTransaction(accountId, "WITHDRAWAL", amount);
        return saved;
    }

    /** Only the source account has to belong to the caller. */
    @Transactional
    public Account transfer(Integer fromId, Integer toId, BigDecimal amount, Integer userId, String role) {
        if (fromId.equals(toId)) {
            throw new InvalidTransferException("Cannot transfer to the same account");
        }
        requirePositive(amount);
        Account from = findAccount(fromId);
        requireOwnerOrAdmin(fromId, userId, role);
        Account to = findAccount(toId);
        requireNotCancelled(from);
        requireNotCancelled(to);
        requireSufficientFunds(from, amount);
        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));
        Account savedFrom = accountRepository.save(from);
        accountRepository.save(to);
        recordTransaction(fromId, "TRANSFER_OUT", amount);
        recordTransaction(toId, "TRANSFER_IN", amount);
        return savedFrom;
    }

    // Return the account to an owner (account_owners) or ADMIN; AccountNotFoundException, ForbiddenException. @Transactional: no.
    public Account getAccount(Integer accountId, Integer userId, String role) {
        Account account = findAccount(accountId);
        requireOwnerOrAdmin(accountId, userId, role);
        return account;
    }

    // Owner or ADMIN adds the named user to an open account; AccountNotFoundException, ForbiddenException, AccountClosedException, UserNotFoundException, AlreadyOwnerException. @Transactional: yes.
    @Transactional
    public AccountOwner addOwner(Integer accountId, String username, Integer userId, String role) {
        Account account = findAccount(accountId);
        requireOwnerOrAdmin(accountId, userId, role);
        requireNotCancelled(account);
        User newOwner = userRepository.findByUsername(username)
                .orElseThrow(() -> new UserNotFoundException("User " + username + " not found"));
        if (ownerRepository.existsByAccountIdAndUserId(accountId, newOwner.getId())) {
            throw new AlreadyOwnerException("User " + username + " already owns account " + accountId);
        }
        return ownerRepository.save(new AccountOwner(accountId, newOwner.getId()));
    }

    // Return every account userId owns via account_owners, including cancelled ones; no exceptions. @Transactional: no.
    public List<Account> getAccountsForUser(Integer userId) {
        List<Integer> accountIds = ownerRepository.findByUserId(userId).stream()
                .map(AccountOwner::getAccountId)
                .toList();
        return accountRepository.findAllById(accountIds).stream()
                .sorted(Comparator.comparing(Account::getAccountId))
                .toList();
    }

    // Admin listing: all accounts when status is null or blank, otherwise only that status; no exceptions. @Transactional: no.
    public List<Account> getAccounts(String status) {
        if (status == null || status.isBlank()) {
            return accountRepository.findAll(Sort.by("accountId"));
        }
        return accountRepository.findByStatus(status);
    }

    // Soft delete: set status to CANCELLED and never delete the row; AccountNotFoundException, AccountClosedException if already cancelled. @Transactional: yes.
    @Transactional
    public Account updateAccountStatus(Integer accountId, String status) {
        Account account = findAccount(accountId);
        requireNotCancelled(account);
        // The request DTO only admits CANCELLED, so there is no other transition.
        account.setStatus(CANCELLED);
        return accountRepository.save(account);
    }

    private void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidAmountException("amount must be greater than 0");
        }
    }

    private Account findAccount(Integer accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account " + accountId + " not found"));
    }

    private void requireOwnerOrAdmin(Integer accountId, Integer userId, String role) {
        if (!"ADMIN".equals(role) && !ownerRepository.existsByAccountIdAndUserId(accountId, userId)) {
            throw new ForbiddenException("You do not own account " + accountId);
        }
    }

    private void requireNotCancelled(Account account) {
        if (CANCELLED.equals(account.getStatus())) {
            throw new AccountClosedException("Account " + account.getAccountId() + " is closed");
        }
    }

    private void requireSufficientFunds(Account account, BigDecimal amount) {
        if (account.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient funds in account " + account.getAccountId());
        }
    }

    private void recordTransaction(Integer accountId, String type, BigDecimal amount) {
        transactionRepository.save(new Transaction(accountId, type, amount));
    }
}
