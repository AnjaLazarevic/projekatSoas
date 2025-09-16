package api.proxies;

import java.math.BigDecimal;

import org.springframework.cloud.openfeign.FeignClient;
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
import api.dtos.CryptoWalletDto;

@FeignClient(name = "crypto-wallet")
public interface CryptoWalletProxy {
	
	@GetMapping("/crypto-wallet/user")
	ResponseEntity<CryptoWalletDto> getWalletForUser(@RequestHeader(value = "X-User-Email", required = false) String emailHeader);


    @GetMapping("/crypto-wallet/{email}")
    CryptoWalletDto getWalletByEmail(@PathVariable("email") String email);

    @PostMapping("/crypto-wallet")
    ResponseEntity<?> createWallet(@RequestBody CryptoWalletDto dto);

    @PutMapping("/crypto-wallet/{email}")
    ResponseEntity<?> updateWallet(@PathVariable("email") String email, @RequestBody CryptoWalletDto dto);

    @DeleteMapping("/crypto-wallet/{email}")
    ResponseEntity<?> deleteWallet(@PathVariable("email") String email);

    @GetMapping("/crypto-wallet/{email}/{cryptoFrom}")
    BigDecimal getUserCryptoAmount(@PathVariable("email") String email, @PathVariable("cryptoFrom") String cryptoFrom);

    @PutMapping("/crypto-wallet/wallet")
    ResponseEntity<?> updateWalletCurrency(@RequestParam(value = "email") String email,
                                           @RequestParam(value = "from", required = false) String from,
                                           @RequestParam(value = "to", required = false) String to,
                                           @RequestParam(value = "quantity", required = false) java.math.BigDecimal quantity,
                                           @RequestParam(value = "totalAmount", required = false) java.math.BigDecimal totalAmount);
}
