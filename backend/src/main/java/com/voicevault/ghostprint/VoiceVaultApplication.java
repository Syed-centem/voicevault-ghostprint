package com.voicevault.ghostprint;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class VoiceVaultApplication {

    public static void main(String[] args) {
        SpringApplication.run(VoiceVaultApplication.class, args);
    }
}
