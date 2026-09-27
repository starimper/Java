package spring.practice2.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import spring.practice2.config.AppProperties;

@RestController
@RequestMapping("/config")
public class ConfigController {

    private final AppProperties properties;

    public ConfigController(AppProperties properties) {
        this.properties = properties;
    }

    @GetMapping
    public AppProperties getConfig() {
        return properties;
    }
}
