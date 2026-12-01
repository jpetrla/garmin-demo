package cz.jpetrla.garmin.demo.activity.garmin;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(GarminProperties.class)
public class GarminConfig {
}
