package com.nectar.alarm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point for the Nectar Sensor Alarm to Work Order service.
 */
@SpringBootApplication
@EnableScheduling
public class NectarAlarmApplication {

    public static void main(String[] args) {
        SpringApplication.run(NectarAlarmApplication.class, args);
    }
}
