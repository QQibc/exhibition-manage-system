package com.enterprise.exhibition;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@MapperScan("com.enterprise.exhibition.**.mapper")
@EnableScheduling
@SpringBootApplication
public class EnterpriseExhibitionSystemBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(EnterpriseExhibitionSystemBackendApplication.class, args);
    }
}
