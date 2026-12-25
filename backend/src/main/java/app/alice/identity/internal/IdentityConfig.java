package app.alice.identity.internal;

import app.alice.config.ConfigFiles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class IdentityConfig {

    @Bean
    IdentityValues identityValues(ConfigFiles files) {
        return files.load("identity.yaml", IdentityValues.class);
    }

    @Bean
    ConsentWordings consentWordings(ConfigFiles files) {
        return files.load("consents.yaml", ConsentWordings.class);
    }
}
