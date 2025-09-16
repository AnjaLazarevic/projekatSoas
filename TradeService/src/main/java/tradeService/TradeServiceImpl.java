package tradeService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import api.dtos.CurrencyExchangeDto;
import api.dtos.CryptoExchangeDto;
import api.proxies.BankAccountProxy;
import api.proxies.CryptoWalletProxy;
import api.proxies.CurrencyExchangeProxy;
import api.proxies.CryptoExchangeProxy;
import feign.FeignException;

@RestController
public class TradeServiceImpl implements api.services.TradeService {

    private static final Logger log = LoggerFactory.getLogger(TradeServiceImpl.class);
    private static final int DIV_SCALE = 12;
    private static final int CRYPTO_SCALE = 8;
    private static final int FIAT_SCALE = 2;

    @Autowired
    private TradeServiceRepository repository;

    @Autowired
    private BankAccountProxy bankProxy;

    @Autowired
    private CryptoWalletProxy walletProxy;

    @Autowired
    private CurrencyExchangeProxy currencyExchangeProxy;

    @Autowired
    private CryptoExchangeProxy cryptoExchangeProxy;

    @Override
    public ResponseEntity<?> tradeCurrencies(String from, String to, BigDecimal quantity, String email) {
        log.info("tradeCurrencies: {} -> {} qty={} for {}", from, to, quantity, email);

        if (email == null || email.isBlank() || from == null || to == null || quantity == null) {
            return ResponseEntity.badRequest().body("Missing params.");
        }

        try {
        	// FIAT -> CRYPTO
        	if (isFiatCurrency(from) && isCryptoCurrency(to)) {
        	    BigDecimal cryptoQty = computeFiatToCrypto(from, to, quantity);

        	    // debit fiat
        	    ResponseEntity<?> debitResp = safeBankDebit(email, from, quantity); // može baciti RuntimeException

        	    // credit crypto
        	    ResponseEntity<?> creditWalletResp = safeWalletCredit(email, to, cryptoQty, from, quantity);

        	    Map<String, Object> resp = new HashMap<>();
        	    resp.put("message", String.format("Converted %s %s -> %s %s",
        	            quantity.toPlainString(), from, cryptoQty.toPlainString(), to));

        	    // include updated bank account and wallet bodies if present
        	    resp.put("bankAccount", safeBody(debitResp));           // obično BankAccountDto
        	    resp.put("cryptoWallet", safeBody(creditWalletResp));  // obično CryptoWalletDto

        	    return ResponseEntity.ok(resp);
        	}

        	// CRYPTO -> FIAT
        	 else if (isCryptoCurrency(from) && isFiatCurrency(to)) {
        	    BigDecimal fiatAmount = computeCryptoToFiat(from, to, quantity);

        	    // debit crypto
        	    ResponseEntity<?> debitWalletResp = safeWalletDebit(email, from, quantity);

        	    // credit fiat
        	    ResponseEntity<?> creditAccountResp = safeBankCredit(email, to, fiatAmount, from, quantity);

        	    Map<String, Object> resp = new HashMap<>();
        	    resp.put("message", String.format("Converted %s %s -> %s %s",
        	            quantity.toPlainString(), from, fiatAmount.toPlainString(), to));

        	    resp.put("cryptoWallet", safeBody(debitWalletResp));   // updated wallet after debit
        	    resp.put("bankAccount", safeBody(creditAccountResp));  // updated bank account after credit

        	    return ResponseEntity.ok(resp);
        	}
        	else {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid currency pair.");
            }
        } catch (FeignException fe) {
            log.error("Feign error: {}", fe.getMessage(), fe);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Feign error: " + fe.getMessage());
        } catch (RuntimeException re) {
            log.error("Trade failed: {}", re.getMessage(), re);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(re.getMessage());
        } catch (Exception e) {
            log.error("Unexpected: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Unexpected error.");
        }
    }

    

