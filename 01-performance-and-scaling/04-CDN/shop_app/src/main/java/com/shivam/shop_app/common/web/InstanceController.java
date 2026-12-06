package com.shivam.shop_app.common.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class InstanceController {

    @Value("${app.instance-id:local}")
    private String instanceId;

    @GetMapping("/instance")
    public InstanceResponse getInstance() {
        return new InstanceResponse(
                instanceId,
                "Request processed successfully"
        );
    }

    public record InstanceResponse(
            String instanceId,
            String message
    ) {
    }
}

