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

/**
 * Value interface with a single {@code int} field, generated as a native reference
 * while the default locale is Turkish.
 */
interface TurkishLocaleNativePoint {
    int getX();

    void setX(int x);
}

/**
 * Value interface with a single {@code int} field, generated as a heap instance
 * while the default locale is Turkish.
 */
interface TurkishLocaleHeapPoint {
    int getX();

    void setX(int x);
}

/**
 * Generated code must not depend on the default locale. Under {@code tr-TR},
 * {@code "int".toUpperCase()} yields a dotted capital I (U+0130), which produced
 * calls to non-existent methods such as {@code bs.readXnt(...)}, with X being U+0130.
 */
public class TurkishLocaleGenerationTest extends ValuesTestCommon {

    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");

    private Locale savedLocale;

    @Before
    public void setTurkishLocale() {
        savedLocale = Locale.getDefault();
        Locale.setDefault(TURKISH);
    }

    @After
    public void restoreLocale() {
        Locale.setDefault(savedLocale);
    }

    @Test
    public void capitalizeIgnoresDefaultLocale() {
        assertEquals("Int", Utils.capitalize("int"));
        assertEquals("IntValue", Utils.capitalize("intValue"));
    }

    @Test
    public void nativeReferenceWithIntFieldGeneratesUnderTurkishLocale() {
        TurkishLocaleNativePoint point = Values.newNativeReference(TurkishLocaleNativePoint.class);
        long size = ((Byteable) point).maxSize();
        BytesStore<?, ByteBuffer> bytes = BytesStore.wrap(ByteBuffer.allocate((int) size));
        ((Byteable) point).bytesStore(bytes, 0L, size);
        point.setX(42);
        assertEquals(42, point.getX());
    }

    @Test
    public void heapInstanceWithIntFieldGeneratesUnderTurkishLocale() {
        TurkishLocaleHeapPoint point = Values.newHeapInstance(TurkishLocaleHeapPoint.class);
        point.setX(42);
        assertEquals(42, point.getX());
    }
}
