package cryptoWallet;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CryptoWalletRepository extends JpaRepository<CryptoWalletModel, Long> {
	boolean existsByEmail(String email);

	CryptoWalletModel findByEmail(String email);

}
