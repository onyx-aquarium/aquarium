package aquarium.account;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Bean;

@Service
public class AccountService implements UserDetailsService {
    private final JdbcClient db;
    private final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    public AccountService(JdbcClient db) { this.db = db; }

    @Bean
    PasswordEncoder passwordEncoder() { return encoder; }

    public String create(String name, boolean demo) {
        if (!name.matches("[a-z0-9_]{3,32}"))
            throw new IllegalArgumentException("Имя должно содержать 3–32 символа a–z, 0–9 или _");
        byte[] bytes = new byte[18];
        new SecureRandom().nextBytes(bytes);
        String password = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        int rows = db.sql("insert into accounts values (?, ?, ?) on conflict do nothing")
                .params(name, encoder.encode(password), demo).update();
        if (rows == 0) throw new IllegalArgumentException("Имя уже занято");
        return password;
    }

    public UserDetails loadUserByUsername(String name) {
        return db.sql("select password_hash from accounts where username = ?").param(name)
                .query(String.class).optional().map(hash -> User.withUsername(name)
                        .password(hash).roles("USER").build())
                .orElseThrow(() -> new UsernameNotFoundException("Ошибка входа"));
    }
}
