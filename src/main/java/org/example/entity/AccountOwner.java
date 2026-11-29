package org.example.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

@Entity
@Table(name = "account_owners")
@IdClass(AccountOwnerId.class)
public class AccountOwner {
    @Id
    private Integer accountId;
    @Id
    private Integer userId;

    public AccountOwner() {
    }

    public AccountOwner(Integer accountId, Integer userId) {
        this.accountId = accountId;
        this.userId = userId;
    }

    public Integer getAccountId() {
        return accountId;
    }

    public void setAccountId(Integer accountId) {
        this.accountId = accountId;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }
}
