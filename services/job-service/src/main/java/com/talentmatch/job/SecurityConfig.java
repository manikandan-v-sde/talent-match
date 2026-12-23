package com.talentmatch.job;

import com.talentmatch.security.BearerAuthenticationFilter;
import com.talentmatch.security.ProductionSecretsConfiguration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
@Import(ProductionSecretsConfiguration.class)
class SecurityConfig {

    @Bean
    BearerAuthenticationFilter bearerFilter(@Value("${talentmatch.jwt-secret}") String jwtSecret,
                                            @Value("${talentmatch.service-token:}") String serviceToken,
                                            StringRedisTemplate redis) {
        return new BearerAuthenticationFilter(jwtSecret, serviceToken, request -> {
            String path = request.getRequestURI();
            return path.startsWith("/actuator/health") || path.startsWith("/actuator/prometheus")
                    || path.equals("/actuator/info");
        }, tokenId -> Boolean.TRUE.equals(redis.hasKey("denylist:" + tokenId)));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, BearerAuthenticationFilter bearerFilter) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/prometheus",
                                "/actuator/info").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(bearerFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
