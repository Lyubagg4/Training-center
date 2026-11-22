package ru.mirea.trainingcentre;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TrainingCentreApplication {
    public static void main(String[] args) {
        SpringApplication.run(TrainingCentreApplication.class, args);
    }
}
