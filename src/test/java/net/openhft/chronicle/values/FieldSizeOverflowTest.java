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

    interface LargestWholeBytes {
        @Array(length = Integer.MAX_VALUE / 8, elementDontCrossAlignment = Align.NO_ALIGNMENT)
        void setXAt(int index, byte x);

        byte getXAt(int index);
    }

    interface OneByteTooMany {
        @Array(length = Integer.MAX_VALUE / 8 + 1, elementDontCrossAlignment = Align.NO_ALIGNMENT)
        void setXAt(int index, byte x);

        byte getXAt(int index);
    }

    interface UnrepresentableFieldAlignment {
        @Align(offset = 1 << 29, dontCross = Align.NO_ALIGNMENT)
        void setX(byte x);

        byte getX();
    }

    interface AlignmentHole {
        @Array(length = 175 << 20)
        void setPrefixAt(int index, byte value);

        byte getPrefixAt(int index);

        @Group(1)
        @Align(offset = 96 << 20, dontCross = Align.NO_ALIGNMENT)
        void setA(byte value);

        byte getA();

        @Group(1)
        @Align(offset = 88 << 20, dontCross = Align.NO_ALIGNMENT)
        void setB(byte value);

        byte getB();
    }

    @Test
    public void alignedFieldFitsInAnEarlierGap() {
        ValueModel model = ValueModel.acquire(AlignmentHole.class);
        FieldModel b = model.fields().filter(field -> "b".equals(field.name())).findFirst().get();
        assertEquals((176 << 20) * 8, model.fieldBitOffset(b));
        assertEquals((192 << 20) + 1, model.sizeInBytes());
    }

    @Test
    public void largestWholeByteLayoutFits() {
        assertEquals(Integer.MAX_VALUE / 8, ValueModel.acquire(LargestWholeBytes.class).sizeInBytes());
    }

    @Test
    public void oneMoreUnpaddedByteExceedsLayout() {
        assertRejected(OneByteTooMany.class, "field x");
    }

    @Test
    public void oversizedAlignmentIdentifiesField() {
        assertRejected(UnrepresentableFieldAlignment.class, "field x");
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
