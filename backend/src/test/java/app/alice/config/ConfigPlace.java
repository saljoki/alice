package app.alice.config;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Somewhere in the config, named as the release gate names it: {@code safety.yaml > triggers > s2}.
 *
 * @param shown collects the way to each value whose text was read
 */
record ConfigPlace(String path, Object value, Set<String> shown) {

    boolean has(String name) {
        return value instanceof Map<?, ?> map && map.containsKey(name);
    }

    ConfigPlace at(String way) {
        ConfigPlace place = this;
        for (String name : way.split(" > ")) {
            String from = place.path;
            place = place.parts().stream().filter(part -> part.name().equals(name)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("There is no \"%s\" in %s".formatted(name, from)));
        }
        return place;
    }

    /** What is directly below, or nothing for a single value. */
    List<ConfigPlace> parts() {
        if (value instanceof Map<?, ?> map) {
            return map.entrySet().stream().map(entry -> part(entry.getKey(), entry.getValue())).toList();
        }
        List<?> list = value instanceof List<?> items ? items : List.of();
        return IntStream.range(0, list.size()).mapToObj(i -> part(
                list.get(i) instanceof Map<?, ?> map && map.get("id") != null ? map.get("id") : i + 1, list.get(i))).toList();
    }

    private ConfigPlace part(Object name, Object content) {
        return new ConfigPlace(path.isEmpty() ? name.toString() : path + " > " + name, content, shown);
    }

    String name() {
        return path.substring(path.lastIndexOf(" > ") < 0 ? 0 : path.lastIndexOf(" > ") + 3);
    }

    boolean isSingleValue() {
        return !(value instanceof Map<?, ?> || value instanceof Collection<?>);
    }

    String text() {
        if (value == null || !isSingleValue()) {
            throw new IllegalArgumentException(path + " isn't a single value");
        }
        shown.add(path);
        return value.toString().strip().replaceFirst("^(\\d+)\\.0$", "$1");
    }

    String text(String way) {
        return at(way).text();
    }

    boolean isTrue(String name) {
        return has(name) && text(name).equals("true");
    }

    /** What to write about each part, one after the other. */
    String each(String between, Function<ConfigPlace, String> writer) {
        return parts().stream().map(writer).collect(Collectors.joining(between));
    }

    /** The texts of a list, with commas between them. */
    String list(String name) {
        return at(name).each(", ", ConfigPlace::text);
    }
}
