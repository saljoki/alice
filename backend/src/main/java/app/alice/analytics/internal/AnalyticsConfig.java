package app.alice.analytics.internal;

import app.alice.config.ConfigFiles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AnalyticsConfig {

    @Bean
    AnalyticsFile analyticsFile(ConfigFiles files) {
        return files.load("analytics.yaml", AnalyticsFile.class);
    }

    @Bean
    EventList eventList(AnalyticsFile file) {
        return new EventList(file.events());
    }
}
