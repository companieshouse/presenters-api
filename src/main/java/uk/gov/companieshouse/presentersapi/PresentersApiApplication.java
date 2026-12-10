package uk.gov.companieshouse.presentersapi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@ConfigurationPropertiesScan
@EnableScheduling
@SpringBootApplication
public class PresentersApiApplication {

    public static final String APP_NAMESPACE = "presenters-api";

    public static void main(String[] args) { SpringApplication.run(PresentersApiApplication.class, args); }
}
