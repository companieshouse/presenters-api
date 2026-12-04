package uk.gov.companieshouse.presentersapi.guard;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import nl.jqno.equalsverifier.EqualsVerifier;
import org.junit.jupiter.api.Test;
import uk.gov.companieshouse.service.ServiceResultStatus;
import uk.gov.companieshouse.service.rest.err.Err;

class GuardedTest {

    private static final Err FIRST = GuardErrors.invalid(ErrorLocation.BODY, "first", "First is invalid");
    private static final Err SECOND = GuardErrors.invalid(ErrorLocation.BODY, "second", "Second is invalid");

    @Test
    void shouldHoldValueAndNoErrorsWhenGuardPasses() {
        final var result = Guarded.passed("value");

        assertThat(result.hasPassed(), is(true));
        assertThat(result.hasFailed(), is(false));
        assertThat(result.value(), is("value"));
        assertThat(result.errors(), is(List.of()));
    }

    @Test
    void shouldHoldErrorsAndRefuseValueWhenGuardFails() {
        final var result = Guarded.<String>failed(FIRST);

        assertThat(result.hasPassed(), is(false));
        assertThat(result.hasFailed(), is(true));
        assertThat(result.errors(), is(List.of(FIRST)));
        final var exception = assertThrows(IllegalStateException.class, result::value);
        assertThat(exception.getMessage().startsWith("No value"), is(true));
    }

    @Test
    void shouldRejectEmptyErrorListWhenCreatingFailedGuard() {
        final var emptyErrors = List.<Err>of();

        assertThrows(IllegalArgumentException.class, () -> Guarded.failed(emptyErrors));
    }

    @Test
    void shouldRejectNullValueWhenCreatingPassedGuard() {
        assertThrows(NullPointerException.class, () -> Guarded.passed(null));
    }

    @Test
    void shouldRejectNullErrorWhenCreatingFailedGuard() {
        assertThrows(NullPointerException.class, () -> Guarded.failed((Err) null));
    }

    @Test
    void shouldCopyAndProtectErrorsWhenCreatingFailedGuardFromList() {
        final var errors = new ArrayList<>(List.of(FIRST, SECOND));
        final var result = Guarded.<String>failed(errors);
        errors.clear();
        final var returnedErrors = result.errors();

        assertThat(returnedErrors, is(List.of(FIRST, SECOND)));
        assertThrows(UnsupportedOperationException.class, returnedErrors::clear);
    }

    @Test
    void shouldConvertValueWhenMappingPassedGuard() {
        assertThat(Guarded.passed(2).map(number -> number * 3), is(Guarded.passed(6)));
    }

    @Test
    void shouldKeepErrorsAndSkipMapperWhenMappingFailedGuard() {
        final var result = Guarded.<Integer>failed(FIRST).map(number -> {
            throw new AssertionError("mapper must not run");
        });

        assertThat(result.errors(), is(List.of(FIRST)));
    }

    @Test
    void shouldApplyFurtherRuleWhenFlatMappingPassedGuard() {
        final var result = Guarded.passed("x").flatMap(value -> Guarded.<String>failed(SECOND));

        assertThat(result.errors(), is(List.of(SECOND)));
    }

    @Test
    void shouldKeepFirstErrorsAndSkipRuleWhenFlatMappingFailedGuard() {
        final var result = Guarded.<String>failed(FIRST).flatMap(value -> {
            throw new AssertionError("rule must not run");
        });

        assertThat(result.errors(), is(List.of(FIRST)));
    }

    @Test
    void shouldCollectErrorsOfFailedGuardsInOrderWhenCombining() {
        final var errors = Guarded.combinedErrors(
            Guarded.<String>failed(FIRST), Guarded.passed("ok"), Guarded.<String>failed(SECOND));

        assertThat(errors.size(), is(2));
        assertThat(errors.containsError(FIRST), is(true));
        assertThat(errors.containsError(SECOND), is(true));
    }

    @Test
    void shouldHaveNoErrorsWhenCombiningOnlyPassedGuards() {
        assertThat(Guarded.combinedErrors(Guarded.passed("a"), Guarded.passed("b")).hasErrors(), is(false));
    }

    @Test
    void shouldHaveNoErrorsWhenCombiningNoResults() {
        assertThat(Guarded.combinedErrors().hasErrors(), is(false));
    }

    @Test
    void shouldReturnFoundResultWhenConvertingPassedGuard() {
        final var serviceResult = Guarded.passed("value").toServiceResult();

        assertThat(serviceResult.getStatus(), is(ServiceResultStatus.FOUND));
        assertThat(serviceResult.getData(), is("value"));
    }

    @Test
    void shouldReturnValidationErrorResultWhenConvertingFailedGuard() {
        final var serviceResult = Guarded.<String>failed(List.of(FIRST, SECOND)).toServiceResult();

        assertThat(serviceResult.getStatus(), is(ServiceResultStatus.VALIDATION_ERROR));
        assertThat(serviceResult.getErrors().size(), is(2));
    }

    @Test
    void shouldMeetEqualsAndHashCodeContract() {
        EqualsVerifier.forClass(Guarded.class)
            .withNonnullFields("errors")
            .withPrefabValues(Err.class, FIRST, SECOND)
            .verify();
    }

    @Test
    void shouldDescribePassedAndFailedGuards() {
        assertThat(Guarded.passed("value").toString(), is("Passed[value]"));
        assertThat(Guarded.<String>failed(FIRST).toString(), is("Failed" + List.of(FIRST)));
    }
}
