package app.alice.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Reads config files strictly: an unknown field, a missing number or a duplicate key stops the application from
 * starting. Validate values in the compact constructor of the record you read.
 */
@Component
public class ConfigFiles {

    private static final String ROOT = "classpath:/config/";

    private final YAMLMapper yaml = YAMLMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS)
            .build();
    private final PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
    private final String releaseId;

    ConfigFiles() {
        String version = load("release.yaml", ReleaseFile.class).version();
        this.releaseId = version + "+" + fingerprint();
    }

    /** Reads one file, for example {@code load("safety.yaml", SafetyFile.class)}. */
    public <T> T load(String name, Class<T> type) {
        return read(resolver.getResource(ROOT + name), type);
    }

    /** Reads every file that matches, in name order, for example {@code loadAll("catalogue/*.yaml", CatalogueFile.class)}. */
    public <T> List<T> loadAll(String pattern, Class<T> type) {
        return Arrays.stream(find(pattern)).map(resource -> read(resource, type)).toList();
    }

    /** Every file as plain maps and lists, by its path below {@code config}. For checks that must see everything. */
    Map<String, Object> trees() {
        Map<String, Object> trees = new TreeMap<>();
        for (Resource resource : find("**/*.yaml")) {
            trees.put(nameOf(resource), read(resource, Object.class));
        }
        return trees;
    }

    /** Identifies every value in force. Store it with each decision, safety event and plan. */
    public String releaseId() {
        return releaseId;
    }

    private <T> T read(Resource resource, Class<T> type) {
        try (InputStream in = resource.getInputStream()) {
            return yaml.readValue(in, type);
        } catch (IOException e) {
            throw new UncheckedIOException("Can't read config file " + resource, e);
        }
    }

    private static String nameOf(Resource resource) {
        try {
            String url = resource.getURL().toString();
            return url.substring(url.lastIndexOf("/config/") + "/config/".length());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Resource[] find(String pattern) {
        try {
            Resource[] found = resolver.getResources(ROOT + pattern);
            Arrays.sort(found, Comparator.comparing(Resource::getFilename));
            return found;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String fingerprint() {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (Resource resource : find("**/*.yaml")) {
                digest.update(resource.getFilename().getBytes(StandardCharsets.UTF_8));
                digest.update(resource.getContentAsByteArray());
            }
            return HexFormat.of().formatHex(digest.digest()).substring(0, 12);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** {@code release.yaml} also holds the switches read through {@link Release}. */
    record ReleaseFile(String version, Release.Offered offered) {
    }
}
