package aquarium.account;

@FunctionalInterface
public interface PasswordHasher {
    String encode(String password);
}
