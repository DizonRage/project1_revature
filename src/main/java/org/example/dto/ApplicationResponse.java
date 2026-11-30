package org.example.dto;

import org.example.entity.AccountApplication;

public record ApplicationResponse(
        Integer applicationId,
        Integer applicantId,
        Integer approverId,
        String accountType,
        String status) {

    public static ApplicationResponse from(AccountApplication application) {
        return new ApplicationResponse(
                application.getApplicationId(),
                application.getApplicantId(),
                application.getApproverId(),
                application.getAccountType(),
                application.getStatus());
    }
}
