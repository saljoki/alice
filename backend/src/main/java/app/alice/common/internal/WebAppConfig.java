package app.alice.common.internal;

import java.io.IOException;
import java.time.Duration;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Serves the web app. A path such as /settings exists only inside the app, so it gets index.html.
 */
@Configuration
class WebAppConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Names under assets/ contain a hash of the content, so they can be kept for ever.
        registry.addResourceHandler("/assets/**")
                .addResourceLocations("classpath:/static/assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .setCacheControl(CacheControl.noCache())
                .resourceChain(true)
                .addResolver(new PageResolver(new ClassPathResource("static/index.html")));
    }

    static class PageResolver extends PathResourceResolver {

        private final Resource index;

        PageResolver(Resource index) {
            this.index = index;
        }

        @Override
        protected Resource getResource(String path, Resource location) throws IOException {
            Resource file = super.getResource(path, location);
            return file == null && isPage(path) && index.exists() ? index : file;
        }

        // A missing file or an unknown API address has to stay a 404.
        private static boolean isPage(String path) {
            return !path.startsWith("api/") && !path.startsWith("actuator/") && !path.contains(".");
        }
    }
}
