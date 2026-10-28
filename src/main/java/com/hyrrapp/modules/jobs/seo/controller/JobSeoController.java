package com.hyrrapp.modules.jobs.seo.controller;

import com.hyrrapp.modules.jobs.seo.service.JobSeoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class JobSeoController {

    private final JobSeoService jobSeoService;

    @GetMapping(value = {"/sitemap.xml", "/sitemap-jobs.xml"}, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> getJobsSitemapXml() {
        String xml = jobSeoService.generateJobsSitemapXml();
        return ResponseEntity.ok()
                .header("X-Robots-Tag", "noindex, follow")
                .body(xml);
    }

    @GetMapping(value = "/robots.txt", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> getRobotsTxt() {
        String robots = jobSeoService.generateRobotsTxt();
        return ResponseEntity.ok(robots);
    }
}
