package cryptoConversion;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import api.dtos.CryptoConversionDto;
import api.dtos.CryptoExchangeDto;
import api.proxies.CryptoExchangeProxy;
import api.proxies.CryptoWalletProxy;
import api.services.CryptoConversionService;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import util.exceptions.InvalidQuantityException;

@RestController
public class CryptoConversionServiceImpl implements CryptoConversionService{

private RestTemplate template = new RestTemplate();
	
	@Autowired
	private CryptoExchangeProxy exchangeProxy;

	@Autowired
	private CryptoWalletProxy wallet;
	
	CryptoExchangeDto response;
	Retry retry;
	
	public CryptoConversionServiceImpl(RetryRegistry registry) {
		this.retry = registry.retry("default");
	}
	
	

	@Override
	@CircuitBreaker(name = "cb", fallbackMethod = "fallback")
	public ResponseEntity<?> getConversionFeign(String from, String to, BigDecimal quantity,   @RequestHeader("X-User-Email") String userEmail) 
	{
	    // proveravamo limit
	    if (quantity.compareTo(BigDecimal.valueOf(300.0)) > 0) {
	        throw new InvalidQuantityException(String.format("Quantity of %s is too large", quantity));
	    }
	    // 2) provera da li userEmail postoji
	    if (userEmail == null || userEmail.isBlank()) {
	        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User email not provided");
	    }

	    // 3) proveri stanje na računu (FIAT)
	    BigDecimal currentAmount;
	    try {
	        currentAmount = wallet.getUserCryptoAmount(userEmail, from);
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

	    // 4) pozovi currency-exchange (Feign) koristeći retry + circuit-breaker pattern koji već koristiš
	    CryptoExchangeDto exchangeDto;
	    try {
	        retry.executeSupplier(() -> response = exchangeProxy.getExchange(from, to).getBody());
	        exchangeDto = response; // ovo je polje koje si već koristio u klasi
	    } catch (Exception e) {
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Failed to obtain exchange rate: " + e.getMessage());
	    }

	    if (exchangeDto == null) {
	        return ResponseEntity.status(HttpStatus.NOT_FOUND)
	                .body("Exchange rate not found for " + from + " -> " + to);
	    }

	    // 5) izracunaj ukupnu vrednost (npr. EUR->RSD: totalAmount = quantity * exchangeValue)
	    BigDecimal totalAmount = quantity.multiply(exchangeDto.getExchangeValue());

	    // 6) pozovi bankAccountProxy.updateBalances(email, from, to, quantity, totalAmount)
	    ResponseEntity<?> updateResp;
	    try {
	        updateResp = wallet.updateWalletCurrency(userEmail, from, to, quantity, totalAmount);
	    } catch (FeignException fe) {
	        // ako se desi greška u pozivu, vratiti 500
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Failed to update bank account balances: " + fe.getMessage());
	    }

	    if (!updateResp.getStatusCode().is2xxSuccessful()) {
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Failed to update bank account: " + updateResp.getBody());
	    }

	    // 7) sastavi poruku i vrati ažurirani account + poruku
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
			.body("Crypto conversion service is currently unavailbale, Circuit breaker is in OPEN state!");
}


@Override
public ResponseEntity<?> getConversion(String from, String to, BigDecimal quantity) {
	if(quantity.compareTo(BigDecimal.valueOf(300.0)) == 1) {
		throw new InvalidQuantityException(String.format("Quantity of %s is too large", quantity));
	}
	
	String endPoint = "http://localhost:8000/crypto-exchange?from=" + from + "&to=" + to;
	ResponseEntity<CryptoExchangeDto> response;
	response = template.getForEntity(endPoint, CryptoExchangeDto.class);

	
	return ResponseEntity.ok(new CryptoConversionDto(response.getBody(), quantity));
}
	
	
	

	/*@Override
	public ResponseEntity<?> getConversionFeign(String from, String to, BigDecimal quantity,
			String authorizationHeader) {
		// TODO Auto-generated method stub
		

	    try {
	        String user = usersProxy.getCurrentUserRole(authorizationHeader);

	        if (user.equals("USER")) {

	            String userEmail = usersProxy.getCurrentUserEmail(authorizationHeader);
	            BigDecimal accountCryptoAmount = walletProxy.getUserCryptoAmount(userEmail, from);

	            if (accountCryptoAmount.compareTo(quantity) >= 0) { // Compare using compareTo method
	                ResponseEntity<CryptoExchangeDto> response = exchangeProxy.getExchange(from, to);
	                CryptoExchangeDto responseBody = response.getBody();

	                BigDecimal exchangeValue = responseBody.getExchangeValue();
	                BigDecimal totalExchanged = exchangeValue.multiply(quantity); // Correct usage of multiply method

	                ResponseEntity<?> updatedValues = walletProxy.updateWalletCurrency(userEmail, from, to, quantity, totalExchanged);

	                return ResponseEntity.ok("Conversion was successful!"); // Return a simple success message
	            } else {
	                String errorMessage = "User doesn't have enough amount on his bank account for exchanging.";
	                return ResponseEntity.status(HttpStatus.CONFLICT).body(errorMessage);
	            }
	        } else {
	            String errorMessage = "User is not allowed to perform exchanging since he is not 'USER'.";
	            return ResponseEntity.status(HttpStatus.CONFLICT).body(errorMessage);
	        }
	    } catch (FeignException ex) {
	        return ResponseEntity.status(ex.status()).body(ex.getMessage());
	    }
	}
	
	@Override
	public ResponseEntity<?> getConversionFeign(@RequestParam String from, @RequestParam String to, @RequestParam BigDecimal quantity, @RequestHeader("Authorization") String authorizationHeader) {
	    try {
	        String user = usersProxy.getCurrentUserRole(authorizationHeader);

	        if (!"USER".equals(user)) {
	            return ResponseEntity.status(HttpStatus.CONFLICT).body("User is not allowed to perform exchanging since they are not 'USER'.");
	        }

	        String userEmail = usersProxy.getCurrentUserEmail(authorizationHeader);
	        CryptoWalletDto wallet = walletProxy.getWalletByEmail(userEmail);

	        if (wallet == null) {
	            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Wallet not found for user.");
	        }

	        BigDecimal walletCurrencyAmount = walletProxy.getUserCryptoAmount(userEmail, from);
	        if (walletCurrencyAmount.compareTo(quantity) < 0) {
	            return ResponseEntity.status(HttpStatus.CONFLICT).body("User doesn't have enough amount in the wallet for exchanging.");
	        }

	        ResponseEntity<CryptoExchangeDto> response = exchangeProxy.getExchange(from, to);
	        
	        if (response == null || response.getBody() == null) {
	            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Exchange service response is null.");
	        }

	        CryptoExchangeDto responseBody = response.getBody();
	        BigDecimal exchangeValue = responseBody.getExchangeValue();
	        BigDecimal totalExchanged = exchangeValue.multiply(quantity);

	        ResponseEntity<?> updatedWallet = walletProxy.updateWalletCurrency(userEmail, from, to, quantity, totalExchanged);
	        
	        if (!updatedWallet.getStatusCode().is2xxSuccessful()) {
	            return ResponseEntity.status(updatedWallet.getStatusCode()).body("Failed to update wallet.");
	        }

	        //String successMessage = String.format("Successfully exchanged %s: %s for %s: %s", from, quantity, to, totalExchanged);
	        String message = "Conversion was successfull! " + quantity + from + " is exchanged for " + to;
	        
	        //return ResponseEntity.ok(successMessage);
	        
	        return ResponseEntity.ok().body(new Object() {
				public Object getBody() {
					return updatedWallet.getBody();
				}
				public String getMessage() {
					return message;
				}
			});

	    } catch (FeignException ex) {
	        // Log the exception stack trace
	        ex.printStackTrace();

	        // Return a generic error message with HTTP status from the exception
	        return ResponseEntity.status(ex.status()).body(ex.getMessage());
	    } catch (Exception ex) {
	        // Log any other unexpected exceptions
	        ex.printStackTrace();
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("An unexpected error occurred: " + ex.getMessage());
	    }
	}*/


}