package app.alice.allocation.internal;

import app.alice.config.ConfigFiles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AllocationSetup {

    @Bean
    AllocationRules allocationRules(ConfigFiles files) {
        return new AllocationRules(files.load("allocation.yaml", AllocationConfig.class),
                new ToneRules(files.load("tone.yaml", ToneFile.class).rules()));
    }

    @Bean
    Texts texts(ConfigFiles files) {
        return new Texts(files.load("texts.yaml", Texts.TextsFile.class),
                new BannedWords(files.load("tone.yaml", ToneFile.class).bannedWords().values()));
    }
}
