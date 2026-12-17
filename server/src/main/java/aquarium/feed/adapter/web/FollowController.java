package aquarium.feed.adapter.web;

import aquarium.feed.FollowService;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/follows")
class FollowController {
    private final FollowService follows;
    FollowController(FollowService follows) { this.follows = follows; }

    @GetMapping
    List<String> list(Principal user) { return follows.list(user.getName()); }

    @PutMapping("/{author}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void follow(Principal user, @PathVariable String author) { follows.follow(user.getName(), author); }

    @DeleteMapping("/{author}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unfollow(Principal user, @PathVariable String author) { follows.unfollow(user.getName(), author); }
}
