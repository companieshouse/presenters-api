package uk.gov.companieshouse.presentersapi;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.CoreMatchers.sameInstance;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import uk.gov.companieshouse.presentersapi.testutils.MockExemptUserRepository;
import uk.gov.companieshouse.api.interceptor.InternalUserInterceptor;
import uk.gov.companieshouse.api.interceptor.MappablePermissionsInterceptor;
import uk.gov.companieshouse.api.interceptor.TokenPermissionsInterceptor;
import uk.gov.companieshouse.api.util.security.AuthorisationUtil;
import uk.gov.companieshouse.logging.Logger;
import uk.gov.companieshouse.presentersapi.interceptor.RequestLoggingInterceptor;
import uk.gov.companieshouse.presentersapi.interceptor.InternalOrOAuth2AuthorisationInterceptor;

@MockExemptUserRepository
@SpringBootTest(properties = "feature.endpoints-enabled=true")
class PresentersApiApplicationIT {

    @Autowired
    private RequestLoggingInterceptor requestLoggingInterceptor;

    @Autowired
    private TokenPermissionsInterceptor tokenPermissionsInterceptor;

    @Autowired
    @Qualifier("chsUserProfileInterceptor")
    private MappablePermissionsInterceptor userProfileInterceptor;

    @Autowired
    @Qualifier("chsAcspAssociationsInterceptor")
    private MappablePermissionsInterceptor acspAssociationsInterceptor;

    @Autowired
    private Logger logger;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private InternalOrOAuth2AuthorisationInterceptor internalOrOAuth2AuthorisationInterceptor;

    @Test
    void shouldInjectLoggingConfigLoggerWhenRequestLoggingInterceptorCreated() {
        final var injectedLogger = ReflectionTestUtils.getField(requestLoggingInterceptor, "logger");

        assertThat("Interceptor should use the singleton Logger bean from LoggingConfig",
            injectedLogger, is(sameInstance(logger)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/presenters/presenter-types", "/presenters/presenter-details"})
    void shouldApplyLoggingAndPermissionInterceptorsInOrderWhenPresenterRequestHandled(
        final String path
    ) throws Exception {
        final var request = new MockHttpServletRequest("GET", path);

        assertThat("Presenter requests should use logging and permission beans in order, without internal-user validation",
            applicationInterceptorsFor(request), is(List.of(
                requestLoggingInterceptor,
                tokenPermissionsInterceptor,
                userProfileInterceptor,
                acspAssociationsInterceptor
            )));
    }

    @Test
    void shouldApplyLoggingAndPermissionInterceptorsInOrderToValidationRequests() throws Exception {
        final var request = new MockHttpServletRequest("POST", "/presenters/validation");
        request.setContentType("application/json");

        assertThat("Validation requests should use the logging interceptor and the alternative authorisation interceptor",
            applicationInterceptorsFor(request), is(List.of(
                requestLoggingInterceptor, internalOrOAuth2AuthorisationInterceptor
            )));
    }

    @ParameterizedTest
    @MethodSource("validationCredentials")
    void shouldEnforceAlternativeAuthorisationForValidationRequests(
        final String identity,
        final String identityType,
        final String roles,
        final String permissions,
        final int expectedStatus
    ) throws Exception {
        final var request = post("/presenters/validation")
            .contentType("application/json")
            .content("{}");
        if (identity != null) {
            request.header("ERIC-Identity", identity);
        }
        if (identityType != null) {
            request.header("ERIC-Identity-Type", identityType);
        }
        if (roles != null) {
            request.header("ERIC-Authorised-Key-Roles", roles);
        }
        if (permissions != null) {
            request.header("ERIC-Authorised-Token-Permissions", permissions);
        }

        MockMvcBuilders.webAppContextSetup(webApplicationContext).build()
            .perform(request)
            .andExpect(status().is(expectedStatus))
            .andExpect(result -> assertThat(AuthorisationUtil.getTokenPermissions(result.getRequest()).isEmpty(), is(true)));
    }

    private static Stream<Arguments> validationCredentials() {
        return Stream.of(
            Arguments.of("internal-client", "key", "*", null, 400),
            Arguments.of("user-id", "oauth2", null, "user_profile=read acsp_associations=read", 400),
            Arguments.of(null, null, null, null, 401),
            Arguments.of("internal-client", "key", null, null, 403),
            Arguments.of("internal-client", "key", null, "user_profile=read acsp_associations=read", 403),
            Arguments.of(null, "key", "*", null, 401),
            Arguments.of("user-id", "oauth2", null, null, 401),
            Arguments.of("user-id", "oauth2", null, "user_profile=read", 401),
            Arguments.of("user-id", "oauth2", null, "acsp_associations=read", 401),
            Arguments.of("user-id", "oauth2", null, "user_profile=write acsp_associations=read", 401),
            Arguments.of("user-id", "oauth2", "*", "user_profile=read", 401),
            Arguments.of("user-id", "unknown", "*", "user_profile=read acsp_associations=read", 403),
            Arguments.of(null, "oauth2", null, "user_profile=read acsp_associations=read", 401),
            Arguments.of(" ", "oauth2", null, "user_profile=read acsp_associations=read", 401)
        );
    }

    @ParameterizedTest
    @CsvSource({
        "internal-client, key, *, ''",
        "user-id, oauth2, '', 'user_profile=read acsp_associations=read'"
    })
    void shouldValidatePresenterDetailsWhenEitherCredentialIsAuthorised(
        final String identity,
        final String identityType,
        final String roles,
        final String permissions
    ) throws Exception {
        final var request = post("/presenters/validation")
            .header("ERIC-Identity", identity)
            .header("ERIC-Identity-Type", identityType)
            .header("ERIC-Authorised-Key-Roles", roles)
            .header("ERIC-Authorised-Token-Permissions", permissions)
            .contentType("application/json")
            .content("""
                {
                  "form_type": "AD01",
                  "data_types": ["personal-code", "name", "date-of-birth"],
                  "statement_ids": ["officer-employee-statement", "delivery-on-behalf-of-firm", "verified-statement"]
                }
                """);

        MockMvcBuilders.webAppContextSetup(webApplicationContext).build()
            .perform(request)
            .andExpect(status().isOk())
            .andExpect(result -> assertThat(AuthorisationUtil.getTokenPermissions(result.getRequest()).isEmpty(), is(true)));
    }

    private List<HandlerInterceptor> applicationInterceptorsFor(final MockHttpServletRequest request) throws Exception {
        final var handlerChain = handlerMapping.getHandler(request);

        assertThat("Controller handler should be found for " + request.getRequestURI(), handlerChain, is(notNullValue()));
        return handlerChain.getInterceptorList().stream()
            .filter(interceptor -> interceptor instanceof RequestLoggingInterceptor
                || interceptor instanceof InternalUserInterceptor
                || interceptor instanceof TokenPermissionsInterceptor
                || interceptor instanceof MappablePermissionsInterceptor
                || interceptor instanceof InternalOrOAuth2AuthorisationInterceptor)
            .toList();
    }
}
