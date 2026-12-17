package uk.gov.companieshouse.presentersapi.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import uk.gov.companieshouse.presentersapi.config.ResponseEntityFactoryConfig;
import uk.gov.companieshouse.presentersapi.data.bimaps.FormGroupFormTypeBiMap;
import uk.gov.companieshouse.presentersapi.data.enums.AssociationStatementType;
import uk.gov.companieshouse.presentersapi.data.enums.DataObjectType;
import uk.gov.companieshouse.presentersapi.guard.FormTypeGuard;
import uk.gov.companieshouse.presentersapi.service.PresenterValidationService;

@ExtendWith(MockitoExtension.class)
class PresenterValidationRequestMvcTest {

    @Mock
    private PresenterValidationService presenterValidationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        final var controller = new PresenterValidationControllerImpl(
            presenterValidationService,
            new ResponseEntityFactoryConfig().createResponseFactory(),
            new FormTypeGuard(new FormGroupFormTypeBiMap(Map.of())));
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    static Stream<Arguments> deficientRequests() {
        final var statement = AssociationStatementType.ACSP_STATEMENT.code();
        final var dataType = DataObjectType.PERSONAL_CODE.code();
        return Stream.of(
            Arguments.of("{}", """
                {
                    "form_type": "",
                    "statement_ids": [],
                    "data_types": []
                }
                """),
            Arguments.of("""
                {
                    "statement_ids": [],
                    "data_types": []
                }
                """, """
                {
                    "form_type": "",
                    "statement_ids": [],
                    "data_types": []
                }
                """),
            Arguments.of("""
                {
                    "statement_ids": ["%s"],
                    "data_types": ["%s"]
                }
                """.formatted(statement, dataType), """
                {
                    "form_type": "",
                    "statement_ids": ["%s"],
                    "data_types": ["%s"]
                }
                """.formatted(statement, dataType)),
            Arguments.of("""
                {
                    "form_type": null,
                    "statement_ids": null,
                    "data_types": null
                }
                """, """
                {
                    "form_type": "",
                    "statement_ids": [],
                    "data_types": []
                }
                """),
            Arguments.of("""
                {
                    "form_type": null,
                    "statement_ids": ["unknown"],
                    "data_types": ["unknown"]
                }
                """, """
                {
                    "form_type": "",
                    "statement_ids": ["unknown"],
                    "data_types": ["unknown"]
                }
                """),
            Arguments.of("""
                {
                    "form_type": "AD01",
                    "data_types": ["%s"]
                }
                """.formatted(dataType), """
                {
                    "form_type": "AD01",
                    "statement_ids": [],
                    "data_types": ["%s"]
                }
                """.formatted(dataType)),
            Arguments.of("""
                {
                    "form_type": "AD01",
                    "statement_ids": null,
                    "data_types": ["%s"]
                }
                """.formatted(dataType), """
                {
                    "form_type": "AD01",
                    "statement_ids": [],
                    "data_types": ["%s"]
                }
                """.formatted(dataType)),
            Arguments.of("""
                {
                    "form_type": "AD01",
                    "statement_ids": ["%s"]
                }
                """.formatted(statement), """
                {
                    "form_type": "AD01",
                    "statement_ids": ["%s"],
                    "data_types": []
                }
                """.formatted(statement)),
            Arguments.of("""
                {
                    "form_type": "AD01",
                    "statement_ids": ["%s"],
                    "data_types": null
                }
                """.formatted(statement), """
                {
                    "form_type": "AD01",
                    "statement_ids": ["%s"],
                    "data_types": []
                }
                """.formatted(statement)));
    }

    @ParameterizedTest
    @MethodSource("deficientRequests")
    void shouldReturnGuardErrorsWhenRequiredPropertiesAreMissingOrNull(
        final String request, final String equivalentGuardRequest) throws Exception {
        final var expected = mockMvc.perform(post("/presenters/validation")
                .contentType("application/json").content(equivalentGuardRequest))
            .andExpect(status().isBadRequest())
            .andReturn().getResponse().getContentAsString();

        mockMvc.perform(post("/presenters/validation")
                .contentType("application/json").content(request))
            .andExpect(status().isBadRequest())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(content().json(expected));

        verifyNoInteractions(presenterValidationService);
    }

    @Test
    void shouldReturnAllRequiredErrorsWhenRequestHasNoProperties() throws Exception {
        mockMvc.perform(post("/presenters/validation").contentType("application/json").content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(content().json("""
                {"errors":[
                  {"error":"Form type is required","location":"$.form_type",
                   "location_type":"request-body","type":"ch:validation"},
                  {"error":"No Statement Types have been supplied","location":"$.statement_ids",
                   "location_type":"request-body","type":"ch:validation"},
                  {"error":"No Data Object Types have been supplied","location":"$.data_types",
                   "location_type":"request-body","type":"ch:validation"}
                ]}
                """));
        verifyNoInteractions(presenterValidationService);
    }

}
