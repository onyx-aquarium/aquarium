package aquarium.post;

import java.io.IOException;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
class PostController {
    private final PostService posts;
    PostController(PostService posts) { this.posts = posts; }

    @GetMapping("/api/topics")
    List<String> topics() { return posts.topics(); }

    @PostMapping("/api/posts")
    @ResponseStatus(HttpStatus.CREATED)
    PostService.Post publish(Principal user, @RequestParam MultipartFile file,
            @RequestParam String caption, @RequestParam List<String> topics,
            @RequestParam(defaultValue = "") String source,
            @RequestParam(defaultValue = "") String license) throws IOException {
        return posts.create(user.getName(), file, caption, topics, source, license);
    }

    @DeleteMapping("/api/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Principal user, @PathVariable long id) throws IOException {
        posts.delete(id, user.getName());
    }
}
