package app.alice.common.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.function.IntSupplier;

import app.alice.common.Job;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class JobRunnerTest {

    @Test
    void theExitCodeSaysWhetherTheJobSucceeded(CapturedOutput output) {
        assertThat(exitCodeOf("good", () -> 0)).isZero();
        assertThat(exitCodeOf("partly", () -> 2)).isEqualTo(1);
        assertThat(exitCodeOf("broken", () -> {
            throw new IllegalStateException("secret@example.com");
        })).isEqualTo(1);

        assertThat(output).contains("Job good finished", "partly finished with 2 failures", "broken stopped")
                .doesNotContain("secret");
    }

    @Test
    void anUnknownNameFailsAndListsTheJobs(CapturedOutput output) {
        JobRunner runner = new JobRunner(List.of(job("retention", () -> 0)), "retentoin");
        runner.run(new DefaultApplicationArguments());

        assertThat(runner.getExitCode()).isEqualTo(1);
        assertThat(output).contains("There is no job retentoin. Known jobs: [retention]");
    }

    @Test
    void withoutTheSettingNoJobRuns() {
        ApplicationContextRunner app = new ApplicationContextRunner().withUserConfiguration(JobRunner.class);

        app.run(context -> assertThat(context).doesNotHaveBean(JobRunner.class));
        app.withPropertyValues("alice.job=retention").run(context -> assertThat(context).hasSingleBean(JobRunner.class));
    }

    private static int exitCodeOf(String name, IntSupplier work) {
        JobRunner runner = new JobRunner(List.of(job(name, work)), name);
        runner.run(new DefaultApplicationArguments());
        return runner.getExitCode();
    }

    private static Job job(String name, IntSupplier work) {
        return new Job() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public int run() {
                return work.getAsInt();
            }
        };
    }
}
