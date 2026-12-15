package com.talentmatch.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.auth.AccessTokenDenylist;
import com.talentmatch.auth.AuthPrincipal;
import com.talentmatch.auth.JwtService;
import com.talentmatch.common.exception.ErrorResponse;
import com.talentmatch.common.ratelimit.SlidingWindowLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService, AccessTokenDenylist denylist,
                                            SlidingWindowLimiter limiter, TalentMatchProperties properties,
                                            ObjectMapper objectMapper) throws Exception {
        RateLimitFilter rateLimit = new RateLimitFilter(limiter, properties, objectMapper);
        JwtFilter jwtFilter = new JwtFilter(jwtService, denylist, objectMapper);
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(handler -> handler
                        .authenticationEntryPoint((request, response, ex) -> write(response, objectMapper, HttpStatus.UNAUTHORIZED, "Authentication is required", request.getRequestURI()))
                        .accessDeniedHandler((request, response, ex) -> write(response, objectMapper, HttpStatus.FORBIDDEN, "You do not have access to this resource", request.getRequestURI())))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(rateLimit, JwtFilter.class)
                .build();
    }

    private static void write(HttpServletResponse response, ObjectMapper objectMapper, HttpStatus status, String message, String path) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), new ErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(), message, path, List.of()));
    }

    static final class RateLimitFilter extends OncePerRequestFilter {
        private final SlidingWindowLimiter limiter;
        private final TalentMatchProperties properties;
        private final ObjectMapper objectMapper;

        RateLimitFilter(SlidingWindowLimiter limiter, TalentMatchProperties properties, ObjectMapper objectMapper) {
            this.limiter = limiter;
            this.properties = properties;
            this.objectMapper = objectMapper;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
            String path = request.getRequestURI();
            if (HttpMethod.OPTIONS.matches(request.getMethod()) || path.startsWith("/actuator") || path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs")) {
                filterChain.doFilter(request, response);
                return;
            }
            boolean auth = path.startsWith("/api/auth/");
            int limit = auth ? properties.rateLimit().authPerMinute() : properties.rateLimit().apiPerMinute();
            String key = (auth ? "auth:" : "api:") + request.getRemoteAddr();
            if (!limiter.allow(key, limit, Duration.ofMinutes(1))) {
                write(response, objectMapper, HttpStatus.TOO_MANY_REQUESTS, "Rate limit exceeded", path);
                return;
            }
            filterChain.doFilter(request, response);
        }
    }

    static final class JwtFilter extends OncePerRequestFilter {
        private final JwtService jwtService;
        private final AccessTokenDenylist denylist;
        private final ObjectMapper objectMapper;

        JwtFilter(JwtService jwtService, AccessTokenDenylist denylist, ObjectMapper objectMapper) {
            this.jwtService = jwtService;
            this.denylist = denylist;
            this.objectMapper = objectMapper;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
            String header = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (header != null && header.startsWith("Bearer ")) {
                String token = header.substring(7).trim();
                var parsed = jwtService.parse(token);
                if (parsed.isEmpty()) {
                    write(response, objectMapper, HttpStatus.UNAUTHORIZED, "Invalid or expired access token", request.getRequestURI());
                    return;
                }
                JwtService.AccessToken access = parsed.get();
                if (denylist.isDenied(access.tokenId())) {
                    write(response, objectMapper, HttpStatus.UNAUTHORIZED, "Access token is no longer valid", request.getRequestURI());
                    return;
                }
                AuthPrincipal principal = new AuthPrincipal(access.userId(), access.email(), access.role());
                AbstractAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        principal,
                        token,
                        List.of(new SimpleGrantedAuthority("ROLE_" + access.role().name()))
                );
                org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(authentication);
            }
            filterChain.doFilter(request, response);
        }
    }
}
