package MbemX2.example.JobForMe.Config;

import MbemX2.example.JobForMe.Service.AdminBootstrapService;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Runs the administrator bootstrap once the application has started (not in tests). */
@Configuration
@EnableConfigurationProperties(AdminBootstrapProperties.class)
public class AdminBootstrapConfig {

    @Bean
    @Profile("!test")
    ApplicationRunner adminBootstrapRunner(AdminBootstrapService adminBootstrapService) {
        return args -> adminBootstrapService.bootstrap();
    }
}
