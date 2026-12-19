package cn.dancingsnow.nekoshop.economy;

import java.util.UUID;

public record AccountKey(AccountType type, UUID ownerId) {
    public static AccountKey personal(UUID playerId) {
        return new AccountKey(AccountType.PERSONAL, playerId);
    }

    public static AccountKey team(UUID teamId) {
        return new AccountKey(AccountType.TEAM, teamId);
    }

    public String toStorageKey() {
        return type.name() + ":" + ownerId;
    }

    public static AccountKey fromStorageKey(String key) {
        int idx = key.indexOf(':');
        if (idx <= 0) {
            throw new IllegalArgumentException("Invalid AccountKey: " + key);
        }
        AccountType type = AccountType.valueOf(key.substring(0, idx));
        UUID id = UUID.fromString(key.substring(idx + 1));
        return new AccountKey(type, id);
    }
}
