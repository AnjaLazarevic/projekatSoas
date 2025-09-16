package apiGateway.authentication;

import java.util.ArrayList;
import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.userdetails.MapReactiveUserDetailsService;
import org.springframework.security.core.userdetails.ReactiveUserDetailsService;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.server.SecurityWebFilterChain;

import org.springframework.web.reactive.function.client.WebClient;

import api.dtos.UserDto;

@Configuration
@EnableWebFluxSecurity
public class ApiGatewayAuthentication {
	
	 @Bean
	 SecurityWebFilterChain filterChain(ServerHttpSecurity http) {
	     http
	         .csrf(csrf -> csrf.disable())
	         .authorizeExchange(exchange -> exchange
		         .pathMatchers(HttpMethod.POST).hasRole("ADMIN")
	             .pathMatchers("/currency-exchange").permitAll()
	             .pathMatchers("/currency-conversion").hasRole("USER")
	       	     .pathMatchers("/users").hasAnyRole("ADMIN", "OWNER")
	             .pathMatchers("/bank-accounts").hasRole("ADMIN")
	             .pathMatchers("/bank-accounts/user").hasRole("USER")
	             .pathMatchers("/crypto-wallet").hasAnyRole("ADMIN")
	             .pathMatchers("/crypto-wallet/user").hasRole("USER")
	             .pathMatchers("/crypto-exchange").permitAll()
	             .pathMatchers("/crypto-conversion").hasRole("USER")
	        	 .pathMatchers("/trade-service").hasRole("USER")
	             .anyExchange().authenticated())
	         .httpBasic(Customizer.withDefaults());
	        
	     return http.build();
	 }
	
	
	 @Bean
		ReactiveUserDetailsService reactiveUserDetailsService(WebClient.Builder webClientBuilder, BCryptPasswordEncoder encoder) {
		//WebClient client = webClientBuilder.baseUrl("http://localhost:8770").build();

//					Verzija za Docker
			WebClient client = webClientBuilder.baseUrl("http://users-service:8770").build();
			
			
			return user -> client.get()
					.uri(uriBuilder -> uriBuilder
							.path("/users/email")
							.queryParam("email", user)
							.build()
					)
					.retrieve()
					.bodyToMono(UserDto.class)
					.map(dto -> User.withUsername(dto.getEmail())
							.password(encoder.encode(dto.getPassword()))
							.roles(dto.getRole())
							.build()
					);
				
			}	
		// Obratiti paznju na URL prilikom dokerizacije
		// Van dokera vrednost URL je localhost:8770/users
		// U dokeru vrednost URL mora biti users-service:8770/users
	/*	ResponseEntity<List<UserDto>> response = new RestTemplate()
				.exchange("http://localhost:8770/users", HttpMethod.GET, null,
						new ParameterizedTypeReference<List<UserDto>> () {});
		
		List<UserDetails> users = new ArrayList<UserDetails>();
		for(UserDto dto: response.getBody()) {
			users.add(
					User.withUsername(dto.getEmail())
					.password(encoder.encode(dto.getPassword()))
					.roles(dto.getRole())
					.build()
					);
		}
		
		return new MapReactiveUserDetailsService(users);
	}
	*/
	@Bean
	BCryptPasswordEncoder getEncoder() {
		return new BCryptPasswordEncoder();
	}
}