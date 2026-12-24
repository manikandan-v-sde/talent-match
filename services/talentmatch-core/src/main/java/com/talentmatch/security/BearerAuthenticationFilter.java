package com.talentmatch.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.function.Predicate;

public class BearerAuthenticationFilter extends OncePerRequestFilter {

    private final String jwtSecret;
    private final String serviceToken;
    private final Predicate<HttpServletRequest> publicRequest;
    private final Predicate<String> denied;

    public BearerAuthenticationFilter(String jwtSecret, String serviceToken, Predicate<HttpServletRequest> publicRequest, Predicate<String> denied) {
        this.jwtSecret = jwtSecret;
        this.serviceToken = serviceToken == null ? "" : serviceToken;
        this.publicRequest = publicRequest;
        this.denied = denied == null ? tokenId -> false : denied;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        if (publicRequest.test(request)) {
            chain.doFilter(request, response);
            return;
        }
        if (acceptsServiceToken(request.getHeader("X-Service-Token"))) {
            var service = new UsernamePasswordAuthenticationToken("service", null, List.of(new SimpleGrantedAuthority("ROLE_SERVICE")));
            SecurityContextHolder.getContext().setAuthentication(service);
            chain.doFilter(request, response);
            return;
        }
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            ApiErrors.write(response, 401, "Authentication is required", request.getRequestURI());
            return;
        }
        AccessTokens.Access access;
        try {
            access = AccessTokens.parse(jwtSecret, header.substring(7).trim());
        } catch (RuntimeException ex) {
            SecurityContextHolder.clearContext();
            ApiErrors.write(response, 401, "Authentication is required", request.getRequestURI());
            return;
        }
        boolean tokenDenied;
        try {
            tokenDenied = denied.test(access.tokenId());
        } catch (RuntimeException ex) {
            SecurityContextHolder.clearContext();
            ApiErrors.write(response, 503, "Authentication status could not be verified", request.getRequestURI());
            return;
        }
        if (access.expiresAt().isBefore(Instant.now()) || tokenDenied) {
            SecurityContextHolder.clearContext();
            ApiErrors.write(response, 401, "Authentication is required", request.getRequestURI());
            return;
        }
        var authentication = new UsernamePasswordAuthenticationToken(
                access,
                header,
                List.of(new SimpleGrantedAuthority("ROLE_" + access.role()))
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
        chain.doFilter(request, response);
    }

    private boolean acceptsServiceToken(String supplied) {
        if (serviceToken.isBlank() || supplied == null) {
            return false;
        }
        return MessageDigest.isEqual(serviceToken.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
    }

}
