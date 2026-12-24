package app.alice.architecture.fixture.beanname.plan;

import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Qualifier;

class AsksByName {

    @Resource(name = "identityJdbcClient")
    Object field;

    AsksByName(@Qualifier("identityJdbcClient") Object parameter) {
    }
}
