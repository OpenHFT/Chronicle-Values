/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.chronicle.values;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Field sizes are tracked in bits as an {@code int}. A declaration whose layout needs more than
 * {@link Integer#MAX_VALUE} bits must be rejected when the model is built, rather than wrapping
 * to a small or negative size that lets a later write leave the bound store.
 */
public class FieldSizeOverflowTest extends ValuesTestCommon {

    /** 2^26 longs = 2^32 bits, which wrapped to a size of 0. */
    interface LongArray2To26 {
        @Array(length = 1 << 26)
        void setXAt(int index, long x);

        long getXAt(int index);
    }

    /** 2^27 + 1 longs, which wrapped to a size of 8 bytes. */
    interface LongArray2To27Plus1 {
        @Array(length = (1 << 27) + 1)
        void setXAt(int index, long x);

        long getXAt(int index);
    }

    /** (2^28 + 5) bytes = 2^31 + 40 bits, which wrapped to a negative size. */
    interface HugeString {
        void setS(@MaxUtf8Length(1 << 28) CharSequence s);

        CharSequence getS();
    }

    /** Each array is 2^30 bits and fits; the two together need 2^31 bits and do not. */
    interface TwoLargeArrays {
        @Array(length = 1 << 24)
        void setAAt(int index, long a);

        long getAAt(int index);

        @Array(length = 1 << 24)
        void setBAt(int index, long b);

        long getBAt(int index);
    }

    /** 2^24 longs = 2^30 bits fits within the int bit range. */
    interface LargeButValidArray {
        @Array(length = 1 << 24)
        void setXAt(int index, long x);

        long getXAt(int index);
    }

    private static void assertRejected(Class<?> valueType, String field) {
        try {
            ValueModel model = ValueModel.acquire(valueType);
            fail(valueType.getSimpleName() + " should be rejected but has sizeInBytes="
                    + model.sizeInBytes());
        } catch (IllegalArgumentException e) {
            Throwable cause = e.getCause();
            assertTrue("cause " + cause, cause instanceof IllegalStateException);
            String message = cause.getMessage();
            assertTrue(message, message.contains("Integer.MAX_VALUE bits"));
            assertTrue(message, message.contains(field));
        }
    }

    @Test
    public void arrayOf2To26LongsIsRejected() {
        assertRejected(LongArray2To26.class, "field x");
    }

    @Test
    public void arrayOf2To27Plus1LongsIsRejected() {
        assertRejected(LongArray2To27Plus1.class, "field x");
    }

    @Test
    public void hugeMaxUtf8LengthIsRejected() {
        assertRejected(HugeString.class, "field s");
    }

    @Test
    public void fieldsWhoseTotalOverflowsAreRejected() {
        assertRejected(TwoLargeArrays.class, "Layout of " + TwoLargeArrays.class.getName());
    }

    @Test
    public void largeValidArrayKeepsItsSize() {
        assertEquals(8 << 24, ValueModel.acquire(LargeButValidArray.class).sizeInBytes());
    }
}
