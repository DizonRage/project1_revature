package org.example.entity;

import java.io.Serializable;
import java.util.Objects;

/** Composite primary key of {@link AccountOwner}; field names must match the entity's @Id fields. */
public class AccountOwnerId implements Serializable {
    private Integer accountId;
    private Integer userId;

    public AccountOwnerId() {
    }

    public AccountOwnerId(Integer accountId, Integer userId) {
        this.accountId = accountId;
        this.userId = userId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof AccountOwnerId id
                && Objects.equals(accountId, id.accountId)
                && Objects.equals(userId, id.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(accountId, userId);
    }
}
