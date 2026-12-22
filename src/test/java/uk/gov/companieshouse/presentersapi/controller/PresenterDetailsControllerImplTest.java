package uk.gov.companieshouse.presentersapi.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import uk.gov.companieshouse.api.presenters.model.Exempt;
import uk.gov.companieshouse.api.presenters.model.PresenterDetails;
import uk.gov.companieshouse.presentersapi.config.ResponseEntityFactoryConfig;
import uk.gov.companieshouse.presentersapi.data.bimaps.FormGroupFormTypeBiMap;
import uk.gov.companieshouse.presentersapi.data.enums.FormType;
import uk.gov.companieshouse.presentersapi.data.enums.PresenterType;
import uk.gov.companieshouse.presentersapi.guard.FormTypeGuard;
import uk.gov.companieshouse.presentersapi.guard.PresenterTypeGuard;
import uk.gov.companieshouse.presentersapi.service.PresenterDetailsService;
import uk.gov.companieshouse.service.ServiceResult;
import uk.gov.companieshouse.service.rest.err.Err;
import uk.gov.companieshouse.service.rest.err.Errors;
import uk.gov.companieshouse.service.rest.response.PluggableResponseEntityFactory;

@ExtendWith(MockitoExtension.class)
@DisplayName("PresenterDetailsControllerImpl tests")
class PresenterDetailsControllerImplTest {

    @Mock
    private PresenterDetailsService presenterDetailsService;

    private PresenterDetailsControllerImpl controller;

    private PresenterDetails testPresenterDetails;

    private final PluggableResponseEntityFactory responseEntityFactory =
        new ResponseEntityFactoryConfig().createResponseFactory();

    @BeforeEach
    void setUp() {
        final var request = new MockHttpServletRequest();
        request.addHeader("ERIC-Identity", "user123");
        request.addHeader("ERIC-Identity-Type", "oauth2");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        final var testExempt = new Exempt();
        testExempt.setOrganisationName("Test Organisation");
        testExempt.setName("Test Presenter");
        testExempt.setEmail("test@example.com");

        testPresenterDetails = new PresenterDetails();
        testPresenterDetails.setStatements(List.of("exempt-statement", "delivery-on-behalf-of-firm"));
        testPresenterDetails.setExempt(testExempt);
        final var formTypeGuard = new FormTypeGuard(new FormGroupFormTypeBiMap(Map.of()));
        controller = new PresenterDetailsControllerImpl(
            presenterDetailsService, responseEntityFactory, formTypeGuard, new PresenterTypeGuard());
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("should return presenter details with HTTP 200")
    void testGetPresenterDetailsSuccess() {
        final var userId = "user123";
        final var formType = "AD01";
        final var presenterType = PresenterType.OFFICER_EMPLOYEE;

        when(presenterDetailsService.getPresenterDetails(userId, FormType.AD01, presenterType))
            .thenReturn(ServiceResult.found(testPresenterDetails));

        final var response = controller.getPresenterDetails(formType, presenterType.code());

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(2, response.getBody().getSuccessBody().getStatements().size());
        assertNotNull(response.getBody().getSuccessBody().getExempt());

        verify(presenterDetailsService, times(1))
            .getPresenterDetails(userId, FormType.AD01, presenterType);
    }

    @Test
    @DisplayName("should pass userId, formType, and presenterType parameters to service")
    void testParametersPassedToService() {
        final var userId = "user456";
        final var request = new MockHttpServletRequest();
        request.addHeader("ERIC-Identity", userId);
        request.addHeader("ERIC-Identity-Type", "oauth2");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        final var formType = "AD01";
        final var presenterType = PresenterType.OFFICER_EMPLOYEE;

        when(presenterDetailsService.getPresenterDetails(userId, FormType.AD01, presenterType))
            .thenReturn(ServiceResult.found(testPresenterDetails));

        controller.getPresenterDetails(formType, presenterType.code());

        verify(presenterDetailsService).getPresenterDetails(userId, FormType.AD01, presenterType);
    }

    @Test
    @DisplayName("should return HTTP 400 and not call the service when form type is invalid")
    void shouldRejectInvalidFormTypeBeforeCallingService() {
        final var response = controller.getPresenterDetails("unknown-form", "officer-employee");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        verifyNoInteractions(presenterDetailsService);
    }

    @Test
    @DisplayName("should return HTTP 400 and not call the service when presenter type is invalid")
    void shouldRejectInvalidPresenterTypeBeforeCallingService() {
        final var response = controller.getPresenterDetails("AD01", "unknown-presenter");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        verifyNoInteractions(presenterDetailsService);
    }

    @Test
    @DisplayName("should return HTTP 400 and not call the service when presenter type is missing")
    void shouldRejectMissingPresenterTypeBeforeCallingService() {
        final var response = controller.getPresenterDetails("AD01", null);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        verifyNoInteractions(presenterDetailsService);
    }

    @Test
    @DisplayName("should combine form and presenter type validation errors")
    void shouldCombineGuardErrorsBeforeCallingService() {
        final var response = controller.getPresenterDetails("unknown-form", "unknown-presenter");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(2, response.getBody().getErrorBody().size());
        verifyNoInteractions(presenterDetailsService);
    }

    @Test
    @DisplayName("should return HTTP 422 when the service reports an ineligible presenter")
    void shouldReturnUnprocessableWhenPresenterIsIneligible() {
        final var errors = new Errors(Err.invalidQueryParameterBuilderWithLocation("presenter_type")
            .withError("User is not exempt")
            .build());
        when(presenterDetailsService.getPresenterDetails(
            "user123", FormType.AD01, PresenterType.OFFICER_EMPLOYEE))
            .thenReturn(ServiceResult.unprocessable(errors));

        final var response = controller.getPresenterDetails("AD01", PresenterType.OFFICER_EMPLOYEE.code());

        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(errors, response.getBody().getErrorBody());
    }
}
