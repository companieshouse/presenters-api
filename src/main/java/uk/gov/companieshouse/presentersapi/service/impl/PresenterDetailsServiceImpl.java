package uk.gov.companieshouse.presentersapi.service.impl;

import java.util.List;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import uk.gov.companieshouse.api.acsp_manage_users.model.AcspMembership;
import uk.gov.companieshouse.api.acsp_manage_users.model.AcspMembership.AcspStatusEnum;
import uk.gov.companieshouse.api.acsp_manage_users.model.AcspMembership.MembershipStatusEnum;
import uk.gov.companieshouse.api.handler.exception.URIValidationException;
import uk.gov.companieshouse.api.identityverification.model.Identity;
import uk.gov.companieshouse.api.identityverification.model.Uvid;
import uk.gov.companieshouse.api.presenters.model.Acsp;
import uk.gov.companieshouse.api.presenters.model.DateOfBirth;
import uk.gov.companieshouse.api.presenters.model.Exempt;
import uk.gov.companieshouse.api.presenters.model.Individual;
import uk.gov.companieshouse.api.presenters.model.PersonName;
import uk.gov.companieshouse.api.presenters.model.PresenterDetails;
import uk.gov.companieshouse.presentersapi.data.enums.PresenterType;
import uk.gov.companieshouse.presentersapi.exception.PresenterNotExemptException;
import uk.gov.companieshouse.presentersapi.exception.PresenterNotValidAcspException;
import uk.gov.companieshouse.presentersapi.exception.PresenterTypeNotFoundException;
import uk.gov.companieshouse.presentersapi.exception.PresenterTypeNotValidException;
import uk.gov.companieshouse.presentersapi.guard.FormTypeGuard;
import uk.gov.companieshouse.presentersapi.guard.Guarded;
import uk.gov.companieshouse.presentersapi.service.AccountService;
import uk.gov.companieshouse.presentersapi.service.AcspUserService;
import uk.gov.companieshouse.presentersapi.service.ExemptUserService;
import uk.gov.companieshouse.presentersapi.service.IdentityVerificationService;
import uk.gov.companieshouse.presentersapi.service.PresenterDetailsService;
import uk.gov.companieshouse.presentersapi.service.PresenterTypeMatrixService;
import uk.gov.companieshouse.presentersapi.service.StatementTypeMatrixService;
import uk.gov.companieshouse.presentersapi.utils.RequestHelper;
import uk.gov.companieshouse.service.ServiceResult;

/**
 * Resolves presenter details by combining the statements permitted for a presenter type and form type with the
 * user information held by the downstream service for that presenter type.
 *
 * <p>Downstream responses that lack the details required to build a presenter are treated as a bad gateway rather
 * than being passed on partially populated.
 */
@Service
public class PresenterDetailsServiceImpl implements PresenterDetailsService {

    private static final String INCOMPLETE_INDIVIDUAL_DETAILS_MESSAGE =
        "Identity-verification returned incomplete individual details";
    private static final String INCOMPLETE_ACSP_DETAILS_MESSAGE =
        "ACSP manage users API returned incomplete membership details";

    private final StatementTypeMatrixService statementTypeMatrixService;
    private final IdentityVerificationService identityVerificationService;
    private final AcspUserService acspUserService;
    private final AccountService accountService;
    private final ExemptUserService exemptUserService;
    private final PresenterTypeMatrixService presenterTypeMatrixService;
    private final FormTypeGuard formTypeGuard;

    public PresenterDetailsServiceImpl(final StatementTypeMatrixService statementTypeMatrixService,
                                       final IdentityVerificationService identityVerificationService,
                                       final AcspUserService acspUserService,
                                       final AccountService accountService,
                                       final ExemptUserService exemptUserService,
                                       final PresenterTypeMatrixService presenterTypeMatrixService,
                                       final FormTypeGuard formTypeGuard) {
        this.statementTypeMatrixService = statementTypeMatrixService;
        this.identityVerificationService = identityVerificationService;
        this.acspUserService = acspUserService;
        this.accountService = accountService;
        this.exemptUserService = exemptUserService;
        this.presenterTypeMatrixService = presenterTypeMatrixService;
        this.formTypeGuard = formTypeGuard;
    }

