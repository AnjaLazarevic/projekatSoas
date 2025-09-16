package api.services;

import java.math.BigDecimal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

public interface CryptoConversionService {

	@GetMapping("/crypto-conversion")
	ResponseEntity<?> getConversion(@RequestParam(value = "from") String from, 
			@RequestParam(value = "to") String to,
			@RequestParam(value = "quantity") BigDecimal quantity);
	
	@GetMapping("/crypto-conversion-feign")
	ResponseEntity<?> getConversionFeign(@RequestParam(value = "from") String from,
			@RequestParam(value = "to") String to,
			@RequestParam(value = "quantity") BigDecimal quantity,
			@RequestHeader(value = "X-User-Email", required = false) String userEmail);
	
}