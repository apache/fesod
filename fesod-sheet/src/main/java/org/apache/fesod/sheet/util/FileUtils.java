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

package org.apache.fesod.sheet.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.fesod.common.util.IoUtils;
import org.apache.fesod.sheet.exception.ExcelAnalysisException;
import org.apache.fesod.sheet.exception.ExcelCommonException;
import org.apache.poi.util.TempFile;

/**
 * File I/O and temporary file management for spreadsheet processing.
 */
@Slf4j
public class FileUtils {
    public static final String POI_FILES = "poifiles";
    public static final String EX_CACHE = "excache";

    /**
     * A UUID helps avoid permission conflicts between applications sharing the system temporary directory.
     */
    @Getter
    @Setter
    private static String tempFilePrefix =
            System.getProperty(TempFile.JAVA_IO_TMPDIR) + File.separator + UUID.randomUUID() + File.separator;
    /**
     * Changing this path has no effect on the directory used by {@link FesodTempFileCreationStrategy}.
     */
    @Getter
    @Setter
    private static String poiFilesPath = tempFilePrefix + POI_FILES + File.separator;
    /**
     * Path prefix for Fesod cache directories. Include a trailing file separator.
     */
    @Getter
    @Setter
    private static String cachePath = tempFilePrefix + EX_CACHE + File.separator;

    private static final int WRITE_BUFF_SIZE = 8192;

    private FileUtils() {}

    static {
        File tempFile = new File(tempFilePrefix);
        createDirectory(tempFile);
        tempFile.deleteOnExit();
        File cacheFile = new File(cachePath);
        createDirectory(cacheFile);
    }

    /**
     * Reads the file into a single byte array and closes the input stream.
     * The file size must fit in an {@code int}.
     *
     * @param file The file to read.
     * @return The contents of the file.
     * @throws IOException If the file does not exist, is a directory, cannot be read, or reading fails.
     */
    public static byte[] readFileToByteArray(final File file) throws IOException {
        try (InputStream in = openInputStream(file)) {
            final long fileLength = file.length();
            return fileLength > 0 ? IoUtils.toByteArray(in, (int) fileLength) : IoUtils.toByteArray(in);
        }
    }

    /**
     * Opens the file for reading. The caller must close the returned stream.
     *
     * @param file The file to open.
     * @return A new input stream for the file.
     * @throws FileNotFoundException If the file does not exist.
     * @throws IOException           If the file is a directory or cannot be read.
     */
    public static FileInputStream openInputStream(final File file) throws IOException {
        if (!file.exists()) {
            throw new FileNotFoundException("File '" + file + "' does not exist");
        }
        if (file.isDirectory()) {
            throw new IOException("File '" + file + "' exists but is a directory");
        }
        if (!file.canRead()) {
            throw new IOException("File '" + file + "' cannot be read");
        }
        return new FileInputStream(file);
    }

    /**
     * Copies the input stream into the file and closes the stream even if the copy fails.
     *
     * @param file        The file to write, created or overwritten.
     * @param inputStream The stream to copy from.
     * @throws ExcelAnalysisException If the copy fails or closing the input stream throws an {@link IOException}.
     */
    public static void writeToFile(File file, InputStream inputStream) {
        writeToFile(file, inputStream, true);
    }

    /**
     * Copies the input stream into the file.
     *
     * @param file             The file to write, created or overwritten.
     * @param inputStream      The stream to copy from.
     * @param closeInputStream If {@code true}, close the input stream even if the copy fails.
     *                         If {@code false}, leave it open.
     * @throws ExcelAnalysisException If the copy fails or closing the input stream throws an {@link IOException}.
     */
    public static void writeToFile(File file, InputStream inputStream, boolean closeInputStream) {
        if (!closeInputStream) {
            copyToFile(file, inputStream);
            return;
        }
        try (InputStream in = inputStream) {
            copyToFile(file, in);
        } catch (IOException e) {
            throw new ExcelAnalysisException("Can not close 'inputStream'", e);
        }
    }

    private static void copyToFile(File file, InputStream inputStream) {
        try (OutputStream outputStream = Files.newOutputStream(file.toPath())) {
            int bytesRead;
            byte[] buffer = new byte[WRITE_BUFF_SIZE];
            while ((bytesRead = inputStream.read(buffer, 0, WRITE_BUFF_SIZE)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
        } catch (Exception e) {
            throw new ExcelAnalysisException("Can not create temporary file!", e);
        }
    }

    /**
     * Replaces POI's global temporary file strategy with {@link FesodTempFileCreationStrategy}.
     * The strategy creates the directory on first use.
     */
    public static void createPoiFilesDirectory() {
        TempFile.setTempFileCreationStrategy(new FesodTempFileCreationStrategy());
    }

    /**
     * Creates a uniquely named cache directory.
     *
     * @return The created directory.
     * @throws ExcelCommonException If the directory cannot be created.
     */
    public static File createCacheTmpFile() {
        return createDirectory(new File(cachePath + UUID.randomUUID()));
    }

    /**
     * Returns a file with the given name in the temporary directory, creating the directory if needed. The file
     * itself is not created.
     *
     * @param fileName The name of the file.
     * @return The file in the temporary directory.
     * @throws ExcelCommonException If the temporary directory cannot be created.
     */
    public static File createTmpFile(String fileName) {
        File directory = createDirectory(new File(tempFilePrefix));
        return new File(directory, fileName);
    }

    /**
     * Creates the directory and any missing parents. Existing paths are accepted even if they are files.
     *
     * @param directory The directory to create.
     * @return The same directory.
     * @throws ExcelCommonException If the directory cannot be created.
     */
    public static File createDirectory(File directory) {
        if (!directory.exists() && !directory.mkdirs()) {
            throw new ExcelCommonException("Cannot create directory:" + directory.getAbsolutePath());
        }
        return directory;
    }

    /**
     * Attempts to delete a file or recursively delete a directory and its contents.
     * Deletes symbolic links and NTFS junctions without following them.
     * Ignores missing files and logs a warning for other I/O failures when reading attributes or deleting files.
     *
     * @param file The file or directory to delete.
     */
    public static void delete(File file) {
        BasicFileAttributes attributes;
        try {
            attributes = Files.readAttributes(file.toPath(), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        } catch (NoSuchFileException e) {
            return;
        } catch (IOException e) {
            log.warn("Cannot read file attributes: {}", file, e);
            return;
        }
        // Delete symbolic links and NTFS junctions (reported as "other") directly without traversing targets
        if (attributes.isSymbolicLink() || attributes.isOther() || !attributes.isDirectory()) {
            deleteOrWarn(file);
            return;
        }
        File[] childFiles = file.listFiles();
        if (childFiles != null) {
            for (File childFile : childFiles) {
                delete(childFile);
            }
        }
        deleteOrWarn(file);
    }

    private static void deleteOrWarn(File file) {
        try {
            Files.deleteIfExists(file.toPath());
        } catch (IOException e) {
            log.warn("Can not delete file: {}", file.getAbsolutePath(), e);
        }
    }
}
