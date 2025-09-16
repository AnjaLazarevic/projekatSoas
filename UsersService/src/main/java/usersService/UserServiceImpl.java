package usersService;


import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.bouncycastle.util.encoders.Base64;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import api.dtos.BankAccountDto;
import api.dtos.CryptoWalletDto;
import api.dtos.UserDto;
import api.proxies.BankAccountProxy;
import api.proxies.CryptoWalletProxy;
import api.services.UsersService;
import feign.FeignException;

//import util.exceptions.NoDataFoundException;
//import util.exceptions.ServiceUnavailableException;

@RestController
public class UserServiceImpl implements UsersService{

	@Autowired
	private UserRepository repo;
	
	@Autowired
	private BankAccountProxy bankAccountProxy;
	
	@Autowired
	private CryptoWalletProxy walletProxy;
	
	@Override
	public List<UserDto> getUsers() {
		List<UserModel> models = repo.findAll();
		List<UserDto> dtos = new ArrayList<UserDto>();
		for(UserModel model: models) {
			dtos.add(convertModelToDto(model));
		}
		return dtos;
	}

	@Override public UserDto getUserByEmail(String email) 
	
	{ 
		return convertModelToDto(repo.findByEmail(email)); 
	}
	 
	@Override
	public UserDto getUser(@RequestHeader(value = "X-User-Email", required = false) String emailHeader) 
	{
	     return getUserByEmail(emailHeader);
	}
	
	@Override
	public ResponseEntity<?> createAdmin(UserDto dto) {
		if(repo.findByEmail(dto.getEmail()) == null) {
			dto.setRole("ADMIN");
			UserModel model= convertDtoToModel(dto);
			return ResponseEntity.status(HttpStatus.CREATED).body(repo.save(model));
		}else {
			return ResponseEntity.status(HttpStatus.CONFLICT).body("Admin with passed email already exist");
			
		}
	}

	@Override
	public ResponseEntity<?> createUser(UserDto dto) {
	    if (repo.findByEmail(dto.getEmail()) == null) {
	        dto.setRole("USER");
	        UserModel model = convertDtoToModel(dto);

	        // Save the user
	        UserModel createdUser = repo.save(model);

	        // Automatically create bank account
	        BankAccountDto bankAccountDto = new BankAccountDto();
	        bankAccountDto.setEmail(dto.getEmail());
	     // ... unutar createUser nakon repo.save(createdUser)
	        ResponseEntity<?> bankAccountResponse = bankAccountProxy.createBankAccount(bankAccountDto);
	        if (!(bankAccountResponse.getStatusCode().is2xxSuccessful()
	                || bankAccountResponse.getStatusCode() == HttpStatus.CONFLICT)) {
	            repo.delete(createdUser);
	            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                    .body("Failed to create bank account for user.");
	        }

	        CryptoWalletDto cryptoWalletDto = new CryptoWalletDto();
	        cryptoWalletDto.setEmail(dto.getEmail());
	        ResponseEntity<?> cryptoWalletResponse = walletProxy.createWallet(cryptoWalletDto);
	        if (!(cryptoWalletResponse.getStatusCode().is2xxSuccessful()
	                || cryptoWalletResponse.getStatusCode() == HttpStatus.CONFLICT)) {
	            // rollback bank only if you created it (optional)
	            repo.delete(createdUser);
	            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                    .body("Failed to create crypto wallet for user.");
	        }


	        return ResponseEntity.status(HttpStatus.CREATED).body(createdUser);
	    } else {
	        return ResponseEntity.status(HttpStatus.CONFLICT).body("User with passed email already exist");
	    }
	}

	@Override
	public ResponseEntity<?> updateUser(UserDto dto) {
		if(repo.findByEmail(dto.getEmail()) != null) {
			
			repo.updateUser(dto.getEmail(), dto.getPassword(), dto.getRole());
			return ResponseEntity.status(HttpStatus.OK).body(dto);
		}else {
			return ResponseEntity.status(HttpStatus.CONFLICT).body("User with passed email already exist");
			
		}
	}
	@Override
	public ResponseEntity<?> deleteUser(@RequestParam("email") String email) {
	    UserModel existing = repo.findByEmail(email);
	    if (existing == null) {
	        return ResponseEntity.status(HttpStatus.NOT_FOUND)
	                             .body("User with email " + email + " not found");
	    }

	    // 1) Obriši bank account i wallet preko Feign klijenata, ali hvataj greške
	    try {
	        ResponseEntity<?> bankResp = bankAccountProxy.deleteAccount(email);
	        // ako deleteAccount vraća void, poziv će samo izvršiti; ako vraća ResponseEntity - možeš proveriti status
	        if (bankResp != null && !bankResp.getStatusCode().is2xxSuccessful()) {
	            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                    .body("Failed to delete bank account: " + bankResp.getBody());
	        }
	    } catch (FeignException fe) {
	        // loguj i vrati grešku
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Failed to delete bank account: " + fe.getMessage());
	    } catch (Exception e) {
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Failed to delete bank account: " + e.getMessage());
	    }

	    try {
	        ResponseEntity<?> walletResp = walletProxy.deleteWallet(email);
	        if (walletResp != null && !walletResp.getStatusCode().is2xxSuccessful()) {
	            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                    .body("Failed to delete crypto wallet: " + walletResp.getBody());
	        }
	    } catch (FeignException fe) {
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Failed to delete crypto wallet: " + fe.getMessage());
	    } catch (Exception e) {
	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Failed to delete crypto wallet: " + e.getMessage());
	    }

	    // 2) Ako su remote delete uspele, obrisi lokalnog korisnika
	    repo.delete(existing);

	    return ResponseEntity.ok(Collections.singletonMap("message", "User and related resources deleted"));
	}

	
	public UserDto convertModelToDto(UserModel model)
	{
		return new UserDto(model.getEmail(),model.getPassword(),model.getRole());
		
	}
	public UserModel convertDtoToModel(UserDto dto)
	{
		return new UserModel(dto.getEmail(),dto.getPassword(),dto.getRole());
		
	}
	
	
}

	