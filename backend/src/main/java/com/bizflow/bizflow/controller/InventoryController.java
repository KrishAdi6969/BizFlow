package com.bizflow.bizflow.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/inv")
public class InventoryController {

    @GetMapping("/hi")
    public String sayHi(){
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assert auth != null;
        return String.format("Hi User: %s - %s", auth.getPrincipal(), auth.getName());
    }
}
