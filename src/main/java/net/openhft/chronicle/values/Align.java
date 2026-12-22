/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.chronicle.values;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/**
 * Controls alignment of a field in the generated native layout. The field must
 * start at an offset that is a multiple of {@link #offset()} and its bytes must
 * not cross the boundary defined by {@link #dontCross()}. Apply the annotation
 * to one accessor of the field, for example a getter or setter.
 * <p>
 * Alignment is measured from the beginning of the value instance. When a value
 * is stored off-heap the instance itself should be aligned to the widest field
 * requirement so these guarantees hold.
 * <p>
 * {@link #DEFAULT} defers to the type-specific rules listed below. If either
 * {@code offset} or {@code dontCross} resolves to {@link #NO_ALIGNMENT} the
 * corresponding check is not enforced.
 */
@Target(METHOD)
@Retention(RUNTIME)
@Documented
public @interface Align {
    /**
     * Rules used when explicit alignment is not provided:
     * <ul>
     * <li>For integer or floating point primitives {@link #dontCross()} defaults to a power
     * of two large enough for the size of the field, and so does {@link #offset()}.</li>
     * <li>For another value interface the {@link #offset()} default comes from
     * {@link ValueModel#recommendedOffsetAlignment()} and {@code dontCross} defaults to
     * {@link #NO_ALIGNMENT}.</li>
     * <li>For arrays the {@code offset} default is the maximum of element {@code offset} and
     * {@code dontCross} alignments, while {@code dontCross} defaults to {@link #NO_ALIGNMENT}.</li>
     * <li>For {@link CharSequence} fields {@code dontCross} defaults to {@link #NO_ALIGNMENT} and
     * {@code offset} has no default.</li>
     * <li>For {@code boolean} fields no default alignment applies.</li>
     * </ul>
     * Using {@code DEFAULT} defers to these rules. If a rule yields {@code NO_ALIGNMENT}, the
     * corresponding check is disabled.
     */
    int DEFAULT = -1;

    /**
     * No alignment constraints. When this value is used for {@link #offset()} or
     * {@link #dontCross()} the generator will not enforce alignment for the field.
     */
    int NO_ALIGNMENT = 0;

    /**
     * @return alignment in bytes for the field start. {@link #DEFAULT} applies
     * the type-specific rule. If the resolved value or the explicit value is
     * {@link #NO_ALIGNMENT} the generator does not check the start offset.
     * Values less than {@code -1} are not allowed.
     */
    int offset() default DEFAULT;

    /**
     * @return boundary in bytes that the field should not cross. {@link #DEFAULT}
     * follows the type rule. {@link #NO_ALIGNMENT} disables this check.
     * A positive boundary must be at least the size of the field. When the
     * resolved {@link #offset()} is positive, it must divide this boundary. Values less than {@code -1} are not
     * allowed.
     */
    int dontCross() default DEFAULT;
}
