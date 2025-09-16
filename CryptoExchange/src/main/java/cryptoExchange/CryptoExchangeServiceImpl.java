package cryptoExchange;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import api.dtos.CryptoExchangeDto;
import api.services.CryptoExchangeService;
import util.exceptions.CryptoDoesntExist;
import util.exceptions.NoDataFoundException;

@RestController
public class CryptoExchangeServiceImpl implements CryptoExchangeService {
	
	@Autowired
	private CryptoExchangeRepository repo;

	@Autowired
	private Environment environment;
	    
	@Override
	public ResponseEntity<CryptoExchangeDto> getExchange(String from,String to) {
		String missingCrypto = null;
		List<String> validCrypto = repo.findAllDistinctCryptos();
//		proveriti da li from parametar odgovara nekoj valuti
		if(!isValidCrypto(from)) missingCrypto = from;
//		proveriti da li to parametar odgovara nekoj valuti
		else if(!isValidCrypto(to)) missingCrypto = to;
//		provera da li je missingCurrency razlicit od null i ako jeste bacanje domain exception-a
		if(missingCrypto != null) throw new 
		CryptoDoesntExist(String.format("Crypto %s does not exist in the database", missingCrypto),
				validCrypto);
		
		CryptoExchangeModel dbResponse  = repo.findByFromAndTo(from, to);
		
		if(dbResponse == null) {
			throw new NoDataFoundException(String.format("Requested exchange rate [%s to %s] does not exist", from,to),
					validCrypto);
		}

		CryptoExchangeDto dto = new CryptoExchangeDto(dbResponse.getFrom(), dbResponse.getTo(), dbResponse.getExchangeValue());
		dto.setInstancePort(environment.getProperty("local.server.port"));
		return ResponseEntity.ok(dto);
	}
	
	public boolean isValidCrypto(String currency) {
		List<String> currencies = repo.findAllDistinctCryptos();
		for(String s: currencies) {
			if(s.equalsIgnoreCase(currency))
				return true;
		}
		return false;
	}
}
