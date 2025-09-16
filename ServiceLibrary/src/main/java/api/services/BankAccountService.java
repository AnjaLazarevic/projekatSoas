package api.services;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import api.dtos.BankAccountDto;

public interface BankAccountService {

	@GetMapping("/bank-accounts")
	ResponseEntity<List<BankAccountDto>> getAllAccounts();

	@GetMapping("/bank-accounts/{email}")
	ResponseEntity<BankAccountDto> getBankAccountByEmail(@PathVariable("email") String email);

	
	@GetMapping("/bank-accounts/user")
	ResponseEntity<BankAccountDto> getBankAccountForUser(@RequestHeader(value = "X-User-Email", required = false) String emailHeader);
	
	@PostMapping("/bank-accounts")
	ResponseEntity<?> createBankAccount(@RequestBody BankAccountDto dto);

	@PutMapping("/bank-accounts/{email}")
	ResponseEntity<?> updateBankAccount(@PathVariable String email, @RequestBody BankAccountDto dto);

	@PutMapping("/bank-accounts/account")
	ResponseEntity<?> updateBalances(@RequestParam(value = "email") String email,
	                                 @RequestParam(value = "from", required = false) String from,
	                                 @RequestParam(value = "to", required = false) String to,
	                                 @RequestParam(value = "quantity", required = false) BigDecimal quantity,
	                                 @RequestParam(value = "totalAmount", required = false) BigDecimal totalAmount);

	@GetMapping("/bank-accounts/{email}/{currencyFrom}")
	ResponseEntity<BigDecimal> getUserCurrencyAmount(@PathVariable("email") String email, @PathVariable("currencyFrom") String currencyFrom);

	@DeleteMapping("/bank-accounts/{email}")
	ResponseEntity<?> deleteAccount(@PathVariable("email") String email);
}
