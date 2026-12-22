package uk.gov.companieshouse.presentersapi.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.api.client.http.HttpHeaders;
import com.google.api.client.http.HttpResponseException;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import uk.gov.companieshouse.api.InternalApiClient;
import uk.gov.companieshouse.api.error.ApiErrorResponseException;
import uk.gov.companieshouse.api.handler.identityverification.PrivateIdentityVerificationResourceHandler;
import uk.gov.companieshouse.api.handler.identityverification.request.PrivateFindIdentityByUserIdGet;
import uk.gov.companieshouse.api.handler.identityverification.request.PrivateFindUvidsByIdentityIdGet;
import uk.gov.companieshouse.api.handler.exception.URIValidationException;
import uk.gov.companieshouse.api.identityverification.model.Identity;
import uk.gov.companieshouse.api.identityverification.model.Uvid;
import uk.gov.companieshouse.api.model.ApiResponse;
import uk.gov.companieshouse.api.model.identityverification.PrivateUvidListApi;
import uk.gov.companieshouse.logging.Logger;
import uk.gov.companieshouse.presentersapi.client.InternalApiClientFactory;
import uk.gov.companieshouse.presentersapi.exception.PresenterNotVerifiedException;
import uk.gov.companieshouse.sdk.manager.ApiSdkManager;

class IdentityVerificationServiceImplTest {

    private static final String INTERNAL_API_URL = "http://api.chs.local:4001";

    private static IdentityVerificationServiceImpl newService() {
        return new IdentityVerificationServiceImpl(
                new InternalApiClientFactory(INTERNAL_API_URL, "http://account.chs.local:4001"), mock(Logger.class));
    }

