package com.rupeeflow.backend.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Serves the React shell only for client routes, never for API or dotted assets. */
@Controller
public class SpaForwardController {
    @GetMapping({
        "/",
        "/{path:^(?!api$)[^\\.]*$}",
        "/{path:^(?!api$)[^\\.]*}/**"
    })
    public String forwardToIndex() {
        return "forward:/index.html";
    }
}
