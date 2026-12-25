package app.alice.privacy.internal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Remembers outside the database which accounts were deleted, because a restored backup has forgotten it. One empty
 * file per account, named after the internal ID. In production the folder is a storage bucket mounted into the jobs.
 */
@Component
class DeletionLog {

    private static final Logger log = LoggerFactory.getLogger(DeletionLog.class);

    private final String folder;

    DeletionLog(@Value("${alice.privacy.deletion-log:}") String folder) {
        this.folder = folder;
    }

    /** Fails if deletions couldn't be remembered. Call it before deleting anything. */
    Path folder() {
        if (!StringUtils.hasText(folder) || !Files.isDirectory(Path.of(folder))) {
            log.error("alice.privacy.deletion-log must name an existing folder outside the database");
            throw new IllegalStateException("No folder for the deletion log");
        }
        return Path.of(folder);
    }

    void remember(UUID userId) {
        try {
            Files.write(folder().resolve(userId.toString()), new byte[0]);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    List<UUID> remembered() {
        try (Stream<Path> files = Files.list(folder())) {
            return files.map(file -> UUID.fromString(file.getFileName().toString())).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
