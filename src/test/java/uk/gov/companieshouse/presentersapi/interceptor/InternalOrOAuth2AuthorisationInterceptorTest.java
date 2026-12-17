package uk.gov.companieshouse.presentersapi.interceptor;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.sameInstance;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.arrayContaining;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import uk.gov.companieshouse.api.interceptor.InternalUserInterceptor;
import uk.gov.companieshouse.api.interceptor.MappablePermissionsInterceptor;
import uk.gov.companieshouse.api.interceptor.TokenPermissionsInterceptor;
import uk.gov.companieshouse.logging.Logger;

@ExtendWith(MockitoExtension.class)
class InternalOrOAuth2AuthorisationInterceptorTest {
    private static final Object HANDLER = new Object();
    private static final String IDENTITY_TYPE = "ERIC-Identity-Type";
    private static final String IDENTITY = "ERIC-Identity";

    @Mock
    private InternalUserInterceptor internalUserInterceptor;
    @Mock
    private TokenPermissionsInterceptor tokenPermissionsInterceptor;
    @Mock
    private MappablePermissionsInterceptor userProfileInterceptor;
    @Mock
    private MappablePermissionsInterceptor acspAssociationsInterceptor;
    @Mock
    private Logger logger;

    private InternalOrOAuth2AuthorisationInterceptor interceptor;

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        interceptor = new InternalOrOAuth2AuthorisationInterceptor(
            internalUserInterceptor,
            tokenPermissionsInterceptor,
            userProfileInterceptor,
            acspAssociationsInterceptor,
            logger
        );
        request = new MockHttpServletRequest("POST", "/presenters/validation");
        response = new MockHttpServletResponse();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldReturnInternalUserDecisionWhenRequestUsesApiKey(final boolean authorised) throws Exception {
        request.addHeader(IDENTITY_TYPE, "key");
        when(internalUserInterceptor.preHandle(request, response, HANDLER)).thenReturn(authorised);

        assertThat(interceptor.preHandle(request, response, HANDLER), is(authorised));
        verifyNoInteractions(tokenPermissionsInterceptor, userProfileInterceptor, acspAssociationsInterceptor);
    }

    @Test
    void shouldUseInternalUserDecisionWhenIdentityTypeIsMissing() throws Exception {
        when(internalUserInterceptor.preHandle(request, response, HANDLER)).thenReturn(false);

        assertThat(interceptor.preHandle(request, response, HANDLER), is(false));
        verifyNoInteractions(tokenPermissionsInterceptor, userProfileInterceptor, acspAssociationsInterceptor);
    }

