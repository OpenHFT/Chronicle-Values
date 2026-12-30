/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.chronicle.values;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.Assert.*;

/**
 * Regression test for issue #42: when generated-source dumping is enabled the
 * generated heap/native Java source is written to disk so it can be stepped
 * through in a debugger.
 */
public class DumpGeneratedSourceTest {

    @Rule
    public final TemporaryFolder temporary = TemporaryFolder.builder().assureDeletion().build();

    private String savedDump;
    private String savedDir;
    private String savedConsoleDump;

    @Before
    public void saveProperties() {
        savedDump = System.getProperty(ValueModel.DUMP_SOURCE_FILES_PROPERTY);
        savedDir = System.getProperty(ValueModel.GENERATED_SOURCE_DIR_PROPERTY);
        savedConsoleDump = System.getProperty("chronicle.values.dumpCode");
    }

    @After
    public void restoreProperties() {
        restore(ValueModel.DUMP_SOURCE_FILES_PROPERTY, savedDump);
        restore(ValueModel.GENERATED_SOURCE_DIR_PROPERTY, savedDir);
        restore("chronicle.values.dumpCode", savedConsoleDump);
    }

    private static void restore(String key, String value) {
        if (value == null)
            System.clearProperty(key);
        else
            System.setProperty(key, value);
    }

    @Test
    public void dumpingDisabledByDefault() {
        System.clearProperty(ValueModel.DUMP_SOURCE_FILES_PROPERTY);
        System.setProperty("chronicle.values.dumpCode", "true");
        System.setProperty(ValueModel.GENERATED_SOURCE_DIR_PROPERTY, temporary.getRoot().getPath());
        assertNull(ValueModel.generatedSourceDir());
        System.setProperty(ValueModel.DUMP_SOURCE_FILES_PROPERTY, "false");
        assertNull(ValueModel.generatedSourceDir());
    }

    @Test
    public void generatedSourceDirHonoursConfiguredDirectory() {
        System.setProperty(ValueModel.DUMP_SOURCE_FILES_PROPERTY, "true");
        System.setProperty(ValueModel.GENERATED_SOURCE_DIR_PROPERTY, "/tmp/some-dump-dir");
        assertEquals(new File("/tmp/some-dump-dir"), ValueModel.generatedSourceDir());
    }

    @Test
    public void generatedSourceIsWrittenToDiskWhenDumping() throws Exception {

        final Path dumpDir = temporary.newFolder("generated-source").toPath();
        // javac can keep the dumped file mapped on Windows. End the compiler's lifetime
        // before JUnit checks that it can delete the generated tree.
        List<String> command = new ArrayList<>();
        command.add(new File(System.getProperty("java.home"), "bin/java").getPath());
        command.add("-Xmx512m");
        if (!"1.8".equals(System.getProperty("java.specification.version"))) {
            command.add("--add-opens=java.base/java.lang=ALL-UNNAMED");
            command.add("--add-opens=jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED");
        }
        command.add("-cp");
        command.add(System.getProperty("java.class.path"));
        command.add(DumpGeneratedSourceTest.class.getName());
        command.add(dumpDir.toString());
        Process compiler = new ProcessBuilder(command).inheritIO().start();
        try {
            assertTrue("source generation timed out", compiler.waitFor(60, TimeUnit.SECONDS));
            assertEquals("source generation failed", 0, compiler.exitValue());
        } finally {
            if (compiler.isAlive())
                compiler.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
        }

        try (Stream<Path> paths = Files.walk(dumpDir)) {
            final List<Path> javaFiles = paths
                    .filter(p -> p.toString().endsWith(".java"))
                    .collect(Collectors.toList());
            assertFalse("expected generated .java source under " + dumpDir + " but found none",
                    javaFiles.isEmpty());
            final boolean forOurType = javaFiles.stream()
                    .anyMatch(p -> p.getFileName().toString().contains("DumpTestValue"));
            assertTrue("expected a dumped source file for DumpTestValue, got " + javaFiles, forOurType);
        }
    }

    public static void main(String[] args) {
        System.setProperty(ValueModel.DUMP_SOURCE_FILES_PROPERTY, "true");
        System.setProperty(ValueModel.GENERATED_SOURCE_DIR_PROPERTY, args[0]);

        // First use of DumpTestValue in this JVM: forces fresh generation via the
        // dump-configured compiler, which writes the source to disk.
        final DumpTestValue value = Values.newHeapInstance(DumpTestValue.class);
        value.num(42);
        value.size(1024L);
        assertEquals(42, value.num());
        assertEquals(1024L, value.size());
    }
}