    private BigDecimal computeFiatToCrypto(String from, String to, BigDecimal qty) {
        if (!isBaseFiat(from)) {
            String base = chooseBaseFiat(from);
            if (base == null) throw new RuntimeException("No base fiat available for " + from);
            BigDecimal r1 = findConversion(from, base);
            BigDecimal r2 = findConversion(base, to);
            if (r1 == null || r2 == null) throw new RuntimeException("Missing conversion for " + from + " -> " + to);
            BigDecimal baseAmount = qty.multiply(r1).setScale(FIAT_SCALE + 2, RoundingMode.HALF_UP);
            BigDecimal crypto = baseAmount.multiply(r2).setScale(CRYPTO_SCALE, RoundingMode.HALF_UP);
            return crypto;
        } else {
            BigDecimal rate = findConversion(from, to);
            if (rate == null) {
                String alt = from.equalsIgnoreCase("USD") ? "EUR" : "USD";
                BigDecimal r1 = findConversion(from, alt);
                BigDecimal r2 = findConversion(alt, to);
                if (r1 != null && r2 != null) rate = r1.multiply(r2);
            }
            if (rate == null) throw new RuntimeException("No rate for " + from + " -> " + to);
            return rate.multiply(qty).setScale(CRYPTO_SCALE, RoundingMode.HALF_UP);
        }
    }

    private BigDecimal computeCryptoToFiat(String from, String to, BigDecimal qty) {
        if (!isBaseFiat(to)) {
            String base = chooseBaseForCrypto(from);
            if (base == null) throw new RuntimeException("No base fiat available for " + from);
            BigDecimal r1 = findConversion(from, base);
            BigDecimal r2 = findConversion(base, to);
            if (r1 == null || r2 == null) throw new RuntimeException("Missing conversion for " + from + " -> " + to);
            BigDecimal baseFiat = qty.multiply(r1).setScale(FIAT_SCALE + 2, RoundingMode.HALF_UP);
            return baseFiat.multiply(r2).setScale(FIAT_SCALE, RoundingMode.HALF_UP);
        } else {
            BigDecimal rate = findConversion(from, to);
            if (rate == null) {
                String alt = to.equalsIgnoreCase("USD") ? "EUR" : "USD";
                BigDecimal r1 = findConversion(from, alt);
                BigDecimal r2 = findConversion(alt, to);
                if (r1 != null && r2 != null) rate = r1.multiply(r2);
            }
            if (rate == null) throw new RuntimeException("No rate for " + from + " -> " + to);
            return rate.multiply(qty).setScale(FIAT_SCALE, RoundingMode.HALF_UP);
        }
    }

    
    private ResponseEntity<?> safeBankDebit(String email, String from, BigDecimal quantity) {
        ResponseEntity<?> resp = bankProxy.updateBalances(email, from, null, quantity, null);
        if (resp == null || !resp.getStatusCode().is2xxSuccessful())
            throw new RuntimeException("Failed to debit bank account");
        return resp;
    }

    private ResponseEntity<?> safeWalletCredit(String email, String to, BigDecimal cryptoQuantity, String rollbackFiatFrom, BigDecimal rollbackFiatQty) {
        ResponseEntity<?> resp = walletProxy.updateWalletCurrency(email, null, to, null, cryptoQuantity);
        if (resp == null || !resp.getStatusCode().is2xxSuccessful()) {
        
            try { bankProxy.updateBalances(email, null, rollbackFiatFrom, null, rollbackFiatQty); } catch (Exception ignored) {}
            throw new RuntimeException("Failed to credit crypto wallet");
        }
        return resp;
    }

    private ResponseEntity<?> safeWalletDebit(String email, String from, BigDecimal quantity) {
        ResponseEntity<?> resp = walletProxy.updateWalletCurrency(email, from, null, quantity, null);
        if (resp == null || !resp.getStatusCode().is2xxSuccessful()) throw new RuntimeException("Failed to debit crypto wallet");
        return resp;
    }

