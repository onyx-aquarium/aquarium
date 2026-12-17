package aquarium.account;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

public class AccountService {
    private final AccountRepository accounts;
    private final PasswordHasher encoder;

    public AccountService(AccountRepository accounts, PasswordHasher encoder) {
        this.accounts = accounts;
        this.encoder = encoder;
    }

    public String create(String name, boolean demo) {
        if (!name.matches("[a-z0-9_]{3,32}"))
            throw new IllegalArgumentException("Имя должно содержать 3–32 символа a–z, 0–9 или _");
        byte[] bytes = new byte[18];
        new SecureRandom().nextBytes(bytes);
        String password = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        if (!accounts.add(name, encoder.encode(password), demo))
            throw new IllegalArgumentException("Имя уже занято");
        return password;
    }

    public Optional<String> passwordHash(String name) { return accounts.passwordHash(name); }
}
