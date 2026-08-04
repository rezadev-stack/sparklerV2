package com.blank.sparkler;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import com.blank.sparkler.properties.SmsProperties;

@SpringBootApplication
@EnableJpaAuditing
@EnableConfigurationProperties(SmsProperties.class)
public class SparklerApplication {

    public static void main(String[] args) {
        SpringApplication.run(SparklerApplication.class, args);
    }
}
