package org.example.repository;

import org.example.entity.AccountOwner;
import org.example.entity.AccountOwnerId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccountOwnerRepository extends JpaRepository<AccountOwner, AccountOwnerId> {

    boolean existsByAccountIdAndUserId(Integer accountId, Integer userId);

    List<AccountOwner> findByUserId(Integer userId);
}
