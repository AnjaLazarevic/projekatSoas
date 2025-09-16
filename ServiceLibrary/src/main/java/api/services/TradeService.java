package api.services;

import java.math.BigDecimal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

public interface TradeService {

    @GetMapping("/trade-service")
    ResponseEntity<?> tradeCurrencies(@RequestParam(value = "from") String from,
                                     @RequestParam(value = "to") String to,
                                     @RequestParam(value = "quantity") BigDecimal quantity,
                                     @RequestParam(value = "email") String email);
}
