/*
 * Copyright 2013-2025 chronicle.software; SPDX-License-Identifier: Apache-2.0
 */
package net.openhft.chronicle.values;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ValueClassResourceTest {
    private static final String CHILD = "fixture.application.ResourceChild";
    private static final String PARENT = "fixture.application.ResourceParent";

    @Test
    public void laterResourceAllowsBothFactoriesToRetry() throws Exception {
        verifyInFreshCompiler("BRIDGE");
    }

    @Test
    public void reusedCompilerCanRetryAfterModelLookupFails() throws Exception {
        verifyInFreshCompiler("OFF");
    }

    private static void verifyInFreshCompiler(String mode) throws Exception {
        // The shared compiler also retains source units from unrelated generation tests.
        List<String> command = new ArrayList<>();
        command.add(Paths.get(System.getProperty("java.home"), "bin", "java").toString());
        for (String arg : ManagementFactory.getRuntimeMXBean().getInputArguments())
            if (arg.startsWith("--add-opens=") || arg.startsWith("--add-exports="))
                command.add(arg);
        command.add("-Dchronicle_values_custom_class_loading=" + mode);
        command.add("-Dchronicle.analytics.disable=true");
        command.add("-classpath");
        command.add(System.getProperty("java.class.path"));
        command.add(ValueClassResourceTest.class.getName());
        command.add(mode);
        Path output = Files.createTempFile("values-resource-", ".log");
        try {
            Process child = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(output.toFile()).start();
            try {
                assertTrue("Value generation timed out in " + mode, child.waitFor(90, TimeUnit.SECONDS));
                assertEquals(new String(Files.readAllBytes(output), StandardCharsets.UTF_8), 0, child.exitValue());
            } finally {
                child.destroyForcibly();
            }
        } finally {
            Files.deleteIfExists(output);
        }
    }

    public static void main(String[] args) throws Exception {
        assertEquals(args[0], BytecodeGen.getCustomClassLoadingOption().name());
        for (boolean heap : new boolean[]{true, false}) {
            for (String hidden : new String[]{CHILD, PARENT}) {
                FixtureLoader loader = new FixtureLoader();
                Class<?> child = loader.loadClass(CHILD);
                loader.watched = resource(hidden);
                loader.hide = true;
                assertMissing(child, heap, hidden);
                assertMissing(child, heap, hidden);
                loader.hide = false;
                assertTrue(child.isInstance(create(child, heap)));
            }
            FixtureLoader loader = new FixtureLoader();
            Class<?> parent = loader.loadClass(PARENT);
            assertTrue(parent.isInstance(Values.newHeapInstance(parent)));
            Class<?> child = loader.loadClass(CHILD);
            loader.watched = resource(CHILD);
            loader.hide = true;
            if (BytecodeGen.getClassLoader(child) == loader) {
                assertFalse(Values.isValueInterfaceOrImplClass(child));
                assertMissing(child, heap, CHILD);
            }
            loader.hide = false;
            assertTrue(Values.isValueInterfaceOrImplClass(child));
            assertTrue(child.isInstance(create(child, heap)));
        }
    }

    private static void assertMissing(Class<?> type, boolean heap, String missing) {
        ImplGenerationFailedException ex = assertThrows(ImplGenerationFailedException.class, () -> create(type, heap));
        assertTrue(ex.getCause() instanceof FileNotFoundException);
        assertTrue(ex.getCause().getMessage().contains(resource(missing)));
    }

    private static Object create(Class<?> child, boolean heap) {
        return heap ? Values.newHeapInstance(child) : Values.newNativeReference(child);
    }

    private static final class FixtureLoader extends ClassLoader {
        String watched;
        boolean hide;

        FixtureLoader() {
            super(ValueClassResourceTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (!name.equals(CHILD) && !name.equals(PARENT))
                return super.loadClass(name, resolve);
            Class<?> loaded = findLoadedClass(name);
            if (loaded == null) {
                try (InputStream input = getParent().getResourceAsStream(resource(name))) {
                    assertNotNull(input);
                    ByteArrayOutputStream output = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    for (int n; (n = input.read(buf)) != -1; )
                        output.write(buf, 0, n);
                    byte[] bytes = output.toByteArray();
                    loaded = defineClass(name, bytes, 0, bytes.length);
                } catch (IOException ex) {
                    throw new ClassNotFoundException(name, ex);
                }
            }
            if (resolve)
                resolveClass(loaded);
            return loaded;
        }

        @Override
        public URL getResource(String name) {
            if (hide && name.equals(watched))
                return null;
            return super.getResource(name);
        }
    }

    static String resource(String name) {
        return name.replace('.', '/') + ".class";
    }
}
