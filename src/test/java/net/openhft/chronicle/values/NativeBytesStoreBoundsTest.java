/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.chronicle.values;

import net.openhft.chronicle.bytes.Byteable;
import net.openhft.chronicle.bytes.BytesStore;
import net.openhft.chronicle.bytes.MappedBytesStore;
import net.openhft.chronicle.bytes.MappedFile;
import net.openhft.chronicle.core.OS;
import net.openhft.chronicle.core.io.BackgroundResourceReleaser;
import net.openhft.chronicle.core.io.ReferenceOwner;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.nio.BufferOverflowException;
import java.nio.BufferUnderflowException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.*;

/**
 * Checks that the generated native {@code Byteable.bytesStore(BytesStore, long, long)}
 * rejects out of range regions with the exceptions documented on {@code Byteable}
 * and leaves the reference unchanged when it does.
 */
@SuppressWarnings("rawtypes")
public class NativeBytesStoreBoundsTest extends ValuesTestCommon {

    public interface Point {
        int getX();

        void setX(int x);

        int getY();

        void setY(int y);
    }

    private BytesStore store;
    private BytesStore other;
    private Point point;

    @Before
    public void bind() {
        store = BytesStore.nativeStoreWithFixedCapacity(16);
        other = BytesStore.nativeStoreWithFixedCapacity(16);
        point = Values.newNativeReference(Point.class);
        bytesStore(store, 0, 8);
        point.setX(1);
        point.setY(2);
    }

    @After
    public void releaseStores() {
        store.releaseLast();
        other.releaseLast();
    }

    private void bytesStore(BytesStore bs, long offset, long length) {
        ((Byteable) point).bytesStore(bs, offset, length);
    }

    private void assertUnchanged() {
        Byteable byteable = (Byteable) point;
        assertSame(store, byteable.bytesStore());
        assertEquals(0, byteable.offset());
        assertEquals(1, point.getX());
        assertEquals(2, point.getY());
    }

    @Test
    public void acceptsRegionEndingAtCapacity() {
        bytesStore(other, 8, 8);
        point.setY(7);
        assertEquals(7, other.readInt(12));
        assertEquals(8, ((Byteable) point).offset());
    }

    @Test
    public void rejectsNegativeOffset() {
        try {
            bytesStore(other, -4, 8);
            fail("negative offset accepted");
        } catch (BufferUnderflowException expected) {
            // expected
        }
        assertUnchanged();
    }

    @Test
    public void rejectsOffsetBeforeMappedChunk() throws IOException {
        Path file = Files.createTempFile("values-binding", ".dat");
        long chunkSize = OS.mapAlignment();
        ReferenceOwner owner = ReferenceOwner.temporary("values-binding");
        try (MappedFile mapping = MappedFile.mappedFile(file.toFile(), chunkSize, 0)) {
            MappedBytesStore chunk = mapping.acquireByteStore(owner, chunkSize * 2);
            try {
                long start = chunk.start();
                assertTrue(start > 0);
                assertThrows(BufferUnderflowException.class, () -> bytesStore(chunk, start - 1, 8));
                assertUnchanged();

                bytesStore(chunk, start, 8);
                point.setX(42);
                assertEquals(42, chunk.readInt(start));

                long last = chunk.capacity() - 8;
                bytesStore(chunk, last, 8);
                point.setY(73);
                assertEquals(73, chunk.readInt(last + 4));
                assertThrows(BufferOverflowException.class, () -> bytesStore(chunk, last + 1, 8));
                assertSame(chunk, ((Byteable) point).bytesStore());
                assertEquals(last, ((Byteable) point).offset());
                assertEquals(73, point.getY());
            } finally {
                chunk.release(owner);
            }
        } finally {
            BackgroundResourceReleaser.releasePendingResources();
            Files.deleteIfExists(file);
        }
    }

    @Test
    public void rejectsRegionPastCapacity() {
        try {
            bytesStore(other, 12, 8);
            fail("region past capacity accepted");
        } catch (BufferOverflowException expected) {
            // expected
        }
        assertUnchanged();
    }

    @Test
    public void rejectsOffsetThatOverflows() {
        try {
            bytesStore(other, Long.MAX_VALUE, 8);
            fail("Long.MAX_VALUE offset accepted");
        } catch (BufferOverflowException expected) {
            // expected
        }
        assertUnchanged();
    }

    @Test
    public void rejectsWrongLengthWithoutRebinding() {
        try {
            bytesStore(other, 0, 4);
            fail("wrong length accepted");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        assertUnchanged();
    }
}
