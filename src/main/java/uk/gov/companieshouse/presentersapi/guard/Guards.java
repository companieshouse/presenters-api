package uk.gov.companieshouse.presentersapi.guard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import uk.gov.companieshouse.service.rest.err.Err;

/**
 * Reusable request-code guards that resolve supplied codes and return either guarded values or request errors.
 * Lookup functions should return an empty {@link Optional} for codes they do not recognise.
 */
public final class Guards {

    private Guards() {
    }

    /**
     * Guards one required code by checking that it is not null or blank and resolving it with the supplied lookup.
     *
     * @param code    the code from the request, may be null
     * @param find    lookup that returns an empty result when the code is not recognised
     * @param missing the error when the code is null or blank
     * @param invalid the error when the code is unknown
     * @param <E>     the type the code resolves to
     * @return a guarded value when the code is recognised, or a guarded missing-code or unknown-code error
     */
    public static <E> Guarded<E> requiredCode(
        final String code,
        final Function<String, Optional<? extends E>> find,
        final Supplier<Err> missing,
        final Supplier<Err> invalid) {
        if (code == null || code.isBlank()) {
            return Guarded.failed(missing.get());
        }
        return find.apply(code)
                   .<Guarded<E>>map(Guarded::passed)
                   .orElseGet(() -> Guarded.failed(invalid.get()));
    }

    /**
     * Guards a list of codes, checking for a missing list, unrecognised codes and duplicate resolved values, in that
     * order. A missing list, any unrecognised codes, or any duplicate values each produce one error; later checks
     * are skipped after an earlier check fails. Duplicate detection compares resolved values, so unrecognised codes
     * are not reported as duplicates.
     *
     * @param codes      the codes from the request, may be null
     * @param find       lookup that returns an empty result for null or unrecognised codes
     * @param missing    the error when the list is null or empty
     * @param notValid   builds one error from comma-separated distinct unrecognised codes; null is represented as "null"
     * @param duplicated builds one error from the first supplied code for each duplicated resolved value
     * @param <E>        the type the codes resolve to
     * @return a guarded list of resolved values, or one guarded error for a missing list, unrecognised codes or
     *     duplicate values
     */
    public static <E> Guarded<List<E>> codeList(
        final List<String> codes,
        final Function<String, Optional<? extends E>> find,
        final Supplier<Err> missing,
        final Function<String, Err> notValid,
        final Function<String, Err> duplicated) {
        if (codes == null || codes.isEmpty()) {
            return Guarded.failed(missing.get());
        }

        final var resolution = resolveCodes(codes, find);
        if (!resolution.invalidCodes().isEmpty()) {
            final var rejected = String.join(", ",
                resolution.invalidCodes().stream().map(String::valueOf).toList());
            return Guarded.failed(notValid.apply(rejected));
        }

        final var duplicateCodes = findDuplicateCodes(codes, resolution.resolved());
        if (!duplicateCodes.isEmpty()) {
            return Guarded.failed(duplicated.apply(String.join(", ", duplicateCodes)));
        }
        return Guarded.passed(List.copyOf(resolution.resolved()));
    }

    private static <E> CodeResolution<E> resolveCodes(
        final List<String> codes,
        final Function<String, Optional<? extends E>> find) {
        final var resolved = new ArrayList<E>(codes.size());
        final var invalidCodes = new LinkedHashSet<String>();
        for (final var code : codes) {
            final var constant = find.apply(code);
            if (constant.isEmpty()) {
                invalidCodes.add(code);
            } else {
                resolved.add(constant.get());
            }
        }
        return new CodeResolution<>(resolved, new ArrayList<>(invalidCodes));
    }

    private static <E> List<String> findDuplicateCodes(
        final List<String> codes,
        final List<E> resolved) {
        final var counts = new HashMap<E, Integer>();
        resolved.forEach(constant -> counts.merge(constant, 1, Integer::sum));
        final var reported = new HashSet<E>();
        final var duplicateCodes = new ArrayList<String>();
        for (var index = 0; index < resolved.size(); index++) {
            final var constant = resolved.get(index);
            if (counts.get(constant) > 1 && reported.add(constant)) {
                duplicateCodes.add(codes.get(index));
            }
        }
        return duplicateCodes;
    }

    private record CodeResolution<E>(List<E> resolved, List<String> invalidCodes) {
    }
}
