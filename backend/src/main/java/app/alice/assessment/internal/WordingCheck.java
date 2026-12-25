package app.alice.assessment.internal;

import java.util.List;

import app.alice.config.ReleaseCheck;
import org.springframework.stereotype.Component;

/** Real people must see the exact wording of every questionnaire that is asked, not our topics. */
@Component
class WordingCheck implements ReleaseCheck {

    private final AssessmentService service;

    WordingCheck(AssessmentService service) {
        this.service = service;
    }

    @Override
    public List<String> blockers() {
        return service.asked().stream().filter(Questionnaire::draftWording)
                .map(each -> "The exact wording of questionnaire " + each.id() + " is missing (alice.questionnaire-texts)").toList();
    }
}
