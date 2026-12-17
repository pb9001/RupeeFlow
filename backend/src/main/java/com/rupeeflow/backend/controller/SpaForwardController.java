package com.rupeeflow.backend.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** Serves the React shell only for client routes, never for API or dotted assets. */
@Controller
public class SpaForwardController {
    @GetMapping({
        "/",
        "/{path:^(?!api$|assets$)[^\\.]*$}",
        "/{path:^(?!api$|assets$)[^\\.]*}/**"
    })
    public String forwardToIndex(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // A missing asset must remain a 404. In particular, do not turn a typo such
        // as /assets/app.js into a successful HTML response.
        if (request.getRequestURI().contains(".")) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return null;
        }
        return "forward:/index.html";
    }
}
