package app.alice.assessment.internal;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import app.alice.assessment.Assessments.Occasion;
import app.alice.common.CurrentUser;
import app.alice.safety.SafetyNotice;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assessments")
class AssessmentController {

    record DueSet(@Nullable Occasion occasion, List<Progress> questionnaires, int itemsTotal, int itemsAnswered,
            @Nullable String next) {
    }

    record Progress(String id, String title, int itemCount, int answered, Status status) {
    }

    enum Status {
        NOT_STARTED, IN_PROGRESS, DONE
    }

    record Item(String id, String text) {
    }

    record ToAnswer(String id, String version, String title, String instruction, String recall, boolean draftWording,
            List<Item> items, Scale scale, Map<String, Integer> answers, @Nullable Instant expiresAt) {
    }

    record Answers(@NotNull Map<String, Integer> answers) {
    }

    private final AssessmentService service;
    private final Questionnaires questionnaires;

    AssessmentController(AssessmentService service, Questionnaires questionnaires) {
        this.service = service;
        this.questionnaires = questionnaires;
    }

    @GetMapping("/due")
    DueSet due(@CurrentUser UUID userId) {
        AssessmentService.Overview overview = service.overview(userId);
        return overview.due().map(due -> {
            List<Progress> all = due.steps().stream()
                    .map(step -> progress(step, overview.answered().getOrDefault(step.questionnaire(), 0))).toList();
            return new DueSet(due.occasion(), all, all.stream().mapToInt(Progress::itemCount).sum(),
                    all.stream().mapToInt(Progress::answered).sum(), due.next().orElse(null));
        }).orElse(new DueSet(null, List.of(), 0, 0, null));
    }

    private Progress progress(Schedule.Step step, int answered) {
        Questionnaire questionnaire = questionnaires.get(step.questionnaire());
        Status status = step.done() ? Status.DONE : answered > 0 ? Status.IN_PROGRESS : Status.NOT_STARTED;
        return new Progress(questionnaire.id(), questionnaire.title(), questionnaire.items().size(), answered, status);
    }

    @GetMapping("/questionnaires/{id}")
    ToAnswer open(@CurrentUser UUID userId, @PathVariable String id) {
        AssessmentService.Opened opened = service.open(userId, id);
        Questionnaire each = opened.questionnaire();
        return new ToAnswer(each.id(), each.version(), each.title(), each.instruction(), each.recall(), each.draftWording(),
                each.items().stream().map(item -> new Item(item.id(), item.shownText())).toList(), each.scale(),
                opened.draft().map(AssessmentStore.Draft::answers).orElse(Map.of()),
                opened.draft().map(AssessmentStore.Draft::expiresAt).orElse(null));
    }

    @PutMapping("/questionnaires/{id}/answers")
    AssessmentService.Saved save(@CurrentUser UUID userId, @PathVariable String id, @Valid @RequestBody Answers body) {
        return service.save(userId, id, body.answers());
    }

    @PostMapping("/questionnaires/{id}/complete")
    AssessmentService.Completed complete(@CurrentUser UUID userId, @PathVariable String id, @Valid @RequestBody Answers body) {
        // In a transaction of its own, so that nothing that goes wrong afterwards can undo it.
        SafetyNotice afterYes = service.recordYes(userId, id, body.answers());
        return service.complete(userId, id, body.answers(), afterYes);
    }

    @ExceptionHandler
    ResponseEntity<ProblemDetail> unanswered(UnansweredException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(exception.status(), exception.getMessage());
        problem.setProperty("code", exception.code());
        problem.setProperty("missing", exception.missing());
        return ResponseEntity.status(exception.status()).body(problem);
    }
}
