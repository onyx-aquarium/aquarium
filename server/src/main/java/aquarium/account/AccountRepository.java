package aquarium.account;

import java.util.Optional;

/** Что приложению нужно от хранилища аккаунтов. Как оно устроено, правила не знают. */
public interface AccountRepository {
    /** false, если имя уже занято. */
    boolean add(String name, String passwordHash, boolean demo);

    Optional<String> passwordHash(String name);
}
