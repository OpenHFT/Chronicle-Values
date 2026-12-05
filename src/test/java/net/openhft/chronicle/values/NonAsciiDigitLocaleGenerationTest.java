/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.chronicle.values;

import net.openhft.chronicle.bytes.Byteable;
import net.openhft.chronicle.bytes.BytesStore;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.nio.ByteBuffer;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

interface NonAsciiDigitPackedNative {
    int getLow();

    void setLow(@Range(min = 0, max = 15) int value);

    int getMid();

    void setMid(@Range(min = 0, max = 15) int value);

    int getHigh();

    void setHigh(@Range(min = 0, max = 15) int value);
}

interface NonAsciiDigitArrayNative {
    int getLead();

    void setLead(int lead);

    @Array(length = 4)
    int getItemAt(int index);

    void setItemAt(int index, int value);
}

/**
 * Generated bitfield shifts, masks and native array byte offsets must use ASCII
 * digits even when the JVM default locale uses non-ASCII decimal digits.
 */
public class NonAsciiDigitLocaleGenerationTest extends ValuesTestCommon {

    private static final Locale THAI_DIGITS = Locale.forLanguageTag("th-TH-u-nu-thai");

    private Locale savedLocale;

    @Before
    public void setNonAsciiDigitLocale() {
        savedLocale = Locale.getDefault();
        Locale.setDefault(THAI_DIGITS);
        assertNotEquals("Precondition: locale must emit non-ASCII digits", "4", String.format("%d", 4));
    }

    @After
    public void restoreLocale() {
        Locale.setDefault(savedLocale);
    }

    @Test
    public void nativePackedBitfieldGeneratesUnderNonAsciiDigitLocale() {
        NonAsciiDigitPackedNative packed = Values.newNativeReference(NonAsciiDigitPackedNative.class);
        long size = ((Byteable) packed).maxSize();
        BytesStore<?, ByteBuffer> bytes = BytesStore.wrap(ByteBuffer.allocate((int) size));
        ((Byteable) packed).bytesStore(bytes, 0L, size);
        packed.setLow(5);
        packed.setMid(10);
        packed.setHigh(13);
        assertEquals(5, packed.getLow());
        assertEquals(10, packed.getMid());
        assertEquals(13, packed.getHigh());
    }

    @Test
    public void nativeIntegerArrayGeneratesUnderNonAsciiDigitLocale() {
        NonAsciiDigitArrayNative arr = Values.newNativeReference(NonAsciiDigitArrayNative.class);
        long size = ((Byteable) arr).maxSize();
        BytesStore<?, ByteBuffer> bytes = BytesStore.wrap(ByteBuffer.allocate((int) size));
        ((Byteable) arr).bytesStore(bytes, 0L, size);
        arr.setLead(7);
        arr.setItemAt(0, 11);
        arr.setItemAt(3, 99);
        assertEquals(7, arr.getLead());
        assertEquals(11, arr.getItemAt(0));
        assertEquals(99, arr.getItemAt(3));
    }
}
