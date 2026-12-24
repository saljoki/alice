package app.alice.privacy.internal;

import app.alice.config.ConfigFiles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class PrivacyConfig {

    @Bean
    Retention retention(ConfigFiles files) {
        return files.load("retention.yaml", Retention.class);
    }
}
