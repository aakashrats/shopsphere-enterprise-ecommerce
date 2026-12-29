package com.shopsphere;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class ShopsphereBackendApplication {


    public static void main(String[] args) {
        SpringApplication.run(ShopsphereBackendApplication.class, args);

    }

}