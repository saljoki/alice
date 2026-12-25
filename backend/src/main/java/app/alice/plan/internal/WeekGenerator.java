package app.alice.plan.internal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.alice.allocation.Allocation;
import app.alice.allocation.Allocation.Journalling;
import app.alice.plan.Activity;
import app.alice.plan.Activity.Pillar;
import app.alice.plan.Activity.Version;
import app.alice.plan.internal.PlanConfig.SlotType;

/**
 * Chooses a week's activities (D-46 to D-49, D-51). There is no chance in it: the same input gives the same week.
 */
final class WeekGenerator {

    private final PlanConfig config;
    private final List<Activity> activities;
    /** Untried first, then the highest score, then the one not seen for longest, then catalogue order. */
    private final Comparator<Option> preference;

    /** @param activities everything offered in the Flexible Plan, in catalogue order */
    WeekGenerator(PlanConfig config, List<Activity> activities) {
        this.config = config;
        this.activities = activities;
        this.preference = Comparator
                .comparing((Option option) -> option.experience.tried())
                .thenComparing(Option::score, Comparator.reverseOrder())
                .thenComparing(option -> option.experience.lastPlannedWeek(), Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(option -> activities.indexOf(option.activity));
    }

    /**
     * @param weekNumber counts the user's plan weeks from 1
     * @param experience by activity ID. Activities the user never had may be missing
     * @param lastWeek   IDs of the activities in the previous plan week
     */
    record Input(Allocation allocation, int daysPerWeek, int minutesPerDay, int weekNumber,
            Map<String, Experience> experience, Set<String> lastWeek) {
    }

    /** @param pillar what the slot is for. A user can swap in an activity from another pillar */
    record Choice(Activity activity, Version version, Pillar pillar, Reason reason, double score) {
    }

    enum Reason {
        /** Nothing else in the pillar was available. */
        ONLY_OPTION,
        /** The user had not had it before. */
        NOT_TRIED_YET,
        HIGHEST_SCORE,
        /** Everything in the pillar has dropped out or is in this week already, so Calm fills the slot. */
        CALM_INSTEAD,
        /** The same goes for Calm. */
        ANYTHING_LEFT,
        CHOSEN_BY_USER
    }

    private record Option(Activity activity, Experience experience, double score) {
    }

    /**
     * @param done IDs of activities already done this week, which keep their place when the rest is planned again
     * @return one choice for every slot that is still open
     */
    List<Choice> generate(Input input, Collection<String> done) {
        List<SlotType> open = openSlots(input, done);
        List<Option> pool = pool(input);
        Set<String> taken = new HashSet<>(done);
        List<Choice> week = new ArrayList<>();
        for (SlotType slot : open) {
            Choice choice = fill(slot, pool.stream().filter(option -> !taken.contains(option.activity.id())).toList(), input);
            taken.add(choice.activity.id());
            week.add(choice);
        }
        return week;
    }

    /**
     * What the user can swap to, best first (D-49). Includes activities that have dropped out, and every type of
     * breathing (D-50), but only the types of journalling that suit the user (D-51).
     *
     * @param pillar   the one that the slot fills
     * @param otherSlots IDs of the other activities this week
     */
    List<Activity> alternatives(Input input, Pillar pillar, String current, Collection<String> otherSlots) {
        boolean journalElsewhere = otherSlots.stream().anyMatch(config.journalling()::containsValue);
        List<Option> options = activities.stream()
                .filter(activity -> !activity.id().equals(current) && !otherSlots.contains(activity.id()))
                .filter(activity -> !config.journalling().containsValue(activity.id())
                        || !journalElsewhere && journalsThatSuit(input).contains(activity.id()))
                .map(activity -> option(activity, input))
                .sorted(preference).toList();
        List<Option> samePillar = options.stream().filter(option -> pillars(option.activity, input).contains(pillar)).toList();
        if (samePillar.size() >= 2) {
            return samePillar.stream().map(Option::activity).toList();
        }
        List<Option> all = new ArrayList<>(samePillar);
        options.stream().filter(option -> !samePillar.contains(option)).forEach(all::add);
        return all.stream().map(Option::activity).toList();
    }

    Choice swapTo(Activity activity, Pillar pillar, Input input) {
        return choice(option(activity, input), pillar, Reason.CHOSEN_BY_USER, input);
    }

    private List<SlotType> openSlots(Input input, Collection<String> done) {
        List<Allocation.FocusArea> areas = input.allocation.focusAreas();
        List<SlotType> order = config.slots().stream().filter(slots -> Set.copyOf(slots.focusAreas()).equals(Set.copyOf(areas)))
                .findFirst().orElseThrow(() -> new IllegalStateException("No slot order for " + areas)).order();
        int count = Math.min(config.week().maxSlots(), input.daysPerWeek);
        List<SlotType> open = new ArrayList<>(order.subList(0, count));
        if (count == 1 && areas.size() == 2) {
            // Two focus areas take turns
            open.set(0, order.get((input.weekNumber - 1) % 2));
        }
        for (String id : done) {
            if (!open.isEmpty()) {
                open.remove(open.stream().filter(slot -> activities.stream()
                        .anyMatch(activity -> activity.id().equals(id) && fits(activity, slot, input)))
                        .findFirst().orElse(open.getLast()));
            }
        }
        return open;
    }

    private Choice fill(SlotType slot, List<Option> free, Input input) {
        List<Option> liked = free.stream().filter(option -> option.score >= config.learning().minimumScore()).toList();

        List<Option> options = liked.stream().filter(option -> fits(option.activity, slot, input)).toList();
        if (!options.isEmpty()) {
            Option best = best(options, input);
            Reason reason = options.size() == 1 ? Reason.ONLY_OPTION
                    : best.experience.tried() ? Reason.HIGHEST_SCORE : Reason.NOT_TRIED_YET;
            return choice(best, slot.pillar(), reason, input);
        }
        options = liked.stream().filter(option -> pillars(option.activity, input).contains(Pillar.CALM)).toList();
        if (!options.isEmpty()) {
            return choice(best(options, input), Pillar.CALM, Reason.CALM_INSTEAD, input);
        }
        Option best = best(liked.isEmpty() ? free : liked, input);
        return choice(best, best.activity.pillars().getFirst(), Reason.ANYTHING_LEFT, input);
    }

    /** Avoids last week's activities unless there is nothing else. */
    private Option best(List<Option> options, Input input) {
        return options.stream()
                .min(Comparator.comparing((Option option) -> input.lastWeek.contains(option.activity.id())).thenComparing(preference))
                .orElseThrow(() -> new IllegalStateException("The catalogue is too small to fill a week"));
    }

    /** The activities the user can be given: everything, but one type of breathing and one of journalling. */
    private List<Option> pool(Input input) {
        String breathing = config.breathing().get(input.allocation.breathing());
        String journal = journal(input);
        return activities.stream()
                .filter(activity -> !config.breathing().containsValue(activity.id()) || activity.id().equals(breathing))
                .filter(activity -> !config.journalling().containsValue(activity.id()) || activity.id().equals(journal))
                .map(activity -> option(activity, input)).toList();
    }

    /** When several types suit the user equally, the one they last swapped to. Until then, the first. */
    private String journal(Input input) {
        List<String> suitable = journalsThatSuit(input);
        return suitable.stream().filter(id -> experience(id, input).lastSwappedToWeek() != null)
                .max(Comparator.comparing(id -> experience(id, input).lastSwappedToWeek()))
                .orElse(suitable.getFirst());
    }

    private List<String> journalsThatSuit(Input input) {
        return input.allocation.journalling().stream().map(config.journalling()::get).toList();
    }

    private boolean fits(Activity activity, SlotType slot, Input input) {
        return slot.activity() != null ? slot.activity().equals(activity.id()) : pillars(activity, input).contains(slot.pillar());
    }

    private Set<Pillar> pillars(Activity activity, Input input) {
        Set<Pillar> pillars = new HashSet<>(activity.pillars());
        config.extraPillars().stream()
                .filter(extra -> extra.activity().equals(activity.id()) && input.allocation.recommendedFor().contains(extra.when()))
                .forEach(extra -> pillars.add(extra.pillar()));
        return pillars;
    }

    /**
     * By the catalogue's conditions, or as the type of journalling that the profile points to (R17). Brief prompted is
     * also the fallback for everyone else, so for that type only the conditions count.
     */
    private boolean isRecommended(Activity activity, Input input) {
        return activity.recommendedFor().stream().anyMatch(input.allocation.recommendedFor()::contains)
                || input.allocation.journalling().stream().anyMatch(type -> type != Journalling.BRIEF_PROMPTED
                        && config.journalling().get(type).equals(activity.id()));
    }

    private Option option(Activity activity, Input input) {
        Experience experience = experience(activity.id(), input);
        return new Option(activity, experience, experience.score(config.learning(), isRecommended(activity, input)));
    }

    private Choice choice(Option option, Pillar pillar, Reason reason, Input input) {
        Version version = VersionChoice.choose(option.activity, input.allocation, input.minutesPerDay, config.length());
        return new Choice(option.activity, version, pillar, reason, option.score);
    }

    private static Experience experience(String activityId, Input input) {
        return input.experience.getOrDefault(activityId, Experience.NONE);
    }
}
