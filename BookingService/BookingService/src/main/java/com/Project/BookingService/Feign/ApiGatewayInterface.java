// ApiGatewayInterface.java
package com.Project.BookingService.Feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "API-GATEWAYWITHSECURITY", path = "/API")
public interface ApiGatewayInterface {
    
    @GetMapping("/extract/username/{token}")
    String extractUsername(@PathVariable("token") String token);
    
    @GetMapping("/extract/{token}")
    String extractRole(@PathVariable("token") String token);
}
