package edu.lab18;

import java.io.IOException;
import java.util.List;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
class WebSecurity {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, Accounts accounts) throws Exception {
        return http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(routes -> routes
                .requestMatchers(HttpMethod.POST, "/auth/register", "/auth/login").permitAll()
                .requestMatchers("/error", "/admin", "/admin/", "/admin/stats").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(errors -> errors.authenticationEntryPoint(
                (request, response, error) -> response.sendError(HttpServletResponse.SC_UNAUTHORIZED)))
            .addFilterBefore(new TokenFilter(accounts), UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    private static class TokenFilter extends OncePerRequestFilter {
        private final Accounts accounts;
        private final java.util.Map<String, Integer> attempts = new java.util.HashMap<>();
        private long window = System.nanoTime();

        private synchronized boolean allow(String ip) {
            long now = System.nanoTime();
            if (now - window >= 60_000_000_000L) {
                attempts.clear();
                window = now;
            }
            if (attempts.size() >= 4096 && !attempts.containsKey(ip)) return false;
            return attempts.merge(ip, 1, Integer::sum) <= 120;
        }

        TokenFilter(Accounts accounts) {
            this.accounts = accounts;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                        FilterChain chain) throws ServletException, IOException {
            if ("POST".equals(request.getMethod()) && !allow(request.getRemoteAddr())) {
                response.setHeader("Retry-After", "60");
                response.sendError(429);
                return;
            }
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                Accounts.User user = accounts.user(header.substring(7));
                if (user != null) {
                    var auth = UsernamePasswordAuthenticationToken.authenticated(user, null, List.of());
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
            chain.doFilter(request, response);
        }
    }
}