    /** {@inheritDoc} */
    @Override
    public ServiceResult<PresenterDetails> getPresenterDetails(final String userId, final String formType,
                                                               final String presenterType) {

        final var formTypeEnum = formTypeGuard.fromQuery(formType);
        if (formTypeEnum.hasFailed()) {
            return ServiceResult.invalid(Guarded.combinedErrors(formTypeEnum));
        }
        final var presenterTypesForForm = presenterTypeMatrixService.presenterTypesAllowedFor(formTypeEnum.value());

        final var presenterTypeEnum = PresenterType.find(presenterType)
            .orElseThrow(() -> new PresenterTypeNotFoundException("Presenter Type: " + presenterType));
        if (!presenterTypesForForm.contains(presenterTypeEnum)) {
            throw new PresenterTypeNotValidException("Presenter Type is not valid for Form Type");
        }

        final var presenterDetails = new PresenterDetails();
        presenterDetails.setStatements(statementTypeMatrixService
            .statementTypesAllowedFor(presenterTypeEnum, formTypeEnum.value())
            .statementCodes());

        switch (presenterTypeEnum) {
            case ACSP -> {
                final var passthroughToken = RequestHelper.requirePassthroughToken();
                final var acsp = getAcspDetails(userId, passthroughToken);
                presenterDetails.setUserId(userId);
                presenterDetails.setAcsp(acsp);
            }
            case OFFICIAL_RECEIVER -> presenterDetails.setExempt(getExemptDetails(userId));
            default -> {
                presenterDetails.setUserId(userId);
                final var includeDateOfBirth = presenterTypeEnum != PresenterType.INDIVIDUAL_FILING_FOR_SELF;
                presenterDetails.setIndividual(getIndividual(userId, includeDateOfBirth));
            }
        }
        return ServiceResult.found(presenterDetails);
    }

    /**
     * Finds the exempt user whose email matches the user's account email.
     *
     * @throws PresenterNotExemptException if no exempt user matches the account email
     * @throws ResponseStatusException if the account email cannot be retrieved
     */
    private Exempt getExemptDetails(final String userId) {
        final String email;
        try {
            email = accountService.getUserEmailByUserId(userId);
        } catch (final URIValidationException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                "Invalid exempt user URI", exception);
        }

