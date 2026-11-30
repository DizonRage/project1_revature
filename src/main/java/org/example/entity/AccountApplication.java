package org.example.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "account_applications")
public class AccountApplication {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer applicationId;
    private Integer applicantId;
    /** Null until an admin decides the application. */
    private Integer approverId;
    private String accountType;
    private String status = "PENDING";

    public AccountApplication() {
    }

    public AccountApplication(Integer applicationId, Integer applicantId, Integer approverId, String accountType, String status) {
        this.applicationId = applicationId;
        this.applicantId = applicantId;
        this.approverId = approverId;
        this.accountType = accountType;
        this.status = status;
    }

    public AccountApplication(Integer applicantId, String accountType) {
        this.applicantId = applicantId;
        this.accountType = accountType;
    }

    public Integer getApplicationId() {
        return applicationId;
    }

    public void setApplicationId(Integer applicationId) {
        this.applicationId = applicationId;
    }

    public Integer getApplicantId() {
        return applicantId;
    }

    public void setApplicantId(Integer applicantId) {
        this.applicantId = applicantId;
    }

    public Integer getApproverId() {
        return approverId;
    }

    public void setApproverId(Integer approverId) {
        this.approverId = approverId;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    @Override
    public String toString() {
        return "Application ID: " + applicationId +
                "\nApplicant ID: " + applicantId +
                "\nApprover ID: " + approverId +
                "\nAccount Type: " + accountType +
                "\nApproval Status: " + status + "\n";
    }
}
