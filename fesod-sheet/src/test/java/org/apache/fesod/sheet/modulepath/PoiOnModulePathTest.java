/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.apache.fesod.sheet.modulepath;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.fesod.sheet.FesodSheet;
import org.apache.fesod.sheet.testkit.Tags;
import org.apache.fesod.sheet.util.FieldUtils;
import org.apache.fesod.sheet.util.PoiUtils;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledForJreRange;
import org.junit.jupiter.api.condition.JRE;
import org.junit.jupiter.api.io.TempDir;

/**
 * Runs Fesod and POI on the module path of a new JVM, where POI does not open its packages to Fesod, and checks the
 * two POI fields that Fesod reads through reflection: without options, and with each option of the FAQ.
 */
@Tag(Tags.MODULE_PATH)
@EnabledForJreRange(min = JRE.JAVA_9)
class PoiOnModulePathTest {

    private static final String ROW_FIELD = "org.apache.poi.hssf.usermodel.HSSFRow.row";

    private static final String SHEET_FIELD = "org.apache.poi.xssf.streaming.SXSSFSheet._sh";

    private static final String FALLBACK_WARNING = " is not accessible to Fesod";

    /**
     * The modules of an application with Fesod and POI.
     */
    private static final String APPLICATION_MODULES = "fesod.sheet,org.apache.poi.ooxml";

    /**
     * The modules of Burningwave Reflection and ToolFactory JVM Driver.
     */
    private static final String FALLBACK_MODULES = "org.burningwave.reflection,io.github.toolfactory.jvm";

    @TempDir
    static Path tempDir;

    private static String modulePath;

    private static String classPath;

    @BeforeAll
    static void createPaths() throws Exception {
        // the classes of Fesod, as the module fesod.sheet, the name derived from fesod-sheet-<version>.jar
        Path classes = Paths.get(FieldUtils.class
                .getProtectionDomain()
                .getCodeSource()
                .getLocation()
                .toURI());
        Path fesodJar = tempDir.resolve("fesod-sheet.jar");
        jar(classes, fesodJar);
        List<Path> classPathEntries = Arrays.stream(
                        System.getProperty("java.class.path").split(File.pathSeparator))
                .map(Paths::get)
                .filter(entry -> !entry.equals(classes))
                .collect(Collectors.toList());
        // POI, Burningwave Reflection and ToolFactory JVM Driver, with the modules they require
        List<Path> modules = modules(
                classPathEntries, "org.apache.poi.ooxml", "org.burningwave.reflection", "io.github.toolfactory.jvm");
        classPathEntries.removeAll(modules);
        modules.add(fesodJar);
        modulePath = join(modules);
        classPath = join(classPathEntries);
    }

    @Test
    void fieldsAreNotAccessibleWithoutOptions() throws Exception {
        // the modules of the fallback are on the module path but not resolved, as if they were missing
        String output = run(APPLICATION_MODULES);

        assertNotOpened(output, ROW_FIELD, "org.apache.poi.hssf.usermodel");
        assertNotOpened(output, SHEET_FIELD, "org.apache.poi.xssf.streaming");
    }

    @Test
    void fieldsAreAccessibleWithTheAddOpensOptions() throws Exception {
        String output = run(
                APPLICATION_MODULES + "," + FALLBACK_MODULES,
                "--add-opens",
                "org.apache.poi.poi/org.apache.poi.hssf.usermodel=fesod.sheet",
                "--add-opens",
                "org.apache.poi.ooxml/org.apache.poi.xssf.streaming=fesod.sheet");

        Assertions.assertTrue(output.contains(ROW_FIELD + ": ok"), output);
        Assertions.assertTrue(output.contains(SHEET_FIELD + ": ok"), output);
        // the packages are open, so the fallback is not used
        Assertions.assertFalse(output.contains(FALLBACK_WARNING), output);
    }

    @Test
    void fieldsAreAccessibleThroughBurningwaveReflection() throws Exception {
        String output = run(APPLICATION_MODULES + "," + FALLBACK_MODULES);

        Assertions.assertTrue(output.contains(ROW_FIELD + ": ok"), output);
        Assertions.assertTrue(output.contains(SHEET_FIELD + ": ok"), output);
        Assertions.assertEquals(1, count(output, ROW_FIELD + FALLBACK_WARNING), output);
        Assertions.assertEquals(1, count(output, SHEET_FIELD + FALLBACK_WARNING), output);
    }

    private static void assertNotOpened(String output, String field, String packageName) {
        String line = Arrays.stream(output.split("\\R"))
                .filter(candidate -> candidate.startsWith(field + ": "))
                .findFirst()
                .orElse("");
        Assertions.assertTrue(line.startsWith(field + ": java.lang.reflect.InaccessibleObjectException: "), output);
        Assertions.assertTrue(line.endsWith(" does not \"opens " + packageName + "\" to module fesod.sheet"), output);
    }

