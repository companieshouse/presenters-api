package uk.gov.companieshouse.presentersapi.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.AliasFor;

/**
 * Registers the annotated component only when its feature property is true.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@ConditionalOnProperty(prefix = "feature", havingValue = "true")
public @interface FeatureFlag {

    /**
     * The feature property name, under the {@code feature} prefix.
     *
     * @return the feature property name
     */
    @AliasFor(annotation = ConditionalOnProperty.class, attribute = "name")
    String[] value();
}
