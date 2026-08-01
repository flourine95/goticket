package com.goticket;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.goticket")
public class GoTicketApplication {

    public static void main(String[] args) {
        SpringApplication.run(GoTicketApplication.class, args);
    }
}
