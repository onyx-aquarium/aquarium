package aquarium.account.adapter.security;

import aquarium.account.AccountService;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;

/** Подсказывает Spring Security, где искать пароль пользователя. */
@Service
class Login implements UserDetailsService {
    private final AccountService accounts;
    Login(AccountService accounts) { this.accounts = accounts; }

    public UserDetails loadUserByUsername(String name) {
        return accounts.passwordHash(name).map(hash -> User.withUsername(name)
                        .password(hash).roles("USER").build())
                .orElseThrow(() -> new UsernameNotFoundException("Ошибка входа"));
    }
}
