package aquarium.account.adapter.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Slows down password guessing without letting a stranger lock the owner out.
 *
 * <p>The old limit counted attempts per name and per server: eight wrong passwords for a name,
 * from anyone, locked that name for the rest of the minute, and sixty attempts with any names
 * locked everyone. Now failures are counted per name <em>and</em> source address, so somebody
 * else's mistakes never slow the owner down. After {@value #FREE} failures from one source the
 * next attempt waits 1 s, then 2, 4, 8… up to 15 min. A success clears the count. A source may
 * also send at most {@value #PER_SOURCE} attempts a minute in total, so one address cannot try
 * many names quickly; other addresses are not affected.
 *
 * <p>What it does not stop: guesses spread over many addresses, and a stranger behind the same
 * address as the owner (one café Wi-Fi). Long unique passwords and bcrypt do that part.
 */
class LoginLimit extends OncePerRequestFilter {
    static final int FREE = 5, PER_SOURCE = 30;
    static final long WINDOW = 60_000, MAX_WAIT = 15 * 60_000;

    private record Key(String name, String source) {}

    private static final class Failures {
        int count;
        long until, last;
    }

    private final Map<String, Integer> perSource = new HashMap<>();
    private final Map<Key, Failures> failures = new HashMap<>();
    private final LongSupplier clock;
    private long reset;

    LoginLimit() {
        this(System::currentTimeMillis);
    }

    LoginLimit(LongSupplier clock) {
        this.clock = clock;
    }

    /** Milliseconds this attempt has to wait; 0 lets it through and counts it. */
    synchronized long waitFor(String name, String source) {
        long now = clock.getAsLong();
        if (now >= reset) {
            perSource.clear();
            reset = now + WINDOW;
            // a source is forgotten 15 min after its last mistake and its wait are both over
            failures.values().removeIf(f -> now - Math.max(f.last, f.until) > MAX_WAIT);
        }
        Failures f = failures.get(new Key(name, source));
        if (f != null && now < f.until) return f.until - now;
        if (perSource.merge(source, 1, Integer::sum) > PER_SOURCE) return reset - now;
        return 0;
    }

    synchronized void failed(String name, String source) {
        long now = clock.getAsLong();
        Failures f = failures.computeIfAbsent(new Key(name, source), k -> new Failures());
        f.count++;
        f.last = now;
        if (f.count >= FREE) f.until = now + Math.min(MAX_WAIT, 1000L << Math.min(20, f.count - FREE));
    }

    synchronized void passed(String name, String source) {
        failures.remove(new Key(name, source));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (!"POST".equals(request.getMethod()) || !"/api/login".equals(request.getServletPath())) {
            chain.doFilter(request, response);
            return;
        }
        String raw = request.getParameter("username");
        String name = raw == null || raw.length() > 64 ? "" : raw.trim();
        String source = source(request);
        long wait = waitFor(name, source);
        if (wait > 0) {
            response.setHeader("Retry-After", String.valueOf((wait + 999) / 1000));
            response.setStatus(429);
            return;
        }
        if (name.isEmpty()) {
            failed(name, source);
            response.setStatus(401);
            return;
        }
        chain.doFilter(request, response);
        if (response.getStatus() == 204) passed(name, source);
        else if (response.getStatus() == 401) failed(name, source);
    }

    /**
     * The visitor's address. The server is reachable only through the web container, whose nginx
     * overwrites X-Real-IP with the address it sees, so a client cannot choose it.
     * The address is kept in memory for the limit only and is never logged or stored.
     */
    private static String source(HttpServletRequest request) {
        String real = request.getHeader("X-Real-IP");
        return real == null || real.isBlank() ? request.getRemoteAddr() : real;
    }
}
