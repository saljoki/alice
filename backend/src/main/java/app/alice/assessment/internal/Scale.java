package app.alice.assessment.internal;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

/** How an item is answered. Sent to the client as it stands in the config file. */
@JsonInclude(JsonInclude.Include.NON_NULL)
record Scale(Type type, @Nullable List<Option> options, @Nullable Integer min, @Nullable Integer max,
        @Nullable String minLabel, @Nullable String maxLabel) {

    enum Type {
        CHOICE, SLIDER,
        /** Only for the safety question. 1 is yes. */
        YES_NO
    }

    record Option(int value, String label) {
    }

    Scale {
        boolean complete = switch (type) {
            case CHOICE -> options != null && options.size() > 1 && min == null && max == null && isUnbroken(options);
            case SLIDER -> options == null && min != null && max != null && min < max && minLabel != null && maxLabel != null;
            case YES_NO -> options == null && min == null && max == null;
        };
        if (!complete) {
            throw new IllegalArgumentException("A " + type + " scale has too much, too little or a gap");
        }
    }

    int lowest() {
        return switch (type) {
            case CHOICE -> options.getFirst().value();
            case SLIDER -> min;
            case YES_NO -> 0;
        };
    }

    int highest() {
        return switch (type) {
            case CHOICE -> options.getLast().value();
            case SLIDER -> max;
            case YES_NO -> 1;
        };
    }

    boolean accepts(@Nullable Integer answer) {
        return answer != null && answer >= lowest() && answer <= highest();
    }

    Scale withLabels(Map<Integer, String> labels) {
        return options == null ? this
                : new Scale(type, options.stream().map(option -> new Option(option.value(), labels.get(option.value()))).toList(),
                        null, null, null, null);
    }

    /** The answer in the words the user saw. */
    String describe(int answer) {
        return switch (type) {
            case CHOICE -> options.get(answer - lowest()).label();
            case SLIDER -> answer + " (" + min + " is " + minLabel + ", " + max + " is " + maxLabel + ")";
            case YES_NO -> answer == 1 ? "Yes" : "No";
        };
    }

    /** Reversing an answer only works when no value is missing in between. */
    private static boolean isUnbroken(List<Option> options) {
        return IntStream.range(1, options.size())
                .allMatch(i -> options.get(i).value() == options.get(i - 1).value() + 1);
    }
}
