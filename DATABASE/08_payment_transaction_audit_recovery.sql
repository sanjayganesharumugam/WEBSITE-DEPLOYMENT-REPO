-- One-time recovery script for a partially executed
-- 08_payment_transaction_audit.sql migration.
--
-- Verified completed objects are intentionally not recreated:
-- UQ_PAY_ATTEMPT_ID_ORDER, PAYMENT_TRANSACTION, and the four existing
-- PAYMENT_TRANSACTION indexes.
--
-- Run only after verifying the remaining statements have not already
-- succeeded. Oracle DDL commits implicitly, so this script is not atomic.
-- Do not rerun this script after successful execution; inspect database
-- state and resolve any partial failure before taking further action.
--
-- CREATE TRIGGER has been granted to the RESTAURANT user.

-- A transaction may become primary only while its gateway status is captured.
-- Once primary, its identity, relationships, classification, primary flag,
-- and capture evidence cannot be replaced or cleared. Gateway status may
-- advance to later non-null gateway states; payment method remains updateable.
CREATE OR REPLACE TRIGGER TRG_PAY_TX_BIU
BEFORE INSERT OR UPDATE ON PAYMENT_TRANSACTION
FOR EACH ROW
BEGIN
    IF INSERTING THEN
        IF :NEW.IS_PRIMARY = 1
           AND (
               :NEW.ORDER_ID IS NULL
               OR :NEW.CLASSIFICATION IS NULL
               OR :NEW.CLASSIFICATION <> 'EXPECTED'
               OR :NEW.CAPTURED_AT IS NULL
               OR :NEW.GATEWAY_STATUS IS NULL
               OR LOWER(:NEW.GATEWAY_STATUS) <> 'captured'
           ) THEN
            RAISE_APPLICATION_ERROR(
                -20011,
                'Only an expected captured payment can be inserted as primary'
            );
        END IF;
    ELSE
        IF :NEW.GATEWAY_CODE <> :OLD.GATEWAY_CODE
           OR :NEW.GATEWAY_PAYMENT_ID <> :OLD.GATEWAY_PAYMENT_ID THEN
            RAISE_APPLICATION_ERROR(
                -20001,
                'Gateway payment identity is immutable'
            );
        END IF;

        IF :NEW.FIRST_SEEN_AT <> :OLD.FIRST_SEEN_AT THEN
            RAISE_APPLICATION_ERROR(
                -20002,
                'Payment first-seen timestamp is immutable'
            );
        END IF;

        IF :OLD.ORDER_ID IS NOT NULL
           AND (:NEW.ORDER_ID IS NULL OR :NEW.ORDER_ID <> :OLD.ORDER_ID) THEN
            RAISE_APPLICATION_ERROR(
                -20003,
                'An assigned payment order cannot be changed or cleared'
            );
        END IF;

        IF :OLD.PAYMENT_ATTEMPT_ID IS NOT NULL
           AND (
               :NEW.PAYMENT_ATTEMPT_ID IS NULL
               OR :NEW.PAYMENT_ATTEMPT_ID <> :OLD.PAYMENT_ATTEMPT_ID
           ) THEN
            RAISE_APPLICATION_ERROR(
                -20004,
                'An assigned payment attempt cannot be changed or cleared'
            );
        END IF;

        IF :OLD.IS_PRIMARY = 1 THEN
            IF :NEW.IS_PRIMARY IS NULL OR :NEW.IS_PRIMARY <> 1 THEN
                RAISE_APPLICATION_ERROR(
                    -20005,
                    'A primary payment cannot be demoted'
                );
            END IF;

            IF :NEW.CLASSIFICATION IS NULL
               OR :NEW.CLASSIFICATION <> :OLD.CLASSIFICATION THEN
                RAISE_APPLICATION_ERROR(
                    -20006,
                    'A primary payment classification cannot be changed'
                );
            END IF;

            IF :NEW.ORDER_ID IS NULL OR :NEW.ORDER_ID <> :OLD.ORDER_ID THEN
                RAISE_APPLICATION_ERROR(
                    -20007,
                    'A primary payment order cannot be changed'
                );
            END IF;

            IF (:OLD.PAYMENT_ATTEMPT_ID IS NULL
                    AND :NEW.PAYMENT_ATTEMPT_ID IS NOT NULL)
               OR (:OLD.PAYMENT_ATTEMPT_ID IS NOT NULL
                    AND (
                        :NEW.PAYMENT_ATTEMPT_ID IS NULL
                        OR :NEW.PAYMENT_ATTEMPT_ID <> :OLD.PAYMENT_ATTEMPT_ID
                    )) THEN
                RAISE_APPLICATION_ERROR(
                    -20008,
                    'A primary payment attempt cannot be changed'
                );
            END IF;

            IF :NEW.CAPTURED_AT IS NULL
               OR :NEW.CAPTURED_AT <> :OLD.CAPTURED_AT THEN
                RAISE_APPLICATION_ERROR(
                    -20009,
                    'A primary payment capture timestamp cannot be changed'
                );
            END IF;

            IF :NEW.AMOUNT_PAISE IS NULL
               OR :NEW.AMOUNT_PAISE <> :OLD.AMOUNT_PAISE
               OR :NEW.CURRENCY IS NULL
               OR :NEW.CURRENCY <> :OLD.CURRENCY THEN
                RAISE_APPLICATION_ERROR(
                    -20013,
                    'A primary payment amount and currency cannot be changed'
                );
            END IF;

            IF :NEW.GATEWAY_STATUS IS NULL THEN
                RAISE_APPLICATION_ERROR(
                    -20010,
                    'A primary payment gateway status cannot be cleared'
                );
            END IF;
        ELSIF :OLD.IS_PRIMARY = 0 AND :NEW.IS_PRIMARY = 1 THEN
            IF :NEW.ORDER_ID IS NULL
               OR :NEW.CLASSIFICATION IS NULL
               OR :NEW.CLASSIFICATION <> 'EXPECTED'
               OR :NEW.CAPTURED_AT IS NULL
               OR :NEW.GATEWAY_STATUS IS NULL
               OR LOWER(:NEW.GATEWAY_STATUS) <> 'captured' THEN
                RAISE_APPLICATION_ERROR(
                    -20011,
                    'Only an expected captured payment can become primary'
                );
            END IF;
        END IF;
    END IF;

    :NEW.UPDATED_AT := SYSTIMESTAMP;
