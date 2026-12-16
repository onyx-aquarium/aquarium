package aquarium.feed;

import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/follows")
class FollowController {
    private final JdbcClient db;
    FollowController(JdbcClient db) { this.db = db; }

    @GetMapping
    List<String> list(Principal user) {
        return db.sql("select author from follows where follower=? order by author")
                .param(user.getName()).query(String.class).list();
    }

    @PutMapping("/{author}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void follow(Principal user, @PathVariable String author) {
        if (author.equals(user.getName())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        // Повторная подписка ничего не меняет: вторую такую же строку не пустит первичный ключ.
        db.sql("insert into follows select ?, username from accounts where username=? on conflict do nothing")
                .params(user.getName(), author).update();
        if (db.sql("select count(*) from follows where follower=? and author=?")
                .params(user.getName(), author).query(Integer.class).single() == 0)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @DeleteMapping("/{author}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unfollow(Principal user, @PathVariable String author) {
        db.sql("delete from follows where follower=? and author=?").params(user.getName(), author).update();
    }
}
