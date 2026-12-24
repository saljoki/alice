package app.alice.common.internal;

import java.util.List;

import app.alice.common.ErrorSummary;
import app.alice.common.Job;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Runs the one job named by {@code alice.job}. {@code AliceApplication.main} then ends the process with the exit code. */
@Component
@ConditionalOnProperty("alice.job")
class JobRunner implements ApplicationRunner, ExitCodeGenerator {

    private static final Logger log = LoggerFactory.getLogger(JobRunner.class);

    private final List<Job> jobs;
    private final String name;
    private int exitCode = 1;

    JobRunner(List<Job> jobs, @Value("${alice.job}") String name) {
        this.jobs = jobs;
        this.name = name;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        Job job = jobs.stream().filter(candidate -> candidate.name().equals(name)).findFirst().orElse(null);
        if (job == null) {
            log.error("There is no job {}. Known jobs: {}", name, jobs.stream().map(Job::name).sorted().toList());
            return;
        }
        try {
            int failures = job.run();
            if (failures == 0) {
                exitCode = 0;
                log.info("Job {} finished", name);
            } else {
                log.error("Job {} finished with {} failures", name, failures);
            }
        } catch (RuntimeException e) {
            log.error("Job {} stopped: {}", name, ErrorSummary.of(e));
        }
    }

    @Override
    public int getExitCode() {
        return exitCode;
    }
}