END;
/

-- Add the nullable transaction relationship to the existing webhook table.
ALTER TABLE PAYMENT_WEBHOOK_EVENT
    ADD (PAYMENT_TRANSACTION_ID NUMBER);

ALTER TABLE PAYMENT_WEBHOOK_EVENT
    ADD CONSTRAINT FK_PAY_WEB_EVT_TX
        FOREIGN KEY (PAYMENT_TRANSACTION_ID)
        REFERENCES PAYMENT_TRANSACTION (ID);

CREATE INDEX IX_PAY_WEB_EVT_TX
    ON PAYMENT_WEBHOOK_EVENT (PAYMENT_TRANSACTION_ID);

COMMENT ON TABLE PAYMENT_TRANSACTION IS
    'One audit row per distinct gateway payment ID; multiple rows may reference one order or payment attempt.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.GATEWAY_CODE IS
    'Uppercase payment gateway identifier.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.GATEWAY_PAYMENT_ID IS
    'Immutable gateway payment ID; unique together with GATEWAY_CODE.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.ORDER_ID IS
    'Optional associated restaurant order; null while the payment is uncorrelated.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.PAYMENT_ATTEMPT_ID IS
    'Optional associated payment attempt; when present it must belong to ORDER_ID.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.AMOUNT_PAISE IS
    'Actual gateway-reported amount in paise; nullable only for unmatched legacy records.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.CURRENCY IS
    'Three-letter uppercase currency code.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.PAYMENT_METHOD IS
    'Payment method reported by the gateway.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.GATEWAY_STATUS IS
    'Current gateway payment status; a captured status is required when the row becomes primary.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.CAPTURED_AT IS
    'Gateway-reported capture timestamp; null until capture is confirmed.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.FIRST_SEEN_AT IS
    'Timestamp when this application first recorded the payment ID; immutable.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.UPDATED_AT IS
    'Last transaction update time, maintained by TRG_PAY_TX_BIU.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.CLASSIFICATION IS
    'Payment reconciliation classification: EXPECTED, EXCESS, AMOUNT_MISMATCH, or UNMATCHED.';
COMMENT ON COLUMN PAYMENT_TRANSACTION.IS_PRIMARY IS
    'Indicates the single expected captured transaction selected as the order payment.';
COMMENT ON COLUMN PAYMENT_WEBHOOK_EVENT.PAYMENT_TRANSACTION_ID IS
    'Optional link to the payment transaction referenced by this webhook event.';

-- Audit rows are append-only and cannot be deleted.
CREATE OR REPLACE TRIGGER TRG_PAY_TX_BD
BEFORE DELETE ON PAYMENT_TRANSACTION
FOR EACH ROW
BEGIN
    RAISE_APPLICATION_ERROR(
        -20012,
        'Payment audit records cannot be deleted'
    );
END;
/

-- Final executable statement: preserve legacy payment IDs without inventing
-- an actual captured amount or timestamp. Do not place DDL after this INSERT.
INSERT INTO PAYMENT_TRANSACTION (
    GATEWAY_CODE,
    GATEWAY_PAYMENT_ID,
    ORDER_ID,
    PAYMENT_ATTEMPT_ID,
    AMOUNT_PAISE,
    CURRENCY,
    PAYMENT_METHOD,
    GATEWAY_STATUS,
    CAPTURED_AT,
    FIRST_SEEN_AT,
    UPDATED_AT,
    CLASSIFICATION,
    IS_PRIMARY
)
SELECT
    'RAZORPAY',
    pa.RAZORPAY_PAYMENT_ID,
    pa.ORDER_ID,
    pa.ID,
    NULL,
    pa.CURRENCY,
    pa.PAYMENT_METHOD,
    pa.GATEWAY_PAYMENT_STATUS,
    NULL,
    SYSTIMESTAMP,
    SYSTIMESTAMP,
    'UNMATCHED',
    0
FROM PAYMENT_ATTEMPT pa
WHERE pa.RAZORPAY_PAYMENT_ID IS NOT NULL;
