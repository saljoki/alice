package app.alice.plan.internal;

import app.alice.config.ConfigFiles;
import app.alice.plan.Activity.OfferedIn;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class PlanConfiguration {

    @Bean
    PlanConfig planConfig(ConfigFiles files, Catalogue catalogue) {
        PlanConfig config = files.load("plan.yaml", PlanConfig.class);
        config.checkAgainst(catalogue);
        return config;
    }

    @Bean
    WeekGenerator weekGenerator(PlanConfig config, Catalogue catalogue) {
        return new WeekGenerator(config, catalogue.offeredIn(OfferedIn.FLEXIBLE_PLAN));
    }
}
