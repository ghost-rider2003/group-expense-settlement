package com.groupsettle.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the Mobile-First Web Application for root, trip deep-links, and invite join links.
 */
@Controller
public class WebViewController {

    @GetMapping({"/", "/trip/{tripId}", "/join/{token}"})
    public String forwardToApp() {
        return "forward:/index.html";
    }
}
