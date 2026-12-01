package uk.gov.companieshouse.presentersapi.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import uk.gov.companieshouse.api.presenters.model.Exempt;
import uk.gov.companieshouse.presentersapi.config.ResponseEntityFactoryConfig;
import uk.gov.companieshouse.presentersapi.service.ExemptUserService;
import uk.gov.companieshouse.service.ServiceResult;
import uk.gov.companieshouse.service.rest.response.PluggableResponseEntityFactory;

@ExtendWith(MockitoExtension.class)
class ExemptUsersControllerImplTest {

    @Mock
    private ExemptUserService exemptUserService;

    private ExemptUsersControllerImpl controller;

    private final PluggableResponseEntityFactory responseEntityFactory =
        new ResponseEntityFactoryConfig().createResponseFactory();

    @BeforeEach
    void setUp() {
        controller = new ExemptUsersControllerImpl(responseEntityFactory, exemptUserService);
    }

    @Test
    void shouldReturnExemptUserDetailsWhenUserExists() {
        final var exempt = new Exempt();
        exempt.setEmail("test@example.com");
        exempt.setName("test exempt");
        exempt.setOrganisationName("Exempt User Ltd");
        when(exemptUserService.getExemptUserDetails("test@example.com")).thenReturn(ServiceResult.found(exempt));

        final var response = controller.getExemptUserDetails("test@example.com");

        assertNotNull(response.getBody());
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("test@example.com", response.getBody().getSuccessBody().getEmail());
        assertEquals("test exempt", response.getBody().getSuccessBody().getName());
        assertEquals("Exempt User Ltd", response.getBody().getSuccessBody().getOrganisationName());
        verify(exemptUserService).getExemptUserDetails("test@example.com");
    }

    @Test
    void shouldReturnNotFoundWhenUserDoesNotExist() {
        when(exemptUserService.getExemptUserDetails("missing@example.com")).thenReturn(ServiceResult.notFound());

        final var response = controller.getExemptUserDetails("missing@example.com");

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }
}
