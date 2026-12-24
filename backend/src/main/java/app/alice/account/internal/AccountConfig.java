package app.alice.account.internal;

import app.alice.config.ConfigFiles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AccountConfig {

    @Bean
    AccountValues accountValues(ConfigFiles files) {
        return files.load("account.yaml", AccountValues.class);
    }
}
