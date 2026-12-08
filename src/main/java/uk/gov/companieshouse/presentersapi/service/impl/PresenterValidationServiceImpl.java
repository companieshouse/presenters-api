package uk.gov.companieshouse.presentersapi.service.impl;

import java.util.EnumSet;
import java.util.Set;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import uk.gov.companieshouse.api.presenters.model.ValidationRequest;
import uk.gov.companieshouse.api.presenters.model.ValidationResponse;
import uk.gov.companieshouse.presentersapi.data.enums.DataObjectType;
import uk.gov.companieshouse.presentersapi.data.enums.FormType;
import uk.gov.companieshouse.presentersapi.data.enums.PresenterType;
import uk.gov.companieshouse.presentersapi.error.RequestBodyErrors;
import uk.gov.companieshouse.presentersapi.guard.RequestListGuard;
import uk.gov.companieshouse.presentersapi.model.domain.PresenterStatements;
import uk.gov.companieshouse.presentersapi.service.DataObjectTypeMatrixService;
import uk.gov.companieshouse.presentersapi.service.PresenterTypeMatrixService;
import uk.gov.companieshouse.presentersapi.service.PresenterValidationService;
import uk.gov.companieshouse.presentersapi.service.StatementTypeMatrixService;
import uk.gov.companieshouse.service.ServiceResult;
import uk.gov.companieshouse.service.rest.err.Err;
import uk.gov.companieshouse.service.rest.err.Errors;

/**
 * Evaluates whether a pre-guarded set of presenter details is permitted for a form.
 *
 * <p>Presenter type, data object type and statement type matrices are used together so that one presenter type
 * must satisfy both the submitted data types and a complete valid statement combination.
 */
@Service
public class PresenterValidationServiceImpl implements PresenterValidationService {

    private final PresenterTypeMatrixService presenterTypeMatrixService;
    private final DataObjectTypeMatrixService dataObjectTypeMatrixService;
    private final StatementTypeMatrixService statementTypeMatrixService;

    /**
     * Creates the service with the matrices used to evaluate presenter types, data object types and statements.
     *
     * @param presenterTypeMatrixService resolves presenter types permitted for a form
     * @param dataObjectTypeMatrixService resolves data object types permitted for a presenter type
     * @param statementTypeMatrixService resolves valid statement combinations for a presenter type and form
     */
    public PresenterValidationServiceImpl(final PresenterTypeMatrixService presenterTypeMatrixService,
        final DataObjectTypeMatrixService dataObjectTypeMatrixService,
        final StatementTypeMatrixService statementTypeMatrixService) {
        this.presenterTypeMatrixService = presenterTypeMatrixService;
        this.dataObjectTypeMatrixService = dataObjectTypeMatrixService;
        this.statementTypeMatrixService = statementTypeMatrixService;
    }

    /** {@inheritDoc} */
    @Override
    public ServiceResult<ValidationResponse> validatePresenterDetails(final ValidationRequest validationRequest) {
        final var formType = validatedFormType(validationRequest);
        final var submittedDataTypes = RequestListGuard.guardDataObjectTypes(validationRequest.getDataTypes()).value();
        final var submittedStatements = RequestListGuard.guardStatements(validationRequest.getStatementIds()).value();
        final var permittedPresenterTypes = presenterTypeMatrixService.presenterTypesAllowedFor(formType);

        if (permittedPresenterTypes.isEmpty()) { // defensive check, should not happen if request guards have run
            return nonValidResult(RequestBodyErrors.FORM_TYPE_LOCATION,
                "No candidate presenter type supports the supplied form type %s.".formatted(formType.code()));
        }

        final var dataMatchingPresenters = presentersMatchingDataTypes(permittedPresenterTypes, submittedDataTypes);
        if (dataMatchingPresenters.isEmpty()) {

            return nonValidResult(RequestBodyErrors.DATA_TYPES_LOCATION,
                "Data types do not match for form %s.".formatted(formType.code()));
        }

        final var statementMatchingPresenters = presentersMatchingStatements(dataMatchingPresenters,
                                                                             formType,
                                                                             submittedStatements);
        if (statementMatchingPresenters.isEmpty()) {
            return nonValidResult(RequestBodyErrors.STATEMENT_IDS_LOCATION,
                "Statements do not match for form %s.".formatted(formType.code()));
        }

        return validResult();
    }

    /**
     * Resolves the form type defensively if a caller bypasses the request guards.
     *
     * @throws IllegalStateException if the supplied form type is not recognised
     */
    private static FormType validatedFormType(final ValidationRequest validationRequest) {
        return FormType
                   .find(validationRequest.getFormType())
                   .orElseThrow(() -> new IllegalStateException(
                       "Form type must be validated before presenter validation"));
    }

    /**
     * Keeps candidates whose complete mapped data-object set equals the submitted set.
     */
    private EnumSet<PresenterType> presentersMatchingDataTypes(final Set<PresenterType> candidates,
        final Set<DataObjectType> submittedDataTypes) {
        final var matches = EnumSet.noneOf(PresenterType.class);
        for (final var presenterType : candidates) {
            if (dataObjectTypeMatrixService.dataObjectTypesAllowedFor(presenterType).equals(submittedDataTypes)) {
                matches.add(presenterType);
            }
        }
        return matches;
    }

    /**
     * Keeps candidates whose submitted statements equal one complete valid combination.
     */
    private EnumSet<PresenterType> presentersMatchingStatements(final Set<PresenterType> candidates,
        final FormType formType, final PresenterStatements submittedStatements) {
        final var matches = EnumSet.noneOf(PresenterType.class);
        for (final var presenterType : candidates) {
            if (statementTypeMatrixService
                    .validStatementCombinationsFor(presenterType, formType)
                    .contains(submittedStatements)) {
                matches.add(presenterType);
            }
        }
        return matches;
    }

    private @NonNull ServiceResult<ValidationResponse> nonValidResult(final String location, final String reason) {
        final var error = Err.invalidBodyBuilderWithLocation(location).withError(reason).build();
        return ServiceResult.unprocessable(new Errors(error));
    }

    private @NonNull ServiceResult<ValidationResponse> validResult() {
        return ServiceResult.found(new ValidationResponse(ValidationResponse.ResultEnum.VALID));
    }

}
