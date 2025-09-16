INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (5, 'EUR', 'BTC', 0.00004);
INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (6, 'BTC', 'EUR', 25000.0);

INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (7, 'EUR', 'LTC', 0.01);
INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (8, 'LTC', 'EUR', 100.0);

INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (9, 'EUR', 'ETH', 0.0006111111111111111);
INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (10, 'ETH', 'EUR', 1636.3636363636364);

-- USD direct pairs (consistent with EUR ones using EUR<->USD)
-- USD <-> BTC (derived consistent rates)
INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (11, 'USD', 'BTC', 0.00003636363636363636);
INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (12, 'BTC', 'USD', 27500.0);

-- USD <-> LTC
INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (13, 'USD', 'LTC', 0.009090909090909091);
INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (14, 'LTC', 'USD', 110.0);

-- USD <-> ETH
INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (15, 'USD', 'ETH', 0.0005555555555555556);
INSERT INTO trade_service (id, currency_from, currency_to, conversion) VALUES (16, 'ETH', 'USD', 1800.0);

