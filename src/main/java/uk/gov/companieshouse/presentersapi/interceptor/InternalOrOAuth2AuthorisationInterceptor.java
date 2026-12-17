package uk.gov.companieshouse.presentersapi.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;
import uk.gov.companieshouse.api.interceptor.InternalUserInterceptor;
import uk.gov.companieshouse.api.interceptor.MappablePermissionsInterceptor;
import uk.gov.companieshouse.api.interceptor.TokenPermissionsInterceptor;
import uk.gov.companieshouse.api.util.security.AuthorisationUtil;
import uk.gov.companieshouse.logging.Logger;

/**
 * Authorises validation requests using either an internal API key or OAuth2 permissions.
 */
public class InternalOrOAuth2AuthorisationInterceptor implements HandlerInterceptor {
    private final InternalUserInterceptor internalUserInterceptor;
    private final TokenPermissionsInterceptor tokenPermissionsInterceptor;
    private final MappablePermissionsInterceptor userProfileInterceptor;
    private final MappablePermissionsInterceptor acspAssociationsInterceptor;
    private final Logger logger;

    public InternalOrOAuth2AuthorisationInterceptor(
        final InternalUserInterceptor internalUserInterceptor,
        final TokenPermissionsInterceptor tokenPermissionsInterceptor,
        final MappablePermissionsInterceptor userProfileInterceptor,
        final MappablePermissionsInterceptor acspAssociationsInterceptor,
        final Logger logger
    ) {
        this.internalUserInterceptor = internalUserInterceptor;
        this.tokenPermissionsInterceptor = tokenPermissionsInterceptor;
        this.userProfileInterceptor = userProfileInterceptor;
        this.acspAssociationsInterceptor = acspAssociationsInterceptor;
        this.logger = logger;
    }

    @Override
    public boolean preHandle(
        final HttpServletRequest request,
        final HttpServletResponse response,
        final Object handler
    ) throws Exception {
        if (!"oauth2".equals(AuthorisationUtil.getAuthorisedIdentityType(request))) {
            return internalUserInterceptor.preHandle(request, response, handler);
        }

        final var identity = AuthorisationUtil.getAuthorisedIdentity(request);
        if (identity == null || identity.isBlank()) {
            logger.debugRequest(request, "OAuth2 identity is missing", null);
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }

        if (!tokenPermissionsInterceptor.preHandle(request, response, handler)) {
            return false;
        }
        // Keep cleanup failures suppressed when a permission check has already failed.
        final var cleanup = new AutoCloseable() {
            private boolean authorised;

            @Override
            public void close() throws Exception {
                if (!authorised) {
                    tokenPermissionsInterceptor.postHandle(request, response, handler, null);
                }
            }
        };
        try (cleanup) {
            cleanup.authorised = userProfileInterceptor.preHandle(request, response, handler)
                && acspAssociationsInterceptor.preHandle(request, response, handler);
            return cleanup.authorised;
        }
    }

    @Override
    public void afterCompletion(
        final HttpServletRequest request,
        final HttpServletResponse response,
        final Object handler,
        final Exception exception
    ) throws Exception {
        if ("oauth2".equals(AuthorisationUtil.getAuthorisedIdentityType(request))) {
            tokenPermissionsInterceptor.postHandle(request, response, handler, null);
        }
    }
}
