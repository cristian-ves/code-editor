package com.cunoc.contactoalien.api.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.stereotype.Component;

/** The RARS simulator, which travels inside the API. It is copied to a temporary file the first time it is needed. */
@Component
class RarsJar {

    private static final String RESOURCE = "/tools/rars1_6.jar";

    private Path file;

    synchronized Path path() throws IOException {
        if (file == null || !Files.exists(file)) {
            try (InputStream jar = RarsJar.class.getResourceAsStream(RESOURCE)) {
                if (jar == null) {
                    throw new IOException("Missing resource: " + RESOURCE);
                }
                Path copy = Files.createTempFile("rars-", ".jar");
                copy.toFile().deleteOnExit();
                Files.copy(jar, copy, StandardCopyOption.REPLACE_EXISTING);
                file = copy;
            }
        }
        return file;
    }
}
