package aquarium.post.adapter.web;

import aquarium.post.Post;
import aquarium.post.PostDraft;
import aquarium.post.PostService;
import aquarium.media.MediaService.Upload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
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

    record PublishRequest(@NotNull MultipartFile file,
                          @NotBlank @Size(max = PostDraft.CAPTION_LIMIT) String caption,
                          @NotEmpty @Size(max = PostDraft.TOPIC_LIMIT) List<@NotBlank String> topics,
                          @Size(max = PostDraft.SOURCE_LIMIT) String source,
                          @Size(max = PostDraft.LICENSE_LIMIT) String license) {
        PostDraft draft() {
            return new PostDraft(caption, topics, source == null ? "" : source, license == null ? "" : license);
        }
    }

    @PostMapping("/api/posts")
    @ResponseStatus(HttpStatus.CREATED)
    Post publish(Principal user, @Valid @ModelAttribute PublishRequest request) throws IOException {
        var draft = request.draft();
        var file = request.file();
        try (var content = file.getInputStream()) {
            return posts.create(user.getName(), new Upload(file.getSize(), content), draft);
        }
    }

    @DeleteMapping("/api/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Principal user, @PathVariable long id) throws IOException {
        posts.delete(id, user.getName());
    }
}
