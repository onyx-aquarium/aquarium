package aquarium.feed.adapter.web;

import aquarium.feed.FeedStrategy;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
class FeedController {
    private final Map<String, FeedStrategy> strategies;
    FeedController(Map<String, FeedStrategy> strategies) { this.strategies = strategies; }

    @GetMapping("/api/feed")
    FeedStrategy.Page feed(Principal user, @RequestParam(defaultValue = "all") String source,
            @RequestParam(required = false) String cursor) {
        var strategy = strategies.get(source);
        if (strategy == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return strategy.page(user.getName(), cursor, 10);
    }
}
