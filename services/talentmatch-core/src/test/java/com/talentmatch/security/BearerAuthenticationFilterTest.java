package com.talentmatch.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BearerAuthenticationFilterTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    @AfterEach
    void clearSecurityContext() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void doesNotTurnDownstreamServiceErrorsIntoUnauthorizedResponses() {
        MockHttpServletRequest request = authenticatedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        BearerAuthenticationFilter filter = new BearerAuthenticationFilter(SECRET, "",
                ignored -> false, ignored -> false);
        FilterChain downstream = (ignoredRequest, ignoredResponse) -> {
            throw new IllegalStateException("Controller failure");
        };

        assertThrows(IllegalStateException.class, () -> filter.doFilterInternal(request, response, downstream));
        assertEquals(200, response.getStatus());
    }

    @Test
    void deniesRevokedAccessTokens() throws Exception {
        MockHttpServletRequest request = authenticatedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        BearerAuthenticationFilter filter = new BearerAuthenticationFilter(SECRET, "",
                ignored -> false, ignored -> true);

        filter.doFilterInternal(request, response, (ignoredRequest, ignoredResponse) -> {
            throw new AssertionError("A revoked token must not reach the service");
        });

        assertEquals(401, response.getStatus());
    }

    @Test
    void failsClosedWhenRevocationStatusCannotBeRead() throws Exception {
        MockHttpServletRequest request = authenticatedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        BearerAuthenticationFilter filter = new BearerAuthenticationFilter(SECRET, "",
                ignored -> false, ignored -> {
                    throw new IllegalStateException("Redis unavailable");
                });

        filter.doFilterInternal(request, response, (ignoredRequest, ignoredResponse) -> {
            throw new AssertionError("Service must fail closed when token status cannot be checked");
        });

        assertEquals(503, response.getStatus());
    }

    private static MockHttpServletRequest authenticatedRequest() {
        Instant now = Instant.now();
        String token = AccessTokens.issue(
                SECRET, UUID.randomUUID(), "user@example.com", "Example User", "USER",
                UUID.randomUUID().toString(), now, now.plusSeconds(300)
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/test");
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }
}
