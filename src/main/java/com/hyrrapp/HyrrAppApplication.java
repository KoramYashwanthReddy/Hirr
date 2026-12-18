package com.hyrrapp;

import com.hyrrapp.config.docker.DockerLifecycleBootstrap;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ComponentScan(nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
                pattern = "com\\.hyrrapp\\..*(?:Test|IT)\\$.*"))
@EntityScan(basePackages = "com.hyrrapp")
@EnableJpaRepositories(basePackages = "com.hyrrapp", nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
@EnableScheduling
@EnableAsync
public class HyrrAppApplication {

	public static void main(String[] args) {
		DockerLifecycleBootstrap.ensureInfrastructureReady(args);
		SpringApplication.run(HyrrAppApplication.class, args);
	}

}
