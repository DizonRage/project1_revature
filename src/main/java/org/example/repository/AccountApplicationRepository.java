package org.example.repository;

import org.example.entity.AccountApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccountApplicationRepository extends JpaRepository<AccountApplication, Integer> {

    List<AccountApplication> findByApplicantId(Integer applicantId);

    List<AccountApplication> findByStatus(String status);
}
