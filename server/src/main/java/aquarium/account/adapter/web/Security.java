package aquarium.account.adapter.web;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
@ConditionalOnWebApplication
class Security {
    @Bean
    SecurityFilterChain chain(HttpSecurity http) throws Exception {
        return http
            .authorizeHttpRequests(a -> a.requestMatchers("/api/session", "/api/login", "/api/health", "/error")
                    .permitAll().anyRequest().authenticated())
            .requestCache(c -> c.disable())
            .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> res.setStatus(401)))
            .formLogin(f -> f.loginProcessingUrl("/api/login")
                    .authenticationDetailsSource(req -> null)
                    .successHandler((req, res, auth) -> res.setStatus(204))
                    .failureHandler((req, res, ex) -> res.setStatus(401)))
            .logout(l -> l.logoutUrl("/api/logout").deleteCookies("JSESSIONID")
                    .logoutSuccessHandler((req, res, auth) -> res.setStatus(204)))
            .addFilterBefore(new Limit(), UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    private static class Limit extends OncePerRequestFilter {
        private final Map<String,Integer> counts = new HashMap<>();
        private long reset;
        private int total;

        private synchronized boolean allow(String name) {
            long now = System.currentTimeMillis();
            if (now >= reset) {
                counts.clear();
                reset = now + 60_000;
                total = 0;
            }
            return ++total <= 60 && counts.merge(name, 1, Integer::sum) <= 8;
        }

        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                      FilterChain chain) throws ServletException, IOException {
            if ("POST".equals(request.getMethod()) && "/api/login".equals(request.getServletPath())) {
                String name = request.getParameter("username");
                if (!allow(name == null || name.length() > 64 ? "" : name.trim())) {
                    response.setStatus(429);
                    return;
                }
                if (name == null || name.length() > 64) {
                    response.setStatus(401);
                    return;
                }
            }
            chain.doFilter(request, response);
        }
    }
}
