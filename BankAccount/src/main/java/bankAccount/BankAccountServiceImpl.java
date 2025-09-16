package bankAccount;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import api.dtos.BankAccountDto;
import api.dtos.FiatBalanceDto;
import api.services.BankAccountService;

@RestController
public class BankAccountServiceImpl implements BankAccountService {

    private final BankAccountRepository repository;

    @Autowired
    public BankAccountServiceImpl(BankAccountRepository repository) {
        this.repository = repository;
    }

    @Override
    public ResponseEntity<List<BankAccountDto>> getAllAccounts() {
        List<BankAccountModel> models = repository.findAll();
        List<BankAccountDto> dtos = models.stream().map(this::convertToDto).collect(Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    // -------------- PROMENJENO: vraca ResponseEntity<BankAccountDto> --------------
    @Override
    public ResponseEntity<BankAccountDto> getBankAccountByEmail(@PathVariable("email") String email) {
        BankAccountModel bankAccount = repository.findByEmail(email);
        if (bankAccount == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(convertToDto(bankAccount));
    }
    @Override
    public ResponseEntity<BankAccountDto> getBankAccountForUser(
            @RequestHeader(value = "X-User-Email", required = false) String emailHeader) {

        if (emailHeader == null || emailHeader.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return getBankAccountByEmail(emailHeader);
    }
    
    @Override
    public ResponseEntity<?> createBankAccount(@RequestBody BankAccountDto dto) {
        try {
            BankAccountModel existing = repository.findByEmail(dto.getEmail());
            if (existing != null) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Collections.singletonMap("message", "Bank account for user with email " + dto.getEmail() + " already exists."));
            }

            BankAccountModel bankAccount = new BankAccountModel(dto.getEmail());
            List<FiatBalanceModel> initialBalances = createInitialBalances(bankAccount);
            bankAccount.setFiatBalances(initialBalances);
            BankAccountModel saved = repository.save(bankAccount);

            return ResponseEntity.status(HttpStatus.CREATED).body(convertToDto(saved));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Collections.singletonMap("message", "Error creating bank account: " + e.getMessage()));
        }
    }

    @Override
    public ResponseEntity<?> updateBankAccount(@PathVariable String email, @RequestBody BankAccountDto dto) {
        BankAccountModel bankAccount = repository.findByEmail(email);
        if (bankAccount == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Collections.singletonMap("message", "Bank account not found for email: " + email));
        }

        bankAccount.getFiatBalances().clear();
        if (dto.getFiatBalances() != null) {
            for (FiatBalanceDto fiatBalanceDto : dto.getFiatBalances()) {
                FiatBalanceModel fiatBalanceModel = new FiatBalanceModel(fiatBalanceDto.getCurrency(), fiatBalanceDto.getBalance());
                fiatBalanceModel.setBankAccount(bankAccount);
                bankAccount.getFiatBalances().add(fiatBalanceModel);
            }
        }

        BankAccountModel updated = repository.save(bankAccount);
        return ResponseEntity.ok(convertToDto(updated));
    }

    // promenjeno: vraca ResponseEntity<?>
    @Override
    public ResponseEntity<?> deleteAccount(@PathVariable("email") String email) {
        BankAccountModel bankAccount = repository.findByEmail(email);
        if (bankAccount != null) {
            repository.delete(bankAccount);
            return ResponseEntity.ok(Collections.singletonMap("message", "Bank account deleted"));
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Collections.singletonMap("message", "Bank account not found"));
        }
    }

    // -------------- PROMENJENO: vraca ResponseEntity<BigDecimal> --------------
    @Override
    public ResponseEntity<BigDecimal> getUserCurrencyAmount(@PathVariable("email") String email, @PathVariable("currencyFrom") String currencyFrom) {
        BankAccountModel userAccount = repository.findByEmail(email);
        if (userAccount == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        List<FiatBalanceModel> balances = userAccount.getFiatBalances();
        FiatBalanceModel found = findFiatBalance(balances, currencyFrom);
        if (found == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(found.getBalance());
    }

    @Override
    public ResponseEntity<?> updateBalances(@RequestParam("email") String email,
                                            @RequestParam(value = "from", required = false) String from,
                                            @RequestParam(value = "to", required = false) String to,
                                            @RequestParam(value = "quantity", required = false) BigDecimal quantity,
                                            @RequestParam(value = "totalAmount", required = false) BigDecimal totalAmount) {

        BankAccountModel bankAccount = repository.findByEmail(email);
        if (bankAccount == null) {
            return ResponseEntity.notFound().build();
        }

        List<FiatBalanceModel> balances = bankAccount.getFiatBalances();

        if (from != null) {
            FiatBalanceModel fromBalance = findFiatBalance(balances, from);
            if (fromBalance == null) {
                return ResponseEntity.badRequest().body("Currency '" + from + "' not found in user's account.");
            }
            BigDecimal newFromBalance = fromBalance.getBalance().subtract(quantity);
            if (newFromBalance.compareTo(BigDecimal.ZERO) < 0) {
                return ResponseEntity.badRequest().body("Insufficient funds in '" + from + "' balance.");
            }
            fromBalance.setBalance(newFromBalance);
        }

        if (to != null && totalAmount != null) {
            FiatBalanceModel toBalance = findFiatBalance(balances, to);
            if (toBalance == null) {
                return ResponseEntity.badRequest().body("Currency '" + to + "' not found in user's account.");
            }
            BigDecimal newToBalance = toBalance.getBalance().add(totalAmount);
            toBalance.setBalance(newToBalance);
        }

        BankAccountModel updatedAccount = repository.save(bankAccount);
        BankAccountDto updatedDto = convertToDto(updatedAccount);
        return ResponseEntity.ok(updatedDto);
    }

    private FiatBalanceModel findFiatBalance(List<FiatBalanceModel> balances, String currency) {
        return balances.stream()
                .filter(balance -> balance.getCurrency().equalsIgnoreCase(currency))
                .findFirst()
                .orElse(null);
    }

    // helpers (isti kao i ranije)
    private BankAccountDto convertToDto(BankAccountModel model) {
        BankAccountDto dto = new BankAccountDto();
        dto.setEmail(model.getEmail());

        if (model.getFiatBalances() != null) {
            List<FiatBalanceDto> fiatBalanceDtos = model.getFiatBalances().stream()
                    .map(fiatBalanceModel -> {
                        FiatBalanceDto fiatBalanceDto = new FiatBalanceDto();
                        fiatBalanceDto.setCurrency(fiatBalanceModel.getCurrency());
                        fiatBalanceDto.setBalance(fiatBalanceModel.getBalance());
                        return fiatBalanceDto;
                    })
                    .collect(Collectors.toList());
            dto.setFiatBalances(fiatBalanceDtos);
        }

        return dto;
    }

    private List<FiatBalanceModel> createInitialBalances(BankAccountModel bankAccount) {
        List<FiatBalanceModel> balances = new ArrayList<>();
        balances.add(new FiatBalanceModel("EUR", BigDecimal.ZERO));
        balances.add(new FiatBalanceModel("USD", BigDecimal.ZERO));
        balances.add(new FiatBalanceModel("GBP", BigDecimal.ZERO));
        balances.add(new FiatBalanceModel("CHF", BigDecimal.ZERO));
        balances.add(new FiatBalanceModel("RSD", BigDecimal.ZERO)); // per spec
        for (FiatBalanceModel balance : balances) {
            balance.setBankAccount(bankAccount);
        }
        return balances;
    }
}
