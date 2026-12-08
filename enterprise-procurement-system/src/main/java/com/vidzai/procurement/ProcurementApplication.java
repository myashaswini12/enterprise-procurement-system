package com.vidzai.procurement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/** Starting point of the application. Run this class as a "Java Application". */
/** @EnableAsync lets emails be sent in the background so screens never wait for the mail server. */
@EnableAsync
@SpringBootApplication
public class ProcurementApplication {
    public static void main(String[] args) {
        SpringApplication.run(ProcurementApplication.class, args);
    }
}
