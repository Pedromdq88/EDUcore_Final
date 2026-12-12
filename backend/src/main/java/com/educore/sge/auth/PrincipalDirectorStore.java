package com.educore.sge.auth;

import java.nio.file.*;
import java.io.IOException;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PrincipalDirectorStore {
    private final JdbcTemplate jdbc;
    private final Path directory;

    public PrincipalDirectorStore(JdbcTemplate jdbc,
            @Value("${educore.directorship.directory:${user.home}/.educore/directorship}") String directory) {
        this.jdbc = jdbc;
        this.directory = Path.of(directory);
    }

    String read(String tenant) {
        List<String> saved = jdbc.queryForList(
                "SELECT successor_id FROM leadership_changes WHERE tenant_id=? ORDER BY id DESC LIMIT 1",
                String.class, tenant);
        if (!saved.isEmpty()) return saved.getFirst();
        // V5 podía elegir un director por orden de ID. Nunca asumir esa elección en una escuela existente.
        try {
            return Files.readString(directory.resolve(AuthService.hashToken(tenant) + ".txt")).strip();
        } catch (NoSuchFileException absent) {
            return null;
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo leer la dirección anterior", ex);
        }
    }

    @Transactional
    public void save(String tenant, String account) {
        String previous = read(tenant);
        if (jdbc.update("""
            UPDATE tenants t JOIN auth_users u ON u.tenant_id=t.id
            SET t.principal_director_id=u.id
            WHERE t.id=? AND u.id=? AND u.enabled=1 AND u.role='DIRECTOR'
            """, tenant, account) != 1) throw new IllegalStateException("Director no disponible");
        jdbc.update("INSERT INTO leadership_changes(tenant_id,previous_id,successor_id) VALUES(?,?,?)",
                tenant, previous, account);
    }
}