    @Test
    void getsIdentityByUserId() throws Exception {
        InternalApiClient apiClient = mock(InternalApiClient.class);
        PrivateIdentityVerificationResourceHandler handler =
                mock(PrivateIdentityVerificationResourceHandler.class);
        PrivateFindIdentityByUserIdGet request = mock(PrivateFindIdentityByUserIdGet.class);
        Identity expectedIdentity = new Identity();
        ApiResponse<Identity> response = new ApiResponse<>(200, Map.of(), expectedIdentity);

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findIdentityByUserId("/verification/identities", "user-123"))
                .thenReturn(request);
        when(request.execute()).thenReturn(response);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK)
                    .thenReturn(apiClient);

            IdentityVerificationServiceImpl service = newService();

            Identity identity = service.getIdentityByUserId("user-123");

            assertThat(identity).isSameAs(expectedIdentity);
            verify(apiClient).setInternalBasePath(INTERNAL_API_URL);
            verify(handler).findIdentityByUserId("/verification/identities", "user-123");
        }
    }

    @Test
    void shouldPreserveSdkStatusWhenIdentityRequestHasTransportFailure() throws Exception {
        final var apiClient = mock(InternalApiClient.class);
        final var handler = mock(PrivateIdentityVerificationResourceHandler.class);
        final var request = mock(PrivateFindIdentityByUserIdGet.class);

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findIdentityByUserId("/verification/identities", "user-123"))
                .thenReturn(request);
        final var transportException = ApiErrorResponseException.fromIOException(
                new IOException("Connection timed out"));
        when(request.execute()).thenThrow(transportException);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK).thenReturn(apiClient);
            IdentityVerificationServiceImpl service = newService();

            assertThatThrownBy(() -> service.getIdentityByUserId("user-123"))
                    .isInstanceOfSatisfying(ResponseStatusException.class, exception ->
                            assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR))
                    .hasCause(transportException);
        }
    }

    @Test
    void preservesIdentityDownstreamHttpStatus() throws Exception {
        InternalApiClient apiClient = mock(InternalApiClient.class);
        PrivateIdentityVerificationResourceHandler handler =
                mock(PrivateIdentityVerificationResourceHandler.class);
        PrivateFindIdentityByUserIdGet request = mock(PrivateFindIdentityByUserIdGet.class);
        ApiErrorResponseException downstreamException = new ApiErrorResponseException(
                new HttpResponseException.Builder(401, "Unauthorized", new HttpHeaders()));

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findIdentityByUserId("/verification/identities", "user-123"))
                .thenReturn(request);
        when(request.execute()).thenThrow(downstreamException);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK)
                    .thenReturn(apiClient);
            IdentityVerificationServiceImpl service = newService();

            assertThatThrownBy(() -> service.getIdentityByUserId("user-123"))
                    .isInstanceOfSatisfying(ResponseStatusException.class, exception ->
                            assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        }
    }

    @Test
    void treatsMissingIdentityAsUnverified() throws Exception {
        final var apiClient = mock(InternalApiClient.class);
        final var handler = mock(PrivateIdentityVerificationResourceHandler.class);
        final var request = mock(PrivateFindIdentityByUserIdGet.class);
        final var downstreamException = new ApiErrorResponseException(
                new HttpResponseException.Builder(404, "Not Found", new HttpHeaders()));

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findIdentityByUserId("/verification/identities", "user-123"))
                .thenReturn(request);
        when(request.execute()).thenThrow(downstreamException);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK).thenReturn(apiClient);
            final var service = newService();

            assertThatThrownBy(() -> service.getIdentityByUserId("user-123"))
                    .isInstanceOf(PresenterNotVerifiedException.class)
                    .hasMessage("User has not completed their identity verification");
        }
    }

    @Test
    void propagatesIdentityUriValidationFailures() throws Exception {
        InternalApiClient apiClient = mock(InternalApiClient.class);
        PrivateIdentityVerificationResourceHandler handler =
                mock(PrivateIdentityVerificationResourceHandler.class);
        PrivateFindIdentityByUserIdGet request = mock(PrivateFindIdentityByUserIdGet.class);
        URIValidationException uriException = mock(URIValidationException.class);

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findIdentityByUserId("/verification/identities", "user-123"))
                .thenReturn(request);
        when(request.execute()).thenThrow(uriException);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK)
                    .thenReturn(apiClient);
            IdentityVerificationServiceImpl service = newService();

            assertThatThrownBy(() -> service.getIdentityByUserId("user-123"))
                    .isSameAs(uriException);
        }
    }

    @Test
    void getsTheActiveUvidByIdentityId() throws Exception {
        InternalApiClient apiClient = mock(InternalApiClient.class);
        PrivateIdentityVerificationResourceHandler handler =
                mock(PrivateIdentityVerificationResourceHandler.class);
        PrivateFindUvidsByIdentityIdGet request = mock(PrivateFindUvidsByIdentityIdGet.class);

        Uvid expectedUvid = new Uvid();
        expectedUvid.setUvid("11111-111");
        ApiResponse<PrivateUvidListApi> response = new ApiResponse<>(
                200, Map.of(), new PrivateUvidListApi(List.of(expectedUvid)));

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findUvidsByIdentityId(
                "/verification/identities/identity-123/uvids", true)).thenReturn(request);
        when(request.execute()).thenReturn(response);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK)
                    .thenReturn(apiClient);

            IdentityVerificationServiceImpl service = newService();

            Uvid uvid = service.getActiveUvidByIdentityId(
                    "identity-123");

            assertThat(uvid).isSameAs(expectedUvid);
            verify(apiClient).setInternalBasePath(INTERNAL_API_URL);
            verify(handler).findUvidsByIdentityId(
                    "/verification/identities/identity-123/uvids", true);
        }
    }

    @Test
    void shouldPreserveSdkStatusWhenUvidRequestHasTransportFailure() throws Exception {
        final var apiClient = mock(InternalApiClient.class);
        final var handler = mock(PrivateIdentityVerificationResourceHandler.class);
        final var request = mock(PrivateFindUvidsByIdentityIdGet.class);

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findUvidsByIdentityId(
                "/verification/identities/identity-123/uvids", true)).thenReturn(request);
        final var transportException = ApiErrorResponseException.fromIOException(
                new IOException("Connection timed out"));
        when(request.execute()).thenThrow(transportException);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK).thenReturn(apiClient);
            IdentityVerificationServiceImpl service = newService();

            assertThatThrownBy(() -> service.getActiveUvidByIdentityId(
                    "identity-123"))
                    .isInstanceOfSatisfying(ResponseStatusException.class, exception ->
                            assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR))
                    .hasCause(transportException);
        }
    }

    @Test
    void preservesDownstreamHttpStatus() throws Exception {
        InternalApiClient apiClient = mock(InternalApiClient.class);
        PrivateIdentityVerificationResourceHandler handler =
                mock(PrivateIdentityVerificationResourceHandler.class);
        PrivateFindUvidsByIdentityIdGet request = mock(PrivateFindUvidsByIdentityIdGet.class);
        ApiErrorResponseException downstreamException = new ApiErrorResponseException(
                new HttpResponseException.Builder(401, "Unauthorized", new HttpHeaders()));

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findUvidsByIdentityId(
                "/verification/identities/identity-123/uvids", true)).thenReturn(request);
        when(request.execute()).thenThrow(downstreamException);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK)
                    .thenReturn(apiClient);
            IdentityVerificationServiceImpl service = newService();

            assertThatThrownBy(() -> service.getActiveUvidByIdentityId("identity-123"))
                    .isInstanceOfSatisfying(ResponseStatusException.class, exception ->
                            assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        }
    }

    @Test
    void treatsMissingActiveUvidAsExpiredPersonalCode() throws Exception {
        final var apiClient = mock(InternalApiClient.class);
        final var handler = mock(PrivateIdentityVerificationResourceHandler.class);
        final var request = mock(PrivateFindUvidsByIdentityIdGet.class);
        final var downstreamException = new ApiErrorResponseException(
                new HttpResponseException.Builder(404, "Not Found", new HttpHeaders()));

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findUvidsByIdentityId(
                "/verification/identities/identity-123/uvids", true)).thenReturn(request);
        when(request.execute()).thenThrow(downstreamException);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK).thenReturn(apiClient);
            final var service = newService();

            assertThatThrownBy(() -> service.getActiveUvidByIdentityId("identity-123"))
                    .isInstanceOf(PresenterNotVerifiedException.class)
                    .hasMessage("User does not have an active personal code");
        }
    }

    @Test
    void returnsBadGatewayWhenActiveUvidListIsNull() throws Exception {
        assertActiveUvidListReturnsStatus(null, HttpStatus.BAD_GATEWAY);
    }

    @Test
    void shouldReturnBadGatewayWhenUvidResponsePayloadIsNull() throws Exception {
        final var apiClient = mock(InternalApiClient.class);
        final var handler = mock(PrivateIdentityVerificationResourceHandler.class);
        final var request = mock(PrivateFindUvidsByIdentityIdGet.class);
        final var response = new ApiResponse<PrivateUvidListApi>(200, Map.of(), null);

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findUvidsByIdentityId(
                "/verification/identities/identity-123/uvids", true)).thenReturn(request);
        when(request.execute()).thenReturn(response);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK).thenReturn(apiClient);
            final var service = newService();

            final var exception = assertThrows(ResponseStatusException.class,
                    () -> service.getActiveUvidByIdentityId("identity-123"));
            assertThat(exception.getStatusCode(), is(HttpStatus.BAD_GATEWAY));
            assertThat(exception.getReason(), is("Identity-verification returned incomplete personal code details"));
        }
    }

    @Test
    void treatsEmptyActiveUvidListAsExpiredPersonalCode() throws Exception {
        assertActiveUvidListReturnsUnverified(List.of());
    }

    @Test
    void returnsInternalServerErrorWhenMultipleActiveUvidsAreFound() throws Exception {
        assertActiveUvidListReturnsStatus(
                List.of(new Uvid(), new Uvid()), HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void propagatesUvidUriValidationFailures() throws Exception {
        InternalApiClient apiClient = mock(InternalApiClient.class);
        PrivateIdentityVerificationResourceHandler handler =
                mock(PrivateIdentityVerificationResourceHandler.class);
        PrivateFindUvidsByIdentityIdGet request = mock(PrivateFindUvidsByIdentityIdGet.class);
        URIValidationException uriException = mock(URIValidationException.class);

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findUvidsByIdentityId(
                "/verification/identities/identity-123/uvids", true)).thenReturn(request);
        when(request.execute()).thenThrow(uriException);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK)
                    .thenReturn(apiClient);
            IdentityVerificationServiceImpl service = newService();

            assertThatThrownBy(() -> service.getActiveUvidByIdentityId("identity-123"))
                    .isSameAs(uriException);
        }
    }

    private void assertActiveUvidListReturnsStatus(final List<Uvid> activeUvids, final HttpStatus expectedStatus)
            throws Exception {
        InternalApiClient apiClient = mock(InternalApiClient.class);
        PrivateIdentityVerificationResourceHandler handler =
                mock(PrivateIdentityVerificationResourceHandler.class);
        PrivateFindUvidsByIdentityIdGet request = mock(PrivateFindUvidsByIdentityIdGet.class);
        ApiResponse<PrivateUvidListApi> response = new ApiResponse<>(
                200, Map.of(), new PrivateUvidListApi(activeUvids));

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findUvidsByIdentityId(
                "/verification/identities/identity-123/uvids", true)).thenReturn(request);
        when(request.execute()).thenReturn(response);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK)
                    .thenReturn(apiClient);
            IdentityVerificationServiceImpl service = newService();

            assertThatThrownBy(() -> service.getActiveUvidByIdentityId("identity-123"))
                    .isInstanceOfSatisfying(ResponseStatusException.class, exception ->
                            assertThat(exception.getStatusCode()).isEqualTo(expectedStatus));
        }
    }

    private void assertActiveUvidListReturnsUnverified(final List<Uvid> activeUvids) throws Exception {
        final var apiClient = mock(InternalApiClient.class);
        final var handler = mock(PrivateIdentityVerificationResourceHandler.class);
        final var request = mock(PrivateFindUvidsByIdentityIdGet.class);
        final var response = new ApiResponse<>(
                200, Map.of(), new PrivateUvidListApi(activeUvids));

        when(apiClient.privateIdentityVerificationResourceHandler()).thenReturn(handler);
        when(handler.findUvidsByIdentityId(
                "/verification/identities/identity-123/uvids", true)).thenReturn(request);
        when(request.execute()).thenReturn(response);

        try (MockedStatic<ApiSdkManager> sdkManager = mockStatic(ApiSdkManager.class)) {
            sdkManager.when(ApiSdkManager::getInternalSDK).thenReturn(apiClient);
            final var service = newService();

            assertThatThrownBy(() -> service.getActiveUvidByIdentityId("identity-123"))
                    .isInstanceOf(PresenterNotVerifiedException.class)
                    .hasMessage("User does not have an active personal code");
        }
    }

}
