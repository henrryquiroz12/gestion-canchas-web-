package com.canchas.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PublicPolicyController {

    @GetMapping("/terminos-y-condiciones")
    public String terms() {
        return "politicas/terminos-y-condiciones";
    }

    @GetMapping("/politica-de-privacidad")
    public String privacy() {
        return "politicas/politica-de-privacidad";
    }
}
