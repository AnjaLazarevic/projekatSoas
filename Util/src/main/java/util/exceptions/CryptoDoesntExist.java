package util.exceptions;

import java.util.List;

public class CryptoDoesntExist extends RuntimeException {

	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	
	private List<String> crypto;

	public CryptoDoesntExist() {
	}
	
	public CryptoDoesntExist(String message, List<String> crypto) {
		super(message);
		this.crypto = crypto;
	}

	public List<String> getCrypto() {
		return crypto;
	}

	public void setCrypto(List<String> crypto) {
		this.crypto = crypto;
	}
	
	

}
