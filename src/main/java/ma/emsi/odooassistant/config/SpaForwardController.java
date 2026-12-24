package ma.emsi.odooassistant.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaForwardController {

    @GetMapping({"/login", "/dashboard", "/sales", "/crm", "/products", "/radar", "/admin"})
    public String forwardToIndex() {
        return "forward:/index.html";
    }
}