    private static int count(String text, String part) {
        return text.split(Pattern.quote(part), -1).length - 1;
    }

    /**
     * Runs {@link Application} in a new JVM that resolves the given modules, and returns what it prints.
     */
    private static String run(String modules, String... options) throws Exception {
        List<String> command = new ArrayList<>();
        command.add(Paths.get(System.getProperty("java.home"), "bin", "java").toString());
        command.addAll(Arrays.asList(options));
        command.addAll(Arrays.asList(
                "--module-path",
                modulePath,
                "--add-modules",
                modules,
                "--class-path",
                classPath,
                Application.class.getName()));
        File output = Files.createTempFile(tempDir, "output", ".txt").toFile();
        Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(output)
                .start();
        if (!process.waitFor(1, TimeUnit.MINUTES)) {
            process.destroyForcibly();
            Assertions.fail("The JVM did not exit within a minute");
        }
        String text = new String(Files.readAllBytes(output.toPath()), StandardCharsets.UTF_8);
        Assertions.assertEquals(0, process.exitValue(), text);
        return text;
    }

    /**
     * Returns the jars, among the given ones, of the given modules and of the modules they require. The module API is
     * called through reflection because the tests are compiled for Java 8.
     */
    private static List<Path> modules(List<Path> jars, String... names) throws ReflectiveOperationException {
        Class<?> finderClass = Class.forName("java.lang.module.ModuleFinder");
        Method of = finderClass.getMethod("of", Path[].class);
        Method findAll = finderClass.getMethod("findAll");
        Method descriptor = Class.forName("java.lang.module.ModuleReference").getMethod("descriptor");
        Class<?> descriptorClass = Class.forName("java.lang.module.ModuleDescriptor");
        Method name = descriptorClass.getMethod("name");
        Method requires = descriptorClass.getMethod("requires");
        Method requiredName =
                Class.forName("java.lang.module.ModuleDescriptor$Requires").getMethod("name");
        Map<String, Path> jarsByModule = new HashMap<>();
        Map<String, Object> descriptorsByModule = new HashMap<>();
        for (Path jar : jars) {
            if (!Files.isRegularFile(jar) || !jar.toString().endsWith(".jar")) {
                continue;
            }
            try {
                for (Object reference : (Set<?>) findAll.invoke(of.invoke(null, (Object) new Path[] {jar}))) {
                    Object moduleDescriptor = descriptor.invoke(reference);
                    String moduleName = (String) name.invoke(moduleDescriptor);
                    jarsByModule.putIfAbsent(moduleName, jar);
                    descriptorsByModule.putIfAbsent(moduleName, moduleDescriptor);
                }
            } catch (InvocationTargetException e) {
                // a jar from which no module name can be derived
            }
        }
        Set<String> found = new LinkedHashSet<>();
        Deque<String> pending = new ArrayDeque<>(Arrays.asList(names));
        while (!pending.isEmpty()) {
            String moduleName = pending.pop();
            // the modules of the JDK are not among the jars
            if (jarsByModule.containsKey(moduleName) && found.add(moduleName)) {
                for (Object required : (Set<?>) requires.invoke(descriptorsByModule.get(moduleName))) {
                    pending.push((String) requiredName.invoke(required));
                }
            }
        }
        return found.stream().map(jarsByModule::get).collect(Collectors.toList());
    }

    private static void jar(Path classes, Path jar) throws IOException {
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar));
                Stream<Path> files = Files.walk(classes)) {
            for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                output.putNextEntry(
                        new JarEntry(classes.relativize(file).toString().replace(File.separatorChar, '/')));
                Files.copy(file, output);
                output.closeEntry();
            }
        }
    }

    private static String join(List<Path> paths) {
        return paths.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
    }

    /**
     * Uses the two POI fields as Fesod does, and prints for each one {@code ok} or the root cause of the failure.
     */
    public static final class Application {

        public static void main(String[] args) {
            // read by PoiUtils when a template is filled
            print(ROW_FIELD, () -> {
                try (HSSFWorkbook workbook = new HSSFWorkbook()) {
                    PoiUtils.customHeight(workbook.createSheet().createRow(0));
                }
            });
            // read by DimensionWorkbookWriteHandler, which every write loads as a default handler
            print(SHEET_FIELD, () -> FesodSheet.write(new ByteArrayOutputStream())
                    .sheet()
                    .doWrite(Collections.singletonList(Collections.singletonList("value"))));
        }

        private static void print(String field, Action action) {
            String outcome = "ok";
            try {
                action.run();
            } catch (Throwable t) {
                Throwable cause = t;
                while (cause.getCause() != null) {
                    cause = cause.getCause();
                }
                outcome = cause.toString();
            }
            System.out.println(field + ": " + outcome);
        }

        private interface Action {
            void run() throws Exception;
        }
    }
}
