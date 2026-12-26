package com.krikbuzz.live.common;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Forwards React Router client-side routes to index.html when the frontend
 * is served from classpath:/static in production (same-origin Railway deploy).
 */
@Controller
public class SpaController {

    @GetMapping({
            "/",
            "/matches",
            "/login",
            "/signup",
            "/match/{id}"
    })
    public String forwardToIndex() {
        return "forward:/index.html";
    }
}
