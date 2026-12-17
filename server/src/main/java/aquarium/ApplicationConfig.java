package aquarium;

import aquarium.account.*;
import aquarium.feed.*;
import aquarium.media.*;
import aquarium.post.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ApplicationConfig {
    @Bean
    AccountService accountService(AccountRepository accounts, PasswordHasher hasher) {
        return new AccountService(accounts, hasher);
    }

    @Bean
    MediaService mediaService(MediaStorage storage) { return new MediaService(storage); }

    @Bean
    PostService postService(PostRepository posts, MediaService media) { return new PostService(posts, media); }

    @Bean
    FollowService followService(FollowRepository follows) { return new FollowService(follows); }

    @Bean("all")
    FeedStrategy chronological(PostService posts) { return new Chronological(posts); }

    @Bean("following")
    FeedStrategy following(PostService posts) { return new Following(posts); }
}
