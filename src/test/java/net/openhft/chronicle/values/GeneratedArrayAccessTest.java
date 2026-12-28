/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.chronicle.values;

import net.openhft.chronicle.bytes.Byteable;
import net.openhft.chronicle.bytes.Bytes;
import net.openhft.chronicle.bytes.BytesMarshallable;
import net.openhft.chronicle.bytes.BytesStore;
import org.junit.Test;

import static org.junit.Assert.*;

public class GeneratedArrayAccessTest {
    public interface Amounts {
        @Array(length = 2)
        float getPriceAt(int index);
        void setPriceAt(int index, float value);
        float addPriceAt(int index, float addition);
        @Array(length = 3)
        double getTotalAt(int index);
        void setTotalAt(int index, double value);
        double addTotalAt(int index, double addition);
    }

    public interface Labels extends Copyable<Labels> {
        @Array(length = 2)
        CharSequence getNameAt(int index);
        void setNameAt(int index, @MaxUtf8Length(8) CharSequence name);
        StringBuilder getUsingNameAt(int index, StringBuilder using);
        @Array(length = 3)
        CharSequence getTagAt(int index);
        void setTagAt(int index, @NotNull @MaxUtf8Length(8) CharSequence tag);
        StringBuilder getUsingTagAt(int index, StringBuilder using);
    }

    public enum Colour { RED, BLUE }

    public interface Markers {
        Colour getColour();
        void setVolatileColour(Colour colour);
        @Array(length = 2)
        Colour getMarkAt(int index);
        void setVolatileMarkAt(int index, Colour colour);
    }

    public interface Dates {
        java.util.Date getDate();
        void setVolatileDate(java.util.Date date);
        @Array(length = 2)
        java.util.Date getDayAt(int index);
        void setVolatileDayAt(int index, java.util.Date date);
    }

    public interface Name extends Copyable<Name> {
        CharSequence getName();
        void setName(@NotNull @MaxUtf8Length(8) CharSequence name);
        StringBuilder getUsingName(StringBuilder using);
    }

    @Test
    public void heapVolatileSettersAndEnumArrayMarshall() {
        Markers source = Values.newHeapInstance(Markers.class);
        source.setVolatileColour(Colour.RED);
        source.setVolatileMarkAt(1, Colour.BLUE);
        Markers copy = Values.newHeapInstance(Markers.class);
        Bytes<?> bytes = Bytes.allocateElasticOnHeap();
        try {
            ((BytesMarshallable) source).writeMarshallable(bytes);
            ((BytesMarshallable) copy).readMarshallable(bytes);
            assertEquals(Colour.RED, copy.getColour());
            assertNull(copy.getMarkAt(0));
            assertEquals(Colour.BLUE, copy.getMarkAt(1));
        } finally {
            bytes.releaseLast();
        }
    }

    @Test
    public void heapVolatileDateSettersSelectTheRequestedField() {
        Dates dates = Values.newHeapInstance(Dates.class);
        java.util.Date first = new java.util.Date(1234);
        java.util.Date second = new java.util.Date(4321);
        dates.setVolatileDate(first);
        dates.setVolatileDayAt(0, first);
        dates.setVolatileDayAt(1, second);
        assertEquals(first, dates.getDate());
        assertEquals(first, dates.getDayAt(0));
        assertEquals(second, dates.getDayAt(1));
    }

    @Test
    public void copiesNonNullScalarViaGetUsing() {
        Name source = Values.newNativeReference(Name.class);
        Byteable ref = (Byteable) source;
        BytesStore<?, ?> store = BytesStore.nativeStoreWithFixedCapacity(ref.maxSize());
        try {
            ref.bytesStore(store, 0, ref.maxSize());
            source.setName("hello");
            Name copy = Values.newHeapInstance(Name.class);
            copy.copyFrom(source);
            source.setName("changed");
            assertEquals("hello", copy.getName().toString());
        } finally {
            store.releaseLast();
        }
    }

    @Test
    public void copiesNativeTextArraysViaGetUsing() {
        Labels source = Values.newNativeReference(Labels.class);
        Byteable ref = (Byteable) source;
        BytesStore<?, ?> store = BytesStore.nativeStoreWithFixedCapacity(ref.maxSize());
        try {
            ref.bytesStore(store, 0, ref.maxSize());
            source.setNameAt(0, "first");
            source.setNameAt(1, null);
            source.setTagAt(2, "third");
            Labels copy = Values.newHeapInstance(Labels.class);
            copy.copyFrom(source);
            source.setNameAt(0, "other");
            assertEquals("first", copy.getNameAt(0).toString());
            assertNull(copy.getNameAt(1));
            assertEquals("third", copy.getTagAt(2).toString());
        } finally {
            store.releaseLast();
        }
    }

    @Test
    public void addsToOneFloatingPointElement() {
        checkAddition(Values.newHeapInstance(Amounts.class));
        Amounts amounts = Values.newNativeReference(Amounts.class);
        Byteable ref = (Byteable) amounts;
        BytesStore<?, ?> store = BytesStore.nativeStoreWithFixedCapacity(ref.maxSize());
        try {
            ref.bytesStore(store, 0, ref.maxSize());
            checkAddition(amounts);
        } finally {
            store.releaseLast();
        }
    }

    private static void checkAddition(Amounts amounts) {
        amounts.setPriceAt(0, 11);
        amounts.setTotalAt(2, 13);
        amounts.setPriceAt(1, 2.5f);
        amounts.setTotalAt(1, 2.5);
        assertEquals(3.75f, amounts.addPriceAt(1, 1.25f), 0);
        assertEquals(3.75, amounts.addTotalAt(1, 1.25), 0);
        assertEquals(3.75f, amounts.getPriceAt(1), 0);
        assertEquals(3.75, amounts.getTotalAt(1), 0);
        assertEquals(11f, amounts.getPriceAt(0), 0);
        assertEquals(13.0, amounts.getTotalAt(2), 0);
    }

    @Test
    public void initialisesIndependentHeapTextElements() {
        Labels labels = Values.newHeapInstance(Labels.class);
        labels.setNameAt(0, "first");
        labels.setNameAt(1, null);
        labels.setTagAt(2, "third");
        Labels copy = Values.newHeapInstance(Labels.class);
        copy.copyFrom(labels);
        assertEquals("first", copy.getNameAt(0).toString());
        assertNull(copy.getNameAt(1));
        Bytes<?> bytes = Bytes.allocateElasticOnHeap();
        try {
            ((BytesMarshallable) labels).writeMarshallable(bytes);
            ((BytesMarshallable) copy).readMarshallable(bytes);
        } finally {
            bytes.releaseLast();
        }
        labels.setNameAt(0, "changed");
        assertEquals("first", copy.getNameAt(0).toString());
        assertNull(copy.getNameAt(1));
        assertEquals("", copy.getTagAt(1).toString());
        assertEquals("third", copy.getTagAt(2).toString());
    }
}
