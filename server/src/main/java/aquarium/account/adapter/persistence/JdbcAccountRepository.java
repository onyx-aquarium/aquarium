package aquarium.account.adapter.persistence;

import aquarium.account.AccountRepository;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAccountRepository implements AccountRepository {
    private final JdbcClient db;
    JdbcAccountRepository(JdbcClient db) { this.db = db; }

    public boolean add(String name, String passwordHash, boolean demo) {
        return db.sql("insert into accounts values (?, ?, ?) on conflict do nothing")
                .params(name, passwordHash, demo).update() > 0;
    }

    public Optional<String> passwordHash(String name) {
        return db.sql("select password_hash from accounts where username = ?").param(name)
                .query(String.class).optional();
    }
}