    private ResponseEntity<?> safeBankCredit(String email, String to, BigDecimal fiatAmount, String rollbackCryptoFrom, BigDecimal rollbackCryptoQty) {
        ResponseEntity<?> resp = bankProxy.updateBalances(email, null, to, null, fiatAmount);
        if (resp == null || !resp.getStatusCode().is2xxSuccessful()) {
            try { walletProxy.updateWalletCurrency(email, null, rollbackCryptoFrom, null, rollbackCryptoQty); } catch (Exception ignored) {}
            throw new RuntimeException("Failed to credit bank account");
        }
        return resp;
    }

    
    private BigDecimal findConversion(String from, String to) {
        if (from == null || to == null) return null;
        String f = from.toUpperCase(), t = to.toUpperCase();

        // local repo
        try {
            TradeServiceModel m = repository.findByFromAndToIgnoreCase(f, t);
            if (m != null && m.getConversion() != null) return m.getConversion();
        } catch (Exception ignored) {}

        // remote direct
        try {
            if (isFiatCurrency(f) && isFiatCurrency(t)) {
                try {
                    ResponseEntity<CurrencyExchangeDto> resp = currencyExchangeProxy.getExchangeFeign(f, t);
                    if (resp != null && resp.getBody() != null) return resp.getBody().getExchangeRate();
                } catch (Exception ignored) {}
            }
            try {
                ResponseEntity<CryptoExchangeDto> resp = cryptoExchangeProxy.getExchange(f, t);
                if (resp != null && resp.getBody() != null) return resp.getBody().getExchangeValue();
            } catch (Exception ignored) {}
        } catch (Throwable ignored) {}

        // reciprocal local
        try {
            TradeServiceModel rev = repository.findByFromAndToIgnoreCase(t, f);
            if (rev != null && rev.getConversion() != null && rev.getConversion().compareTo(BigDecimal.ZERO) != 0)
                return BigDecimal.ONE.divide(rev.getConversion(), DIV_SCALE, RoundingMode.HALF_UP);
        } catch (Exception ignored) {}

        // reciprocal remote
        try {
            if (isFiatCurrency(f) && isFiatCurrency(t)) {
                try {
                    ResponseEntity<CurrencyExchangeDto> respRev = currencyExchangeProxy.getExchangeFeign(t, f);
                    if (respRev != null && respRev.getBody() != null && respRev.getBody().getExchangeRate().compareTo(BigDecimal.ZERO) != 0)
                        return BigDecimal.ONE.divide(respRev.getBody().getExchangeRate(), DIV_SCALE, RoundingMode.HALF_UP);
                } catch (Exception ignored) {}
            }
            try {
                ResponseEntity<CryptoExchangeDto> respRev = cryptoExchangeProxy.getExchange(t, f);
                if (respRev != null && respRev.getBody() != null && respRev.getBody().getExchangeValue().compareTo(BigDecimal.ZERO) != 0)
                    return BigDecimal.ONE.divide(respRev.getBody().getExchangeValue(), DIV_SCALE, RoundingMode.HALF_UP);
            } catch (Exception ignored) {}
        } catch (Throwable ignored) {}

        return null;
    }

    private String chooseBaseFiat(String fiat) {
        if (fiat == null) return null;
        if (findConversion(fiat, "USD") != null) return "USD";
        if (findConversion(fiat, "EUR") != null) return "EUR";
        if (findConversion("USD", fiat) != null) return "USD";
        if (findConversion("EUR", fiat) != null) return "EUR";
        return null;
    }

    private String chooseBaseForCrypto(String crypto) {
        if (crypto == null) return null;
        if (findConversion(crypto, "USD") != null) return "USD";
        if (findConversion(crypto, "EUR") != null) return "EUR";
        if (findConversion("USD", crypto) != null) return "USD";
        if (findConversion("EUR", crypto) != null) return "EUR";
        return null;
    }

    private boolean isCryptoCurrency(String c) {
        if (c == null) return false;
        String x = c.toUpperCase();
        return x.equals("BTC") || x.equals("ETH") || x.equals("LTC");
    }

    private boolean isFiatCurrency(String c) {
        if (c == null) return false;
        String x = c.toUpperCase();
        return x.equals("EUR") || x.equals("USD") || x.equals("GBP") || x.equals("CHF") || x.equals("RSD") || x.equals("CAD");
    }

    private boolean isBaseFiat(String c) {
        if (c == null) return false;
        String x = c.toUpperCase();
        return x.equals("EUR") || x.equals("USD");
    }
    private Object safeBody(ResponseEntity<?> resp) {
        return resp == null ? null : resp.getBody();
    }

}