    @Test
    void shouldPreserveForbiddenStatusWhenInternalUserIsRejected() throws Exception {
        request.addHeader(IDENTITY_TYPE, "key");
        when(internalUserInterceptor.preHandle(request, response, HANDLER)).thenAnswer(invocation -> {
            response.setStatus(403);
            return false;
        });

        assertThat(interceptor.preHandle(request, response, HANDLER), is(false));
        assertThat(response.getStatus(), is(403));
        verifyNoInteractions(tokenPermissionsInterceptor, userProfileInterceptor, acspAssociationsInterceptor);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void shouldRejectOAuth2RequestWhenIdentityIsMissingOrBlank(final String identity) throws Exception {
        request.addHeader(IDENTITY_TYPE, "oauth2");
        if (identity != null) {
            request.addHeader(IDENTITY, identity);
        }

        assertThat(interceptor.preHandle(request, response, HANDLER), is(false));
        assertThat(response.getStatus(), is(401));
        verifyNoInteractions(internalUserInterceptor, tokenPermissionsInterceptor, userProfileInterceptor,
            acspAssociationsInterceptor);
    }

    @Test
    void shouldRejectOAuth2RequestWhenTokenPermissionsInterceptorRejects() throws Exception {
        setOAuth2Identity();
        when(tokenPermissionsInterceptor.preHandle(request, response, HANDLER)).thenReturn(false);

        assertThat(interceptor.preHandle(request, response, HANDLER), is(false));
        verifyNoInteractions(internalUserInterceptor, userProfileInterceptor, acspAssociationsInterceptor);
    }

    @Test
    void shouldRejectAndCleanUpWhenUserProfilePermissionIsMissing() throws Exception {
        setOAuth2Identity();
        when(tokenPermissionsInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        when(userProfileInterceptor.preHandle(request, response, HANDLER)).thenReturn(false);

        assertThat(interceptor.preHandle(request, response, HANDLER), is(false));
        verify(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);
        verifyNoInteractions(internalUserInterceptor, acspAssociationsInterceptor);
    }

    @Test
    void shouldRejectAndCleanUpWhenAcspAssociationsPermissionIsMissing() throws Exception {
        setOAuth2Identity();
        when(tokenPermissionsInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        when(userProfileInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        when(acspAssociationsInterceptor.preHandle(request, response, HANDLER)).thenReturn(false);

        assertThat(interceptor.preHandle(request, response, HANDLER), is(false));
        verify(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);
        verifyNoInteractions(internalUserInterceptor);
    }

    @Test
    void shouldAllowAndCleanUpAfterCompletionWhenOAuth2PermissionsAreGranted() throws Exception {
        setOAuth2Identity();
        when(tokenPermissionsInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        when(userProfileInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        when(acspAssociationsInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);

        assertThat(interceptor.preHandle(request, response, HANDLER), is(true));
        verify(tokenPermissionsInterceptor, never()).postHandle(request, response, HANDLER, null);
        interceptor.afterCompletion(request, response, HANDLER, null);

        verify(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);
        verifyNoInteractions(internalUserInterceptor);
    }

    @Test
    void shouldCleanUpOAuth2PermissionsWhenHandlerFails() throws Exception {
        setOAuth2Identity();

        interceptor.afterCompletion(request, response, HANDLER, new IllegalStateException("handler failed"));

        verify(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);
        verifyNoInteractions(internalUserInterceptor, userProfileInterceptor, acspAssociationsInterceptor);
    }

    @Test
    void shouldNotCleanUpOAuth2PermissionsWhenApiKeyRequestCompletes() throws Exception {
        request.addHeader(IDENTITY_TYPE, "key");

        interceptor.afterCompletion(request, response, HANDLER, null);

        verifyNoInteractions(tokenPermissionsInterceptor, internalUserInterceptor, userProfileInterceptor,
            acspAssociationsInterceptor);
    }

    @Test
    void shouldPropagateTokenPermissionFailureWhenOAuth2RequestIsProcessed() throws Exception {
        setOAuth2Identity();
        final var failure = new IllegalStateException("Token permission processing failed");
        when(tokenPermissionsInterceptor.preHandle(request, response, HANDLER)).thenThrow(failure);

        final var exception = assertThrows(IllegalStateException.class,
            () -> interceptor.preHandle(request, response, HANDLER));

        assertThat(exception, is(sameInstance(failure)));
        verifyNoInteractions(internalUserInterceptor, userProfileInterceptor, acspAssociationsInterceptor);
    }

    @Test
    void shouldCleanUpAndPropagateFailureWhenUserProfilePermissionCheckThrows() throws Exception {
        setOAuth2Identity();
        when(tokenPermissionsInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        final var failure = new IllegalStateException("Permission check failed");
        when(userProfileInterceptor.preHandle(request, response, HANDLER)).thenThrow(failure);

        final var exception = assertThrows(IllegalStateException.class,
            () -> interceptor.preHandle(request, response, HANDLER));

        assertThat(exception, is(sameInstance(failure)));
        verify(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);
        verifyNoInteractions(internalUserInterceptor, acspAssociationsInterceptor);
    }

    @Test
    void shouldCleanUpAndPropagateFailureWhenAcspAssociationsPermissionCheckThrows() throws Exception {
        setOAuth2Identity();
        when(tokenPermissionsInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        when(userProfileInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        final var failure = new IllegalStateException("ACSP permission check failed");
        when(acspAssociationsInterceptor.preHandle(request, response, HANDLER)).thenThrow(failure);

        final var exception = assertThrows(IllegalStateException.class,
            () -> interceptor.preHandle(request, response, HANDLER));

        assertThat(exception, is(sameInstance(failure)));
        verify(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);
        verifyNoInteractions(internalUserInterceptor);
    }

    @Test
    void shouldPreservePermissionFailureWhenCleanupAlsoThrows() throws Exception {
        setOAuth2Identity();
        when(tokenPermissionsInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        final var failure = new IllegalStateException("Permission check failed");
        final var cleanupFailure = new IllegalStateException("Token permission cleanup failed");
        when(userProfileInterceptor.preHandle(request, response, HANDLER)).thenThrow(failure);
        doThrow(cleanupFailure).when(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);

        final var exception = assertThrows(IllegalStateException.class,
            () -> interceptor.preHandle(request, response, HANDLER));

        assertThat(exception, is(sameInstance(failure)));
        assertThat(exception.getSuppressed(), is(arrayContaining(sameInstance(cleanupFailure))));
        verify(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);
        verifyNoInteractions(internalUserInterceptor, acspAssociationsInterceptor);
    }

    @Test
    void shouldPreservePermissionFailureWhenCleanupThrowsCheckedException() throws Exception {
        setOAuth2Identity();
        when(tokenPermissionsInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        final var failure = new IllegalStateException("Permission check failed");
        final var cleanupFailure = new IOException("Token permission cleanup failed");
        when(userProfileInterceptor.preHandle(request, response, HANDLER)).thenThrow(failure);
        doThrow(cleanupFailure).when(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);

        final var exception = assertThrows(IllegalStateException.class,
            () -> interceptor.preHandle(request, response, HANDLER));

        assertThat(exception, is(sameInstance(failure)));
        assertThat(exception.getSuppressed(), is(arrayContaining(sameInstance(cleanupFailure))));
        verify(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);
        verifyNoInteractions(internalUserInterceptor, acspAssociationsInterceptor);
    }

    @Test
    void shouldCleanUpAndPropagateErrorWhenPermissionCheckFails() throws Exception {
        setOAuth2Identity();
        when(tokenPermissionsInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        final var failure = new AssertionError("Permission check failed");
        when(userProfileInterceptor.preHandle(request, response, HANDLER)).thenThrow(failure);

        final var error = assertThrows(AssertionError.class,
            () -> interceptor.preHandle(request, response, HANDLER));

        assertThat(error, is(sameInstance(failure)));
        verify(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);
        verifyNoInteractions(internalUserInterceptor, acspAssociationsInterceptor);
    }

    @Test
    void shouldPropagateCleanupFailureWhenOAuth2AuthorisationIsDenied() throws Exception {
        setOAuth2Identity();
        when(tokenPermissionsInterceptor.preHandle(request, response, HANDLER)).thenReturn(true);
        when(userProfileInterceptor.preHandle(request, response, HANDLER)).thenReturn(false);
        final var failure = new IllegalStateException("Token permission cleanup failed");
        doThrow(failure).when(tokenPermissionsInterceptor).postHandle(request, response, HANDLER, null);

        final var exception = assertThrows(IllegalStateException.class,
            () -> interceptor.preHandle(request, response, HANDLER));

        assertThat(exception, is(sameInstance(failure)));
        verifyNoInteractions(internalUserInterceptor, acspAssociationsInterceptor);
    }

    private void setOAuth2Identity() {
        request.addHeader(IDENTITY_TYPE, "oauth2");
        request.addHeader(IDENTITY, "user-id");
    }
}
