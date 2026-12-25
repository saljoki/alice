package app.alice.common.internal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.apache.tomcat.util.http.InvalidParameterException;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class ApiErrorsTest {

    /** Tomcat does this for {@code ?days=%zz}. MockMvc has no Tomcat, so the test does it instead. */
    @Test
    void aQueryThatCanNotBeReadIsNoServerError() throws Exception {
        MockMvcBuilders.standaloneSetup(new Endpoint()).setControllerAdvice(new ApiErrors()).build()
                .perform(get("/unreadable")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").doesNotExist());
    }

    @RestController
    static class Endpoint {

        @GetMapping("/unreadable")
        String unreadable() {
            throw new InvalidParameterException("Can't decode %zz", 400);
        }
    }
}
