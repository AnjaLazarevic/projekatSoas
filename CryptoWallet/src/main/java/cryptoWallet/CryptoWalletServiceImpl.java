package cryptoWallet;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import api.dtos.BankAccountDto;
import api.dtos.CryptoValuesDto;
import api.dtos.CryptoWalletDto;
import api.services.CryptoWalletService;

@RestController
public class CryptoWalletServiceImpl implements CryptoWalletService {

    private final CryptoWalletRepository repository;

    @Autowired
    public CryptoWalletServiceImpl(CryptoWalletRepository repository) {
        this.repository = repository;
    }

    @Override
    public ResponseEntity<List<CryptoWalletDto>> getAllWallets() {
        List<CryptoWalletModel> models = repository.findAll();
        List<CryptoWalletDto> dtos = models.stream().map(this::convertToDto).collect(Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    @Override
    public ResponseEntity<CryptoWalletDto> getWalletByEmail(@PathVariable("email") String email) {
        CryptoWalletModel wallet = repository.findByEmail(email);
        if (wallet == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        return ResponseEntity.ok(convertToDto(wallet));
    }
    
    @Override
    public ResponseEntity<CryptoWalletDto> getWalletForUser(
            @RequestHeader(value = "X-User-Email", required = false) String emailHeader) {

        if (emailHeader == null || emailHeader.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return getWalletByEmail(emailHeader);
    }

    @Override
    public ResponseEntity<?> createWallet(@RequestBody CryptoWalletDto dto) {
        try {
            CryptoWalletModel existing = repository.findByEmail(dto.getEmail());
            if (existing != null) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Collections.singletonMap("message", "Crypto wallet for user with email " + dto.getEmail() + " already exists."));
            }

            CryptoWalletModel wallet = new CryptoWalletModel(dto.getEmail());
            List<CryptoValuesModel> initial = createInitialValues(wallet);
            wallet.setValues(initial);
            CryptoWalletModel saved = repository.save(wallet);

            return ResponseEntity.status(HttpStatus.CREATED).body(convertToDto(saved));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Collections.singletonMap("message", "Error creating crypto wallet: " + e.getMessage()));
        }
    }

    @Override
    @Transactional
    public ResponseEntity<?> updateWallet(@PathVariable String email, @RequestBody CryptoWalletDto dto) {
        CryptoWalletModel wallet = repository.findByEmail(email);
        if (wallet == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Collections.singletonMap("message", "Crypto wallet not found for email: " + email));
        }

        wallet.getValues().clear();
        if (dto.getValues() != null) {
            for (CryptoValuesDto cv : dto.getValues()) {
                CryptoValuesModel model = new CryptoValuesModel(cv.getCrypto(), cv.getAmount());
                model.setCryptoWallet(wallet);
                wallet.getValues().add(model);
            }
        }

        CryptoWalletModel updated = repository.save(wallet);
        return ResponseEntity.ok(convertToDto(updated));
    }

    @Override
    public ResponseEntity<?> deleteWallet(@PathVariable("email") String email) {
        CryptoWalletModel wallet = repository.findByEmail(email);
        if (wallet != null) {
            repository.delete(wallet);
            return ResponseEntity.ok(Collections.singletonMap("message", "Crypto wallet deleted"));
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Collections.singletonMap("message", "Crypto wallet not found"));
        }
    }

    @Override
    public ResponseEntity<BigDecimal> getUserCryptoAmount(@PathVariable("email") String email, @PathVariable("cryptoFrom") String cryptoFrom) {
        CryptoWalletModel wallet = repository.findByEmail(email);
        if (wallet == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        CryptoValuesModel found = findCryptoValues(wallet.getValues(), cryptoFrom);
        if (found == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        return ResponseEntity.ok(found.getAmount());
    }

    @Override
    @Transactional
    public ResponseEntity<?> updateWalletCurrency(@RequestParam(value = "email") String email,
                                                  @RequestParam(value = "from", required = false) String from,
                                                  @RequestParam(value = "to", required = false) String to,
                                                  @RequestParam(value = "quantity", required = false) BigDecimal quantity,
                                                  @RequestParam(value = "totalAmount", required = false) BigDecimal totalAmount) {

        CryptoWalletModel wallet = repository.findByEmail(email);
        if (wallet == null) {
            return ResponseEntity.notFound().build();
        }

        List<CryptoValuesModel> values = wallet.getValues();

        if (from != null) {
            CryptoValuesModel fromVal = findCryptoValues(values, from);
            if (fromVal == null) return ResponseEntity.badRequest().body("Crypto '" + from + "' not found in wallet.");
            BigDecimal newFrom = fromVal.getAmount().subtract(quantity);
            if (newFrom.compareTo(BigDecimal.ZERO) < 0) return ResponseEntity.badRequest().body("Insufficient crypto funds in '" + from + "'.");
            fromVal.setAmount(newFrom);
        }

        if (to != null && totalAmount != null) {
            CryptoValuesModel toVal = findCryptoValues(values, to);
            if (toVal == null) return ResponseEntity.badRequest().body("Crypto '" + to + "' not found in wallet.");
            toVal.setAmount(toVal.getAmount().add(totalAmount));
        }

        CryptoWalletModel updated = repository.save(wallet);
        return ResponseEntity.ok(convertToDto(updated));
    }
    
 
    private CryptoValuesModel findCryptoValues(List<CryptoValuesModel> values, String crypto) {
        if (values == null) return null;
        return values.stream()
                .filter(v -> v.getCrypto().equalsIgnoreCase(crypto))
                .findFirst()
                .orElse(null);
    }

    private CryptoWalletDto convertToDto(CryptoWalletModel model) {
        CryptoWalletDto dto = new CryptoWalletDto();
        dto.setEmail(model.getEmail());
        if (model.getValues() != null) {
            List<CryptoValuesDto> list = model.getValues().stream()
                    .map(m -> {
                        CryptoValuesDto d = new CryptoValuesDto();
                        d.setCrypto(m.getCrypto());
                        d.setAmount(m.getAmount());
                        return d;
                    })
                    .collect(Collectors.toList());
            dto.setValues(list);
        }
        return dto;
    }
    

    private List<CryptoValuesModel> createInitialValues(CryptoWalletModel wallet) {
        List<CryptoValuesModel> list = new ArrayList<>();
        list.add(new CryptoValuesModel("BTC", BigDecimal.ZERO));
        list.add(new CryptoValuesModel("ETH", BigDecimal.ZERO));
        list.add(new CryptoValuesModel("LTC", BigDecimal.ZERO));
        for (CryptoValuesModel v : list) v.setCryptoWallet(wallet);
        return list;
    }
}
