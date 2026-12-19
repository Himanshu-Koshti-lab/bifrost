package dev.sanctum.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** The React app has a single page; this keeps a reload of / with a query (e.g. ?signin=failed) on it. */
@Controller
public class SpaController {

	@GetMapping("/signin")
	String signin() {
		return "forward:/index.html";
	}
}
