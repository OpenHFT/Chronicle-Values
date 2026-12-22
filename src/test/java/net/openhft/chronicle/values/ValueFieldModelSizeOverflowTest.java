/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.chronicle.values;

import org.junit.Test;

import java.lang.reflect.Field;
import java.util.stream.Stream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class ValueFieldModelSizeOverflowTest {

    private interface DummyNested {
        int getValue();

        void setValue(int value);
    }

    private static ValueFieldModel fieldWithNestedByteSize(int sizeInBytes) throws Exception {
        ValueModel nested = new ValueModel(DummyNested.class, Stream.empty());
        Field sizeField = ValueModel.class.getDeclaredField("sizeInBytes");
        sizeField.setAccessible(true);
        sizeField.setInt(nested, sizeInBytes);

        ValueFieldModel fieldModel = new ValueFieldModel();
        Field modelField = ValueFieldModel.class.getDeclaredField("valueModel");
        modelField.setAccessible(true);
        modelField.set(fieldModel, nested);
        return fieldModel;
    }

    @Test
    public void computesBitSizeForValidNestedValue() throws Exception {
        assertEquals(128, fieldWithNestedByteSize(16).sizeInBits());
    }

    @Test
    public void throwsArithmeticExceptionWhenBitSizeOverflowsInt() throws Exception {
        ValueFieldModel overflowing = fieldWithNestedByteSize((Integer.MAX_VALUE / Byte.SIZE) + 1);
        try {
            overflowing.sizeInBits();
            fail("Expected ArithmeticException for overflowing nested value sizeInBits()");
        } catch (ArithmeticException expected) {
            // expected
        }
    }
}
