-- Serial part of KontoWerk account numbers (branch code 001 + 7-digit serial).
-- MAXVALUE matches BankNumberingPolicy.MAX_SERIAL; NO CYCLE guarantees that numbers are
-- never handed out twice. nextval is not transactional: rolled-back account openings
-- leave gaps, which is acceptable for account numbers.

CREATE SEQUENCE account_number_serial_seq
    AS BIGINT
    START WITH 1
    INCREMENT BY 1
    MINVALUE 1
    MAXVALUE 9999999
    NO CYCLE;
