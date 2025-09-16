package api.services;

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

import api.dtos.CryptoWalletDto;
import api.dtos.UserDto;

public interface UsersService {
	
	@GetMapping("/users")
	List<UserDto> getUsers();
	
	@GetMapping("/users/email")
	UserDto getUserByEmail(@RequestParam(value = "email") String email);
	
	@GetMapping("/users/user")
	UserDto getUser(@RequestHeader(value = "X-User-Email", required = false) String emailHeader);

	
	@PostMapping("/users/newAdmin")
	ResponseEntity<?> createAdmin(@RequestBody UserDto dto);
	
	@PostMapping("/users/newUser")
	ResponseEntity<?> createUser(@RequestBody UserDto dto);
	
	@PutMapping("/users")
	ResponseEntity<?> updateUser(@RequestBody UserDto dto);

	@DeleteMapping("/users/email")
	ResponseEntity<?> deleteUser(@RequestParam(value = "email") String email);

	
}
