/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.chronicle.values;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.Test;
import static org.junit.Assert.*;

public class HeapSmallAtomicAddTest extends ValuesTestCommon {
    interface ShortCounter {
        short getCount();
        void setCount(short value);
        short addAtomicCount(short delta);
        boolean compareAndSwapCount(short expected, short value);
    }

    interface ShortCounters {
        @Array(length = 2)
        short getCountAt(int index);
        void setCountAt(int index, short value);
        short addAtomicCountAt(int index, short delta);
        boolean compareAndSwapCountAt(int index, short expected, short value);
    }

    interface ByteCounter {
        byte getCount();
        void setCount(byte value);
        byte addAtomicCount(byte delta);
        boolean compareAndSwapCount(byte expected, byte value);
    }

    interface CharCounter {
        char getCount();
        void setCount(char value);
        char addAtomicCount(char delta);
        boolean compareAndSwapCount(char expected, char value);
    }

    @Test
    public void shortResultCanBeUsedInTheNextCompareAndSwap() {
        ShortCounter counter = Values.newHeapInstance(ShortCounter.class);
        counter.setCount(Short.MAX_VALUE);
        assertEquals(Short.MIN_VALUE, counter.addAtomicCount((short) 1));
        assertEquals(Short.MIN_VALUE, counter.getCount());
        assertEquals(Short.MAX_VALUE, counter.addAtomicCount((short) -1));
        assertTrue(counter.compareAndSwapCount(Short.MAX_VALUE, (short) 5));
        counter.setCount(Short.MIN_VALUE);
        assertEquals(Short.MAX_VALUE, counter.addAtomicCount((short) -1));
        assertTrue(counter.compareAndSwapCount(Short.MAX_VALUE, (short) 6));
    }

    @Test
    public void arrayWrapPreservesNeighbourAndMatchesCompareAndSwap() {
        ShortCounters counters = Values.newHeapInstance(ShortCounters.class);
        counters.setCountAt(0, (short) 17);
        counters.setCountAt(1, Short.MAX_VALUE);
        assertEquals(Short.MIN_VALUE, counters.addAtomicCountAt(1, (short) 1));
        assertTrue(counters.compareAndSwapCountAt(1, Short.MIN_VALUE, (short) 4));
        assertEquals(17, counters.getCountAt(0));
        assertEquals(4, counters.getCountAt(1));
    }

    @Test
    public void concurrentAddsAreAllRepresentedAcrossTheShortBoundary() throws Exception {
        ShortCounter value = Values.newHeapInstance(ShortCounter.class);
        value.setCount((short) 32000);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Callable<Void> increment = () -> {
                start.await();
                for (int i = 0; i < 2000; i++)
                    value.addAtomicCount((short) 1);
                return null;
            };
            Future<Void> first = workers.submit(increment);
            Future<Void> second = workers.submit(increment);
            start.countDown();
            first.get();
            second.get();
            assertEquals((short) 36000, value.getCount());
            assertTrue(value.compareAndSwapCount((short) 36000, (short) 0));
        } finally {
            workers.shutdownNow();
        }
    }

    @Test
    public void signedByteAndUnsignedCharKeepTheirWidths() {
        ByteCounter bytes = Values.newHeapInstance(ByteCounter.class);
        bytes.setCount(Byte.MAX_VALUE);
        assertEquals(Byte.MIN_VALUE, bytes.addAtomicCount((byte) 1));
        assertTrue(bytes.compareAndSwapCount(Byte.MIN_VALUE, (byte) 1));
        CharCounter chars = Values.newHeapInstance(CharCounter.class);
        chars.setCount(Character.MAX_VALUE);
        assertEquals(0, chars.addAtomicCount((char) 1));
        assertTrue(chars.compareAndSwapCount((char) 0, 'a'));
    }
}
