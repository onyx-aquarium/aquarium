package aquarium.account.adapter.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The two attacks from the reel, replayed against the new limit with a fake clock. */
class LoginLimitTest {
    private long now = 1_000_000;
    private final LoginLimit limit = new LoginLimit(() -> now);
    private static final String OWNER = "10.0.0.2", STRANGER = "10.0.0.66";

    /** One wrong password: the attempt goes through, then fails. */
    private long guess(String name, String source) {
        long wait = limit.waitFor(name, source);
        if (wait == 0) limit.failed(name, source);
        return wait;
    }

    @Test
    void strangersMistakesDoNotLockTheOwner() {
        for (int i = 0; i < 8; i++) guess("owner", STRANGER);
        assertEquals(0, limit.waitFor("owner", OWNER));
    }

    @Test
    void sixtyNamesFromOneSourceDoNotLockAnybodyElse() {
        for (int i = 0; i < 60; i++) guess("nobody" + i, STRANGER);
        assertEquals(0, limit.waitFor("owner", OWNER));
        assertTrue(limit.waitFor("owner", STRANGER) > 0, "the flooding source itself is throttled");
    }

    @Test
    void guessingGetsSlowerWithEveryMistake() {
        for (int i = 0; i < LoginLimit.FREE; i++) assertEquals(0, guess("owner", STRANGER));
        long[] waits = new long[4];
        for (int i = 0; i < waits.length; i++) {
            waits[i] = limit.waitFor("owner", STRANGER);
            now += waits[i];
            guess("owner", STRANGER);
        }
        assertEquals(1000, waits[0]);
        assertEquals(2000, waits[1]);
        assertEquals(4000, waits[2]);
        assertEquals(8000, waits[3]);
    }

    @Test
    void waitStopsAtFifteenMinutes() {
        for (int i = 0; i < 40; i++) {
            now += limit.waitFor("owner", STRANGER) + LoginLimit.WINDOW;
            guess("owner", STRANGER);
        }
        assertEquals(LoginLimit.MAX_WAIT, limit.waitFor("owner", STRANGER));
    }

    @Test
    void successClearsTheMistakes() {
        for (int i = 0; i < 7; i++) {
            now += limit.waitFor("owner", OWNER);
            guess("owner", OWNER);
        }
        now += limit.waitFor("owner", OWNER);
        limit.waitFor("owner", OWNER);
        limit.passed("owner", OWNER);
        assertEquals(0, limit.waitFor("owner", OWNER));
    }
}
