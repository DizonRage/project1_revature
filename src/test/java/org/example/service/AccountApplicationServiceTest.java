package org.example.service;

import org.example.entity.Account;
import org.example.entity.AccountApplication;
import org.example.entity.AccountOwner;
import org.example.exception.ApplicationNotFoundException;
import org.example.exception.InvalidApplicationStateException;
import org.example.repository.AccountApplicationRepository;
import org.example.repository.AccountOwnerRepository;
import org.example.repository.AccountRepository;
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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountApplicationServiceTest {

    private static final Integer APPLICANT_ID = 7;
    private static final Integer ADMIN_ID = 1;

    @Mock
    AccountApplicationRepository applicationRepository;

    @Mock
    AccountRepository accountRepository;

    @Mock
    AccountOwnerRepository ownerRepository;

    @InjectMocks
    AccountApplicationService applicationService;

    @Test
    void submitApplicationCreatesPendingApplicationWithoutApprover() {
        when(applicationRepository.save(any(AccountApplication.class))).thenAnswer(call -> call.getArgument(0));

        AccountApplication application = applicationService.submitApplication(APPLICANT_ID, "SAVINGS");

        assertEquals(APPLICANT_ID, application.getApplicantId());
        assertEquals("SAVINGS", application.getAccountType());
        assertEquals("PENDING", application.getStatus());
        assertNull(application.getApproverId());
    }

    @Test
    void getApplicationsForUserReturnsOnlyThatApplicant() {
        List<AccountApplication> own = List.of(pending());
        when(applicationRepository.findByApplicantId(APPLICANT_ID)).thenReturn(own);

        assertSame(own, applicationService.getApplicationsForUser(APPLICANT_ID));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void getApplicationsWithoutStatusReturnsAll(String status) {
        List<AccountApplication> all = List.of(pending());
        when(applicationRepository.findAll(Sort.by("applicationId"))).thenReturn(all);

        assertSame(all, applicationService.getApplications(status));
    }

    @Test
    void getApplicationsFiltersByStatus() {
        List<AccountApplication> pending = List.of(pending());
        when(applicationRepository.findByStatus("PENDING")).thenReturn(pending);

        assertSame(pending, applicationService.getApplications("PENDING"));
    }

    @Test
    void approvingOpensAccountOwnedByApplicant() {
        AccountApplication application = stored(pending());
        when(applicationRepository.save(application)).thenReturn(application);
        when(accountRepository.save(any(Account.class))).thenAnswer(call -> {
            Account account = call.getArgument(0);
            account.setAccountId(42);
            return account;
        });

        AccountApplication result = applicationService.decideApplication(5, "APPROVED", ADMIN_ID);

        assertEquals("APPROVED", result.getStatus());
        assertEquals(ADMIN_ID, result.getApproverId());

        ArgumentCaptor<Account> account = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(account.capture());
        assertEquals(5, account.getValue().getApplicationId());
        assertEquals("CHECKING", account.getValue().getAccountType());
        assertEquals("OPEN", account.getValue().getStatus());
        assertEquals(new BigDecimal("0.00"), account.getValue().getBalance());
        assertTrue(account.getValue().getAccountNumber().matches("\\d{10}"));

        ArgumentCaptor<AccountOwner> owner = ArgumentCaptor.forClass(AccountOwner.class);
        verify(ownerRepository).save(owner.capture());
        assertEquals(42, owner.getValue().getAccountId());
        assertEquals(APPLICANT_ID, owner.getValue().getUserId());
    }

    @Test
    void approvingRedrawsAccountNumberThatIsAlreadyUsed() {
        AccountApplication application = stored(pending());
        when(applicationRepository.save(application)).thenReturn(application);
        when(accountRepository.existsByAccountNumber(anyString())).thenReturn(true, false);
        when(accountRepository.save(any(Account.class))).thenAnswer(call -> call.getArgument(0));

        applicationService.decideApplication(5, "APPROVED", ADMIN_ID);

        ArgumentCaptor<String> tried = ArgumentCaptor.forClass(String.class);
        verify(accountRepository, times(2)).existsByAccountNumber(tried.capture());
        ArgumentCaptor<Account> account = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(account.capture());
        assertNotEquals(tried.getAllValues().get(0), account.getValue().getAccountNumber());
        assertEquals(tried.getAllValues().get(1), account.getValue().getAccountNumber());
    }

    @Test
    void denyingRecordsApproverAndOpensNothing() {
        AccountApplication application = stored(pending());
        when(applicationRepository.save(application)).thenReturn(application);

        AccountApplication result = applicationService.decideApplication(5, "DENIED", ADMIN_ID);

        assertEquals("DENIED", result.getStatus());
        assertEquals(ADMIN_ID, result.getApproverId());
        verifyNoInteractions(accountRepository, ownerRepository);
    }

    @Test
    void decideRejectsMissingApplication() {
        when(applicationRepository.findById(5)).thenReturn(Optional.empty());

        assertThrows(ApplicationNotFoundException.class,
                () -> applicationService.decideApplication(5, "APPROVED", ADMIN_ID));

        verifyNothingChanged();
    }

    @ParameterizedTest
    @ValueSource(strings = {"APPROVED", "DENIED"})
    void decideRejectsAlreadyDecidedApplication(String current) {
        stored(new AccountApplication(5, APPLICANT_ID, ADMIN_ID, "CHECKING", current));

        assertThrows(InvalidApplicationStateException.class,
                () -> applicationService.decideApplication(5, "APPROVED", ADMIN_ID));

        verifyNothingChanged();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"PENDING", "OPEN"})
    void decideRejectsOtherTargetStatus(String target) {
        AccountApplication application = stored(pending());

        assertThrows(InvalidApplicationStateException.class,
                () -> applicationService.decideApplication(5, target, ADMIN_ID));

        assertEquals("PENDING", application.getStatus());
        assertNull(application.getApproverId());
        verifyNothingChanged();
    }

    private static AccountApplication pending() {
        return new AccountApplication(5, APPLICANT_ID, null, "CHECKING", "PENDING");
    }

    private AccountApplication stored(AccountApplication application) {
        when(applicationRepository.findById(5)).thenReturn(Optional.of(application));
        return application;
    }

    private void verifyNothingChanged() {
        verify(applicationRepository, never()).save(any());
        verifyNoInteractions(accountRepository, ownerRepository);
    }
}