        final var exemptUser = exemptUserService.getExemptUserByEmail(email)
            .orElseThrow(() -> new PresenterNotExemptException("User is not exempt"));
        final var exempt = new Exempt();
        exempt.setOrganisationName(exemptUser.getOrganisation());
        exempt.setName(exemptUser.getFullName());
        exempt.setEmail(exemptUser.getEmail());
        return exempt;
    }

    /**
     * Finds the user's ACSP membership and maps it to presenter details.
     *
     * @throws PresenterNotValidAcspException if the user has no membership, or the membership or ACSP is not active
     * @throws ResponseStatusException with status 502 if the membership lacks required details
     */
    private Acsp getAcspDetails(final String userId, final String passthroughToken) {
        final var membership = acspUserService.getAcspMembershipForUser(userId, passthroughToken)
            .filter(PresenterDetailsServiceImpl::isActiveMembershipOfActiveAcsp)
            .orElseThrow(() -> new PresenterNotValidAcspException("User is not associated with an ACSP"));
        validateAcspDetails(membership);

        return mapAcsp(membership);
    }

    /**
     * Reports whether both the user's membership and the ACSP itself are active.
     */
    private static boolean isActiveMembershipOfActiveAcsp(final AcspMembership membership) {
        return membership.getMembershipStatus() == MembershipStatusEnum.ACTIVE
            && membership.getAcspStatus() == AcspStatusEnum.ACTIVE;
    }

    /**
     * Ensures the membership has the ACSP number and name and the user's email and display name.
     *
     * @throws ResponseStatusException with status 502 if any of them is blank
     */
    private static void validateAcspDetails(final AcspMembership membership) {
        if (StringUtils.isAnyBlank(membership.getAcspNumber(), membership.getAcspName(),
            membership.getUserEmail(), membership.getUserDisplayName())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, INCOMPLETE_ACSP_DETAILS_MESSAGE);
        }
    }

    /**
     * Retrieves the user's verified identity and active UVID and maps them to individual presenter details.
     *
     * @throws ResponseStatusException with status 502 if the identity or UVID lacks required details, or status
     *     500 if the identity-verification URI is invalid
     */
    private Individual getIndividual(final String userId, final boolean includeDateOfBirth) {
        try {
            final var identity = identityVerificationService.getIdentityByUserId(userId);
            validateIdentityDetails(identity, includeDateOfBirth);
            final var uvid = identityVerificationService.getActiveUvidByIdentityId(identity.getId());
            validateUvid(uvid);

            return mapIndividual(identity, uvid, includeDateOfBirth);
        } catch (final URIValidationException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                "Invalid identity-verification URI", exception);
        }
    }

    /**
     * Maps a validated identity and UVID to individual presenter details.
     */
    private static Individual mapIndividual(final Identity identity, final Uvid uvid,
                                            final boolean includeDateOfBirth) {
        final var currentName = identity.getCurrentName();
        final var individual = new Individual();
        individual.setPersonalCode(uvid.getUvid());
        individual.setVerificationId(identity.getId());
        individual.setName(new PersonName(
            List.copyOf(Objects.requireNonNull(currentName.getForenames())), currentName.getSurname()));
        if (includeDateOfBirth) {
            final var dateOfBirth = identity.getDateOfBirth();
            individual.setDateOfBirth(new DateOfBirth(
                dateOfBirth.getDayOfMonth(), dateOfBirth.getMonthValue(), dateOfBirth.getYear()));
        }
        return individual;
    }

    /**
     * Maps a validated membership to ACSP presenter details.
     */
    private static Acsp mapAcsp(final AcspMembership membership) {
        final var acsp = new Acsp();
        acsp.setAcspCode(membership.getAcspNumber());
        acsp.setAcspName(membership.getAcspName());
        acsp.setAcspEmployeeEmail(membership.getUserEmail());
        // Temporarily preserve the display name in surname; future story PRES-543 will address structured names.
        acsp.setPersonName(new PersonName(List.of(), membership.getUserDisplayName()));
        return acsp;
    }

    /**
     * Ensures the identity has an ID, a date of birth, at least one forename and a surname.
     *
     * @throws ResponseStatusException with status 502 if any of them is missing
     */
    @SuppressWarnings("java:S2589") // SDK @NotNull annotations do not validate API responses.
    private static void validateIdentityDetails(final Identity identity, final boolean includeDateOfBirth) {
        if (identity == null || StringUtils.isBlank(identity.getId())
            || (includeDateOfBirth && identity.getDateOfBirth() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, INCOMPLETE_INDIVIDUAL_DETAILS_MESSAGE);
        }

        final var currentName = identity.getCurrentName();
        if (currentName == null || currentName.getForenames() == null || currentName.getForenames().isEmpty()
            || currentName.getSurname() == null || currentName.getSurname().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, INCOMPLETE_INDIVIDUAL_DETAILS_MESSAGE);
        }
    }

    /**
     * Ensures the UVID is present and not blank.
     *
     * @throws ResponseStatusException with status 502 if it is missing
     */
    private static void validateUvid(final Uvid uvid) {
        if (uvid == null || uvid.getUvid() == null || uvid.getUvid().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, INCOMPLETE_INDIVIDUAL_DETAILS_MESSAGE);
        }
    }
}
