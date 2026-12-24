package app.alice.identity.internal;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.alice.common.ApiException;
import app.alice.identity.Consents.Choice;
import app.alice.identity.Consents.Type;

/** The wording a user agrees to, from {@code config/consents.yaml}. */
record ConsentWordings(String status, List<Wording> consents) {

    record Wording(Type type, String version, boolean required, String title, String text) {
    }

    ConsentWordings {
        Set<Type> types = EnumSet.noneOf(Type.class);
        consents.forEach(wording -> types.add(wording.type()));
        if (consents.size() != Type.values().length || types.size() != consents.size()) {
            throw new IllegalArgumentException("config/consents.yaml needs each type of consent exactly once");
        }
    }

    List<Type> required() {
        return consents.stream().filter(Wording::required).map(Wording::type).toList();
    }

    /** The version of the text shown now. */
    String current(Type type) {
        return consents.stream().filter(wording -> wording.type() == type).findFirst().orElseThrow().version();
    }

    /** Agreeing to a text that isn't the current one doesn't count. */
    void requireCurrent(Type type, String wordingVersion) {
        if (!current(type).equals(wordingVersion)) {
            throw ApiException.invalid("invalid_wording_version", "The wording has changed. Show the current one");
        }
    }

    void requireValidForSignup(List<Choice> choices) {
        Map<Type, Choice> byType = new EnumMap<>(Type.class);
        for (Choice choice : choices) {
            if (byType.put(choice.type(), choice) != null) {
                throw ApiException.invalid("invalid_consents", "A type of consent is there twice");
            }
        }
        for (Type type : required()) {
            if (!byType.containsKey(type) || !byType.get(type).given()) {
                throw ApiException.invalid("consent_required", "A required consent is missing");
            }
        }
        choices.forEach(choice -> requireCurrent(choice.type(), choice.wordingVersion()));
    }
}
