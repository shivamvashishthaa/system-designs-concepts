package com.shivam.shop_app.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class ConfigBeans {
    @Bean
    public RestClient restClient() {
        return RestClient.builder().build();
    }
}
