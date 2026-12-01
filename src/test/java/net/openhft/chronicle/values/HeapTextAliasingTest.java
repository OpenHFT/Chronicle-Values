/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.chronicle.values;

import net.openhft.chronicle.bytes.Byteable;
import net.openhft.chronicle.bytes.BytesStore;
import org.junit.Test;

import static org.junit.Assert.*;

public class HeapTextAliasingTest {
    public interface Text extends Copyable<Text> {
        CharSequence getName();
        void setName(@MaxUtf8Length(10) CharSequence name);
        StringBuilder getUsingName(StringBuilder using);
        StringBuilder getLabel();
        void setLabel(@NotNull @MaxUtf8Length(10) StringBuilder label);
    }

    public interface UsingOnly extends Copyable<UsingOnly> {
        void setName(@MaxUtf8Length(10) CharSequence name);
        StringBuilder getUsingName(StringBuilder using);
    }

    @Test
    public void setterAcceptsItsLiveBuilder() {
        Text text = Values.newHeapInstance(Text.class);
        text.setLabel(new StringBuilder("label"));
        text.setLabel(text.getLabel());
        assertEquals("label", text.getLabel().toString());
        text.setName("name");
        text.setName(text.getName());
        assertEquals("name", text.getName().toString());
    }

    @Test
    public void getUsingAcceptsItsOwnDestination() {
        Text text = Values.newHeapInstance(Text.class);
        text.setName("name");
        StringBuilder stored = (StringBuilder) text.getName();
        assertSame(stored, text.getUsingName(stored));
        assertEquals("name", stored.toString());
    }

    @Test
    public void usingOnlyFieldSurvivesSelfCopy() {
        UsingOnly text = Values.newHeapInstance(UsingOnly.class);
        text.setName("saved");
        text.copyFrom(text);
        assertEquals("saved", text.getUsingName(new StringBuilder()).toString());
    }

    @Test
    public void keepsEmptyAndNullDistinct() {
        Text text = Values.newHeapInstance(Text.class);
        text.setName(null);
        text.setName(text.getName());
        assertNull(text.getName());
        text.setName("");
        text.setName(text.getName());
        assertEquals("", text.getName().toString());
    }

    @Test
    public void nativeSetterReadsTheCurrentText() {
        Text text = Values.newNativeReference(Text.class);
        Byteable ref = (Byteable) text;
        BytesStore<?, ?> store = BytesStore.nativeStoreWithFixedCapacity(ref.maxSize());
        try {
            ref.bytesStore(store, 0, ref.maxSize());
            text.setName("name");
            text.setName(text.getName());
            assertEquals("name", text.getName().toString());
        } finally {
            store.releaseLast();
        }
    }
}
