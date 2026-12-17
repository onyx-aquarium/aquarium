package aquarium.post.adapter.scheduler;

import aquarium.post.PostService;
import java.io.IOException;
import org.springframework.scheduling.annotation.Scheduled;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@ConditionalOnWebApplication
@EnableScheduling
class CleanupConfig {
    private final PostService posts;

    CleanupConfig(PostService posts) { this.posts = posts; }

    @Scheduled(fixedDelayString = "${media.cleanup-delay:PT1M}")
    void retry() throws IOException { posts.retryDeletions(); }
}
