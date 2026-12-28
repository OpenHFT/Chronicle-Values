/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.chronicle.values;

import net.openhft.chronicle.bytes.Byteable;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Checks the validation of {@link Align} and {@link Array} alignment values and
 * the wording of the resulting error messages.
 */
public class AlignValidationTest extends ValuesTestCommon {

    private static String nativeFailure(Class<?> valueType) {
        try {
            Values.newNativeReference(valueType);
        } catch (RuntimeException e) {
            return rootStateMessage(e);
        }
        fail("Expected IllegalStateException for " + valueType.getSimpleName());
        return null;
    }

    private static String heapFailure(Class<?> valueType) {
        try {
            Values.newHeapInstance(valueType);
        } catch (RuntimeException e) {
            return rootStateMessage(e);
        }
        fail("Expected IllegalStateException for " + valueType.getSimpleName());
        return null;
    }

    /**
     * Model validation failures may be wrapped by the code generator, so the
     * root cause carries the message.
     */
    private static String rootStateMessage(RuntimeException e) {
        Throwable root = e;
        while (root.getCause() != null)
            root = root.getCause();
        if (!(root instanceof IllegalStateException))
            throw e;
        return root.getMessage();
    }

    @Test
    public void dontCrossNotMultipleOfDefaultOffsetNamesOperandsInOrder() {
        String expected = "dontCross alignment 3 should be a multiple of offset alignment 4, field x";
        assertEquals(expected, nativeFailure(DontCrossThreeInt.class));
        assertEquals(expected, heapFailure(DontCrossThreeInt.class));
    }

    @Test
    public void dontCrossNarrowerThanDefaultOffsetNamesOperandsInOrder() {
        String expected = "dontCross alignment 2 should be a multiple of offset alignment 8, field x";
        assertEquals(expected, nativeFailure(DontCrossTwoLong.class));
        assertEquals(expected, heapFailure(DontCrossTwoLong.class));
    }

    @Test
    public void negativeOffsetOtherThanDefaultIsRejected() {
        assertNegativeRejected(nativeFailure(NegativeOffset.class), "offset", -5);
        assertNegativeRejected(heapFailure(NegativeOffset.class), "offset", -5);
    }

    @Test
    public void negativeOffsetWithDefaultDontCrossIsRejected() {
        assertNegativeRejected(nativeFailure(NegativeOffsetDefaultDontCross.class), "offset", -5);
    }

    @Test
    public void negativeDontCrossOtherThanDefaultIsRejected() {
        assertNegativeRejected(nativeFailure(NegativeDontCross.class), "dontCross", -5);
    }

    @Test
    public void negativeElementOffsetAlignmentIsRejected() {
        assertNegativeRejected(nativeFailure(NegativeElementOffset.class),
                "elementOffsetAlignment", -7);
        assertNegativeRejected(heapFailure(NegativeElementOffset.class),
                "elementOffsetAlignment", -7);
    }

    @Test
    public void negativeElementDontCrossAlignmentIsRejected() {
        assertNegativeRejected(nativeFailure(NegativeElementDontCross.class),
                "elementDontCrossAlignment", -3);
    }

    @Test
    public void defaultAndNoAlignmentRemainAccepted() {
        assertEquals(9, ((Byteable) Values.newNativeReference(DefaultAlign.class)).maxSize());
        assertEquals(9, ((Byteable) Values.newNativeReference(NoAlignment.class)).maxSize());
        Values.newNativeReference(DefaultArrayAlign.class);
    }

    private static void assertNegativeRejected(String message, String attribute, int value) {
        assertTrue(message, message.contains(attribute + " " + value));
        assertTrue(message, message.contains("less than -1"));
        assertTrue(message, message.contains("field x"));
    }

    @Test
    public void zeroAndNegativeStringLengthsAreRejectedDuringModelAcquisition() {
        for (Class<?> type : new Class<?>[]{ZeroStringLength.class, NegativeStringLength.class}) {
            try {
                ValueModel.acquire(type);
                fail("Model accepted " + type.getSimpleName());
            } catch (IllegalArgumentException expected) {
                assertTrue(rootStateMessage(expected).contains("max size should be positive"));
            }
        }
    }

    interface ZeroStringLength {
        String getText();
        void setText(@MaxUtf8Length(0) String text);
    }

    interface NegativeStringLength {
        String getText();
        void setText(@MaxUtf8Length(-1) String text);
    }

    interface DontCrossThreeInt {
        byte getA();

        void setA(byte a);

        @Align(dontCross = 3)
        int getX();

        void setX(int x);
    }

    interface DontCrossTwoLong {
        byte getA();

        void setA(byte a);

        @Align(dontCross = 2)
        long getX();

        void setX(long x);
    }

    interface NegativeOffset {
        byte getA();

        void setA(byte a);

        @Align(offset = -5, dontCross = 0)
        long getX();

        void setX(long x);
    }

    interface NegativeOffsetDefaultDontCross {
        byte getA();

        void setA(byte a);

        @Align(offset = -5)
        long getX();

        void setX(long x);
    }

    interface NegativeDontCross {
        byte getA();

        void setA(byte a);

        @Align(offset = 0, dontCross = -5)
        long getX();

        void setX(long x);
    }

    interface NegativeElementOffset {
        byte getA();

        void setA(byte a);

        @Array(length = 2, elementOffsetAlignment = -7, elementDontCrossAlignment = 0)
        long getXAt(int index);

        void setXAt(int index, long x);
    }

    interface NegativeElementDontCross {
        byte getA();

        void setA(byte a);

        @Array(length = 2, elementOffsetAlignment = 0, elementDontCrossAlignment = -3)
        long getXAt(int index);

        void setXAt(int index, long x);
    }

    interface DefaultAlign {
        byte getA();

        void setA(byte a);

        @Align(offset = Align.DEFAULT, dontCross = Align.NO_ALIGNMENT)
        long getX();

        void setX(long x);
    }

    interface NoAlignment {
        byte getA();

        void setA(byte a);

        @Align(offset = Align.NO_ALIGNMENT, dontCross = Align.NO_ALIGNMENT)
        long getX();

        void setX(long x);
    }

    interface DefaultArrayAlign {
        byte getA();

        void setA(byte a);

        @Array(length = 2)
        long getXAt(int index);

        void setXAt(int index, long x);
    }
}
