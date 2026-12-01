package com.educore.sge.auth;

import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

@Component
public class PrincipalDirectorStore {
    private static final Logger log = LoggerFactory.getLogger(PrincipalDirectorStore.class);
    private final Path directory;

    public PrincipalDirectorStore(@Value("${educore.directorship.directory:${user.home}/.educore/directorship}") String directory) {
        this.directory = Path.of(directory);
    }

    String read(String tenantId) {
        try {
            return Files.readString(file(tenantId)).strip();
        } catch (NoSuchFileException ex) {
            return null;
        } catch (IOException ex) {
            log.warn("No se pudo leer el registro local de dirección principal.", ex);
            return null;
        }
    }

    void save(String tenantId, String accountId) {
        try {
            Files.createDirectories(directory);
            Path temporary = Files.createTempFile(directory, "director-", ".tmp");
            try {
                Files.writeString(temporary, accountId);
                Files.move(temporary, file(tenantId), StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException ex) {
            throw unavailable(ex);
        }
    }

    private Path file(String tenantId) {
        return directory.resolve(AuthService.hashToken(tenantId) + ".txt");
    }

    private static ResponseStatusException unavailable(IOException cause) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "No se pudo acceder al registro local de dirección principal.", cause);
    }
}
