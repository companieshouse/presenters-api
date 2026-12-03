package uk.gov.companieshouse.presentersapi.guard;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import uk.gov.companieshouse.service.ServiceResult;
import uk.gov.companieshouse.service.rest.err.Err;
import uk.gov.companieshouse.service.rest.err.Errors;

/**
 * The outcome of guarding one input: either a value, or the non-empty list of {@link Err}s explaining why the
 * guard failed. Immutable. Guard rules return this so callers can run every check, collect all the problems with
 * {@link #combinedErrors(Guarded[])} and return one {@link ServiceResult}.
 *
 * @param <T> the type of the guarded value
 */
public final class Guarded<T> {

    private final T value;
    private final List<Err> errors;

    private Guarded(final T value, final List<Err> errors) {
        this.value = value;
        this.errors = errors;
    }

    /**
     * @param value the guarded, non-null value
     * @param <T>   the type of the value
     * @return a guard result holding the value
     */
    public static <T> Guarded<T> passed(final T value) {
        return new Guarded<>(Objects.requireNonNull(value), List.of());
    }

    /**
     * @param error the non-null reason the guard failed
     * @param <T>   the type of the value that was expected
     * @return a guard result holding the error
     */
    public static <T> Guarded<T> failed(final Err error) {
        return new Guarded<>(null, List.of(Objects.requireNonNull(error)));
    }

    /**
     * @param errors the non-empty reasons the guard failed
     * @param <T>    the type of the value that was expected
     * @return a guard result holding a copy of the errors
     * @throws IllegalArgumentException if errors is empty
     */
    public static <T> Guarded<T> failed(final List<Err> errors) {
        if (errors.isEmpty()) {
            throw new IllegalArgumentException("An invalid result needs at least one error");
        }
        return new Guarded<>(null, List.copyOf(errors));
    }

    /**
     * @param results the guard results to combine, in order
     * @return all errors from failed guard results, in order; empty when every guard passes
     */
    public static Errors combinedErrors(final Guarded<?>... results) {
        final var combined = new Errors();
        for (final var result : results) {
            result.errors.forEach(combined::addError);
        }
        return combined;
    }

    /**
     * @return true when the guard passed
     */
    public boolean hasPassed() {
        return errors.isEmpty();
    }

    /**
     * @return true when the guard failed
     */
    public boolean hasFailed() {
        return !hasPassed();
    }

    /**
     * @return the guarded value
     * @throws IllegalStateException if the guard failed
     */
    public T value() {
        if (hasFailed()) {
            throw new IllegalStateException("No value: guard failed with " + errors);
        }
        return value;
    }

    /**
     * @return an unmodifiable list of guard errors, empty when the guard passed
     */
    public List<Err> errors() {
        return errors;
    }

    /**
     * @param mapper converts a value when the guard passed; not called when the guard failed
     * @param <R>    the type of the converted value
     * @return a successful guard result holding the converted value, or this result's errors unchanged
     */
    public <R> Guarded<R> map(final Function<? super T, ? extends R> mapper) {
        return hasPassed() ? passed(mapper.apply(value)) : new Guarded<>(null, errors);
    }

    /**
     * @param mapper applies a further guard to the value when this guard passed; not called when this guard failed
     * @param <R>    the type of the further result
     * @return the result of the further guard, or this result's errors unchanged
     */
    public <R> Guarded<R> flatMap(final Function<? super T, Guarded<R>> mapper) {
        return hasPassed() ? mapper.apply(value) : new Guarded<>(null, errors);
    }

    /**
     * @return a found result holding the value when the guard passed, otherwise an invalid result holding all
     *     guard errors
     */
    public ServiceResult<T> toServiceResult() {
        if (hasPassed()) {
            return ServiceResult.found(value);
        }
        return ServiceResult.invalid(combinedErrors(this));
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof final Guarded<?> that && Objects.equals(value, that.value) && errors.equals(that.errors);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value, new ArrayList<>(errors));
    }

    @Override
    public String toString() {
        return hasPassed() ? "Passed[%s]".formatted(value) : "Failed%s".formatted(errors);
    }
}
