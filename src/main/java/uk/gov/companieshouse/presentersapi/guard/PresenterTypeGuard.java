package uk.gov.companieshouse.presentersapi.guard;

import org.springframework.stereotype.Component;
import uk.gov.companieshouse.presentersapi.data.enums.PresenterType;
import uk.gov.companieshouse.presentersapi.error.RequestParamErrors;

/**
 * Guards a required, supported presenter type code from a request query parameter.
 */
@Component
public final class PresenterTypeGuard {

    /**
     * @param code the presenter type code from a query parameter, may be null
     * @return the recognised presenter type when the guard passes, or a query-parameter guard error
     *     located at {@code presenter_type}
     */
    public Guarded<PresenterType> fromQuery(final String code) {
        return Guards.requiredCode(code, PresenterType::find,
            RequestParamErrors::presenterTypeRequired, () -> RequestParamErrors.presenterTypeInvalid(code));
    }
}
