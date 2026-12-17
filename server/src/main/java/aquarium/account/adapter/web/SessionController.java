package aquarium.account.adapter.web;

import java.security.Principal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
class SessionController {
    record Session(String username, String csrf) {}

    @GetMapping("/api/health")
    void health() {}

    @GetMapping("/api/session")
    Session session(Principal principal, CsrfToken token) {
        return new Session(principal == null ? null : principal.getName(), token.getToken());
    }
}
