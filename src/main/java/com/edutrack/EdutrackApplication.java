package com.edutrack;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EdutrackApplication {
    public static void main(String[] args) {
        SpringApplication.run(EdutrackApplication.class, args);
    }
}
