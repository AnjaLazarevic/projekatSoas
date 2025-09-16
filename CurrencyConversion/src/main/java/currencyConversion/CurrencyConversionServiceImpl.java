package currencyConversion;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import api.dtos.CurrencyConversionDto;
import api.dtos.CurrencyExchangeDto;
import api.proxies.BankAccountProxy;
import api.proxies.CryptoWalletProxy;
import api.proxies.CurrencyExchangeProxy;
import api.services.CurrencyConversionService;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import util.exceptions.InvalidQuantityException;

@RestController
public class CurrencyConversionServiceImpl implements CurrencyConversionService {

	private RestTemplate template = new RestTemplate();
	@Autowired
	private BankAccountProxy bankAccountProxy;

	
	@Autowired
	private CurrencyExchangeProxy proxy;
	
	Retry retry;
	CurrencyExchangeDto response;
	
	public CurrencyConversionServiceImpl(RetryRegistry registry) {
		retry = registry.retry("default");
	}

	@Override
	@CircuitBreaker(name = "cb", fallbackMethod = "fallback")
	public ResponseEntity<?> getConversionFeign(String from, String to, BigDecimal quantity,
	                                            @RequestHeader("X-User-Email") String userEmail) {
	    //  limit check
	    if (quantity.compareTo(BigDecimal.valueOf(300.0)) > 0) {
	        throw new InvalidQuantityException(String.format("Quantity of %s is too large", quantity));
	    }

	    //  provera da li userEmail postoji
	    if (userEmail == null || userEmail.isBlank()) {
	        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User email not provided");
	    }

	    //  proveri stanje na računu (FIAT)
	    BigDecimal currentAmount;
	    try {
	        currentAmount = bankAccountProxy.getUserCurrencyAmount(userEmail, from);
	    } catch (Exception e) {
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Failed to read user's bank account balance: " + e.getMessage());
	    }

	    if (currentAmount == null) {
	        return ResponseEntity.status(HttpStatus.NOT_FOUND)
	                .body("Bank account or currency not found for user: " + userEmail);
	    }
	    if (currentAmount.compareTo(quantity) < 0) {
	        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
	                .body("Insufficient funds: requested " + quantity + " " + from + ", available " + currentAmount);
	    }

	    //  pozovi currency-exchange (Feign) koristeći retry + circuit-breaker pattern 
	    CurrencyExchangeDto exchangeDto;
	    try {
	        retry.executeSupplier(() -> response = proxy.getExchangeFeign(from, to).getBody());
	        exchangeDto = response; 
	    } catch (Exception e) {
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Failed to obtain exchange rate: " + e.getMessage());
	    }

	    if (exchangeDto == null) {
	        return ResponseEntity.status(HttpStatus.NOT_FOUND)
	                .body("Exchange rate not found for " + from + " -> " + to);
	    }

	    //  izracunaj ukupnu vrednost (npr. EUR->RSD: totalAmount = quantity * exchangeValue)
	    BigDecimal totalAmount = quantity.multiply(exchangeDto.getExchangeRate());

	    //  pozovi bankAccountProxy.updateBalances(email, from, to, quantity, totalAmount)
	    ResponseEntity<?> updateResp;
	    try {
	        updateResp = bankAccountProxy.updateBalances(userEmail, from, to, quantity, totalAmount);
	    } catch (FeignException fe) {
	        // ako se desi greška u pozivu, vratiti 500
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Failed to update bank account balances: " + fe.getMessage());
	    }

	    if (!updateResp.getStatusCode().is2xxSuccessful()) {
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Failed to update bank account: " + updateResp.getBody());
	    }

	    //  sastavi poruku i vrati ažurirani account + poruku
	    Object updatedAccountBody = updateResp.getBody();
	    String message = String.format("Uspešno je izvršena razmena %s: %s za %s:%s", from, quantity, to, totalAmount);

	    // vrati mapu sa account i message (možeš vratiti custom DTO umesto Map)
	    Map<String, Object> result = new HashMap<>();
	    result.put("account", updatedAccountBody);
	    result.put("message", message);

	    return ResponseEntity.ok(result);
	}


	
	public ResponseEntity<?> fallback(CallNotPermittedException ex){
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body("Currency conversion service is currently unavailbale, Circuit breaker is in OPEN state!");
	}
	
	
	@Override
	public ResponseEntity<?> getConversion(String from, String to, BigDecimal quantity) {
		if(quantity.compareTo(BigDecimal.valueOf(300.0)) == 1) {
			throw new InvalidQuantityException(String.format("Quantity of %s is too large", quantity));
		}
		
		String endPoint = "http://localhost:8000/currency-exchange?from=" + from + "&to=" + to;
		ResponseEntity<CurrencyExchangeDto> response;
		response = template.getForEntity(endPoint, CurrencyExchangeDto.class);
	
		
		return ResponseEntity.ok(new CurrencyConversionDto(response.getBody(), quantity));
	}

}
