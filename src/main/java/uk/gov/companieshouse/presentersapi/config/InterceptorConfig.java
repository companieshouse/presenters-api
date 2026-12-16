package uk.gov.companieshouse.presentersapi.config;

import org.jspecify.annotations.NonNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import uk.gov.companieshouse.api.interceptor.InternalUserInterceptor;
import uk.gov.companieshouse.api.interceptor.MappablePermissionsInterceptor;
import uk.gov.companieshouse.api.interceptor.PermissionsMapping;
import uk.gov.companieshouse.api.interceptor.TokenPermissionsInterceptor;
import uk.gov.companieshouse.api.util.security.Permission;
import uk.gov.companieshouse.logging.Logger;
import uk.gov.companieshouse.presentersapi.interceptor.RequestLoggingInterceptor;
import uk.gov.companieshouse.presentersapi.interceptor.InternalOrOAuth2AuthorisationInterceptor;

/**
 * Configuration class for setting up interceptors in the application.
 */
@Configuration
public class InterceptorConfig implements WebMvcConfigurer {
    @SuppressWarnings("java:S1075") // Suppress SonarQube warning for hardcoded paths
    private static final String BASE_PATH = "/presenters";
    private static final String VALIDATION_PATH = "%s/validation".formatted(BASE_PATH);
    private static final String PRESENTER_TYPES_PATH = "%s/presenter-types".formatted(BASE_PATH);
    private static final String PRESENTER_DETAILS_PATH = "%s/presenter-details".formatted(BASE_PATH);
    private static final String EXEMPT_USER_PATH = "%s/exempt-user".formatted(BASE_PATH);

    private final Logger logger;

    public InterceptorConfig(final Logger logger) {
        this.logger = logger;
    }

    @Override
    public void addInterceptors(final @NonNull InterceptorRegistry registry) {
        addLoggingInterceptor(registry);
        addInternalUserInterceptor(registry);
        addValidationAuthorisationInterceptor(registry);
        addTokenPermissionsInterceptor(registry);
        addRequestPermissionsInterceptor(registry);
    }

    private void addLoggingInterceptor(final @NonNull InterceptorRegistry registry) {
        registry.addInterceptor(requestLoggingInterceptor())
            .addPathPatterns(BASE_PATH + "/**")
                .order(0);
    }

    private void addInternalUserInterceptor(final @NonNull InterceptorRegistry registry) {
        registry.addInterceptor(internalAppUserInterceptor())
                .addPathPatterns(EXEMPT_USER_PATH)
                .order(1);
    }

    private void addValidationAuthorisationInterceptor(final @NonNull InterceptorRegistry registry) {
        registry.addInterceptor(alternativeAuthorisationInterceptor())
                .addPathPatterns(VALIDATION_PATH)
                .order(1);
    }

    private void addTokenPermissionsInterceptor(final @NonNull InterceptorRegistry registry) {
        registry.addInterceptor(tokenPermissionsInterceptor())
                .addPathPatterns(PRESENTER_TYPES_PATH, PRESENTER_DETAILS_PATH)
                .order(2);
    }

    private void addRequestPermissionsInterceptor(final @NonNull InterceptorRegistry registry) {
        // Both user_profile and acsp_associations permissions are required
        registry
            .addInterceptor(userProfileInterceptor())
            .addPathPatterns(PRESENTER_TYPES_PATH, PRESENTER_DETAILS_PATH)
            .order(3);
        registry
            .addInterceptor(acspAssociationsInterceptor())
            .addPathPatterns(PRESENTER_TYPES_PATH, PRESENTER_DETAILS_PATH)
            .order(4);
    }

    @Bean("chsLoggingInterceptor")
    public @NonNull RequestLoggingInterceptor requestLoggingInterceptor() {
        return new RequestLoggingInterceptor(logger);
    }

    @Bean("chsInternalUserInterceptor")
    public @NonNull InternalUserInterceptor internalAppUserInterceptor() {
        return new InternalUserInterceptor();
    }

    @Bean("chsTokenPermissionsInterceptor")
    public TokenPermissionsInterceptor tokenPermissionsInterceptor() {
        return new TokenPermissionsInterceptor();
    }

    @Bean("chsUserProfileInterceptor")
    public MappablePermissionsInterceptor userProfileInterceptor() {
        return new MappablePermissionsInterceptor(Permission.Key.USER_PROFILE, httpGetWithReadPermissionsMapping());
    }

    @Bean("chsAcspAssociationsInterceptor")
    public MappablePermissionsInterceptor acspAssociationsInterceptor() {
        return new MappablePermissionsInterceptor(Permission.Key.ACSP_ASSOCIATIONS, httpGetWithReadPermissionsMapping());
    }

    @Bean("chsValidationAuthorisationInterceptor")
    public InternalOrOAuth2AuthorisationInterceptor alternativeAuthorisationInterceptor() {
        final var permissionsMapping = httpPostWithReadPermissionsMapping();
        return new InternalOrOAuth2AuthorisationInterceptor(
            internalAppUserInterceptor(),
            tokenPermissionsInterceptor(),
            new MappablePermissionsInterceptor(Permission.Key.USER_PROFILE, permissionsMapping),
            new MappablePermissionsInterceptor(Permission.Key.ACSP_ASSOCIATIONS, permissionsMapping),
            logger
        );
    }

    @Bean("chsHttpGetWithReadPermissionsMapping")
    public @NonNull PermissionsMapping httpGetWithReadPermissionsMapping() {
        return PermissionsMapping
                   .builder()
                   .defaultRequireNone()
                   .mappedRequireAnyOf("GET", Permission.Value.READ)
                   .build();
    }

    @Bean("chsHttpPostWithReadPermissionsMapping")
    public @NonNull PermissionsMapping httpPostWithReadPermissionsMapping() {
        return PermissionsMapping
                   .builder()
                   .defaultRequireNone()
                   .mappedRequireAnyOf("POST", Permission.Value.READ)
                   .build();
    }
}
