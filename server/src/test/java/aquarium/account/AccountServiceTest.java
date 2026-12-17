package aquarium.account;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

/** Правила аккаунтов без Spring и без базы. */
class AccountServiceTest {
    private static class Memory implements AccountRepository {
        final Map<String, String> hashes = new HashMap<>();
        public boolean add(String name, String hash, boolean demo) { return hashes.putIfAbsent(name, hash) == null; }
        public Optional<String> passwordHash(String name) { return Optional.ofNullable(hashes.get(name)); }
    }

    private final Memory store = new Memory();
    private final org.springframework.security.crypto.password.PasswordEncoder encoder =
            PasswordEncoderFactories.createDelegatingPasswordEncoder();
    private final AccountService accounts = new AccountService(store, encoder::encode);

    @Test void createdPasswordMatchesTheStoredHash() {
        var password = accounts.create("alice", false);
        assertNotEquals(password, store.hashes.get("alice"));
        assertTrue(encoder.matches(password, accounts.passwordHash("alice").orElseThrow()));
    }

    @Test void rejectsBadAndTakenNames() {
        for (var name : List.of("ab", "Alice", "a b", "x".repeat(33)))
            assertThrows(IllegalArgumentException.class, () -> accounts.create(name, false));
        accounts.create("alice", false);
        assertThrows(IllegalArgumentException.class, () -> accounts.create("alice", false));
    }

    @Test void unknownUserHasNoPassword() {
        assertTrue(accounts.passwordHash("nobody").isEmpty());
    }
}
