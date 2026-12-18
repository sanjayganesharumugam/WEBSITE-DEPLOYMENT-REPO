-- Additive cart checkout snapshot migration.
-- Requires CART_ITEM, ORDER_ITEM, and the existing cart/order-item constraints.
--
-- IMPORTANT: Oracle DDL commits implicitly before and after each DDL statement.
-- This migration is not atomic; statements completed before a failure remain committed.
-- Do not blindly rerun this file or suppress DDL errors. Inspect the live schema
-- and use a state-specific recovery plan if any statement fails.
--
-- Run this file as a script in SQLcl or SQL*Plus so a failed preflight exits
-- before any DDL. The diagnostics below are read-only; the PL/SQL gate raises
-- an error for every unsatisfied prerequisite.
WHENEVER SQLERROR EXIT SQL.SQLCODE

-- Preflight: compare baseline column types, precision/scale, and nullability.
WITH expected_columns AS (
    SELECT 'CART_ITEM' table_name, 'ID' column_name, 'NUMBER' data_type,
           CAST(NULL AS NUMBER) data_precision, CAST(NULL AS NUMBER) data_scale,
           CAST(NULL AS NUMBER) char_length, 'N' nullable
    FROM DUAL
    UNION ALL
    SELECT 'CART_ITEM', 'USER_ID', 'NUMBER', NULL, NULL, NULL, 'N' FROM DUAL
    UNION ALL
    SELECT 'CART_ITEM', 'DISH_ID', 'NUMBER', NULL, NULL, NULL, 'N' FROM DUAL
    UNION ALL
    SELECT 'CART_ITEM', 'QUANTITY', 'NUMBER', 10, 0, NULL, 'N' FROM DUAL
    UNION ALL
    SELECT 'ORDER_ITEM', 'ID', 'NUMBER', NULL, NULL, NULL, 'N' FROM DUAL
    UNION ALL
    SELECT 'ORDER_ITEM', 'ORDER_ID', 'NUMBER', NULL, NULL, NULL, 'N' FROM DUAL
    UNION ALL
    SELECT 'ORDER_ITEM', 'DISH_NAME', 'VARCHAR2', NULL, NULL, 120, 'N' FROM DUAL
    UNION ALL
    SELECT 'ORDER_ITEM', 'UNIT_PRICE', 'NUMBER', 10, 2, NULL, 'N' FROM DUAL
    UNION ALL
    SELECT 'ORDER_ITEM', 'QUANTITY', 'NUMBER', 10, 0, NULL, 'N' FROM DUAL
    UNION ALL
    SELECT 'ORDER_ITEM', 'DISH_ID', 'NUMBER', NULL, NULL, NULL, 'Y' FROM DUAL
)
SELECT
    expected_columns.TABLE_NAME,
    expected_columns.COLUMN_NAME,
    expected_columns.DATA_TYPE AS EXPECTED_TYPE,
    actual_columns.DATA_TYPE AS ACTUAL_TYPE,
    expected_columns.DATA_PRECISION AS EXPECTED_PRECISION,
    actual_columns.DATA_PRECISION AS ACTUAL_PRECISION,
    expected_columns.DATA_SCALE AS EXPECTED_SCALE,
    actual_columns.DATA_SCALE AS ACTUAL_SCALE,
    expected_columns.CHAR_LENGTH AS EXPECTED_CHAR_LENGTH,
    actual_columns.CHAR_LENGTH AS ACTUAL_CHAR_LENGTH,
    expected_columns.NULLABLE AS EXPECTED_NULLABLE,
    actual_columns.NULLABLE AS ACTUAL_NULLABLE,
    CASE
        WHEN actual_columns.COLUMN_NAME IS NULL THEN 'STOP - MISSING'
        WHEN actual_columns.DATA_TYPE <> expected_columns.DATA_TYPE THEN 'STOP - TYPE'
        WHEN NVL(actual_columns.DATA_PRECISION, -1)
             <> NVL(expected_columns.DATA_PRECISION, -1) THEN 'STOP - PRECISION'
        WHEN NVL(actual_columns.DATA_SCALE, -1)
             <> NVL(expected_columns.DATA_SCALE, -1) THEN 'STOP - SCALE'
        WHEN expected_columns.CHAR_LENGTH IS NOT NULL
             AND actual_columns.CHAR_LENGTH <> expected_columns.CHAR_LENGTH
             THEN 'STOP - LENGTH'
        WHEN actual_columns.NULLABLE <> expected_columns.NULLABLE THEN 'STOP - NULLABILITY'
        ELSE 'OK'
    END AS PREFLIGHT_RESULT
FROM expected_columns
LEFT JOIN USER_TAB_COLUMNS actual_columns
    ON actual_columns.TABLE_NAME = expected_columns.TABLE_NAME
   AND actual_columns.COLUMN_NAME = expected_columns.COLUMN_NAME
ORDER BY expected_columns.TABLE_NAME, expected_columns.COLUMN_NAME;

-- Preflight: show target constraints and any collisions with the new names.
SELECT
    CONSTRAINT_NAME,
    TABLE_NAME,
    CONSTRAINT_TYPE,
    STATUS,
    VALIDATED,
    R_CONSTRAINT_NAME
FROM USER_CONSTRAINTS
WHERE TABLE_NAME IN ('CART_ITEM', 'ORDER_ITEM')
   OR CONSTRAINT_NAME IN (
       'CK_CART_ITEM_REVISION',
       'CK_ORDER_ITEM_CART_SNAPSHOT'
   )
ORDER BY TABLE_NAME, CONSTRAINT_NAME;

-- Fail-fast preflight. If any assertion fails, stop and resolve schema drift.
-- Do not continue to the ALTER TABLE statements or suppress the error.
DECLARE
    v_count PLS_INTEGER;

    PROCEDURE require_condition(p_condition BOOLEAN, p_message VARCHAR2) IS
    BEGIN
        IF NOT p_condition THEN
            RAISE_APPLICATION_ERROR(
                -20001,
                'STOP: ' || p_message || '. Do not continue with migration DDL.'
            );
        END IF;
    END require_condition;
BEGIN
    FOR expected_column IN (
        SELECT 'CART_ITEM' table_name, 'ID' column_name, 'NUMBER' data_type,
               CAST(NULL AS NUMBER) data_precision, CAST(NULL AS NUMBER) data_scale,
               CAST(NULL AS NUMBER) char_length, 'N' nullable
        FROM DUAL
        UNION ALL
        SELECT 'CART_ITEM', 'USER_ID', 'NUMBER', NULL, NULL, NULL, 'N' FROM DUAL
        UNION ALL
        SELECT 'CART_ITEM', 'DISH_ID', 'NUMBER', NULL, NULL, NULL, 'N' FROM DUAL
        UNION ALL
        SELECT 'CART_ITEM', 'QUANTITY', 'NUMBER', 10, 0, NULL, 'N' FROM DUAL
        UNION ALL
        SELECT 'ORDER_ITEM', 'ID', 'NUMBER', NULL, NULL, NULL, 'N' FROM DUAL
        UNION ALL
        SELECT 'ORDER_ITEM', 'ORDER_ID', 'NUMBER', NULL, NULL, NULL, 'N' FROM DUAL
        UNION ALL
        SELECT 'ORDER_ITEM', 'DISH_NAME', 'VARCHAR2', NULL, NULL, 120, 'N' FROM DUAL
        UNION ALL
        SELECT 'ORDER_ITEM', 'UNIT_PRICE', 'NUMBER', 10, 2, NULL, 'N' FROM DUAL
        UNION ALL
        SELECT 'ORDER_ITEM', 'QUANTITY', 'NUMBER', 10, 0, NULL, 'N' FROM DUAL
        UNION ALL
        SELECT 'ORDER_ITEM', 'DISH_ID', 'NUMBER', NULL, NULL, NULL, 'Y' FROM DUAL
    ) LOOP
        SELECT COUNT(*)
        INTO v_count
        FROM USER_TAB_COLUMNS c
        WHERE c.TABLE_NAME = expected_column.table_name
          AND c.COLUMN_NAME = expected_column.column_name
          AND c.DATA_TYPE = expected_column.data_type
          AND (
              (expected_column.data_precision IS NULL AND c.DATA_PRECISION IS NULL)
              OR c.DATA_PRECISION = expected_column.data_precision
          )
          AND (
              (expected_column.data_scale IS NULL AND c.DATA_SCALE IS NULL)
              OR c.DATA_SCALE = expected_column.data_scale
          )
          AND (
              expected_column.char_length IS NULL
              OR c.CHAR_LENGTH = expected_column.char_length
          )
          AND c.NULLABLE = expected_column.nullable;

        require_condition(
            v_count = 1,
            'Expected baseline column/type/nullability missing or mismatched: '
                || expected_column.table_name || '.' || expected_column.column_name
        );
    END LOOP;

    SELECT COUNT(*)
    INTO v_count
    FROM USER_CONSTRAINTS c
    WHERE c.TABLE_NAME = 'CART_ITEM'
      AND c.CONSTRAINT_TYPE = 'P'
      AND c.STATUS = 'ENABLED'
      AND c.VALIDATED = 'VALIDATED'
      AND (
          SELECT COUNT(*)
          FROM USER_CONS_COLUMNS cc
          WHERE cc.TABLE_NAME = c.TABLE_NAME
            AND cc.CONSTRAINT_NAME = c.CONSTRAINT_NAME
      ) = 1
      AND EXISTS (
          SELECT 1
          FROM USER_CONS_COLUMNS cc
          WHERE cc.TABLE_NAME = c.TABLE_NAME
            AND cc.CONSTRAINT_NAME = c.CONSTRAINT_NAME
            AND cc.COLUMN_NAME = 'ID'
            AND cc.POSITION = 1
      );
    require_condition(v_count = 1, 'CART_ITEM primary key on ID is not enabled and validated');

    SELECT COUNT(*)
    INTO v_count
    FROM USER_CONSTRAINTS c
    WHERE c.TABLE_NAME = 'CART_ITEM'
      AND c.CONSTRAINT_TYPE = 'U'
      AND c.STATUS = 'ENABLED'
      AND c.VALIDATED = 'VALIDATED'
      AND (
          SELECT COUNT(*)
          FROM USER_CONS_COLUMNS cc
          WHERE cc.TABLE_NAME = c.TABLE_NAME
            AND cc.CONSTRAINT_NAME = c.CONSTRAINT_NAME
      ) = 2
      AND EXISTS (
          SELECT 1
          FROM USER_CONS_COLUMNS cc
          WHERE cc.TABLE_NAME = c.TABLE_NAME
            AND cc.CONSTRAINT_NAME = c.CONSTRAINT_NAME
            AND cc.COLUMN_NAME = 'USER_ID'
            AND cc.POSITION = 1
      )
      AND EXISTS (
          SELECT 1
          FROM USER_CONS_COLUMNS cc
          WHERE cc.TABLE_NAME = c.TABLE_NAME
            AND cc.CONSTRAINT_NAME = c.CONSTRAINT_NAME
            AND cc.COLUMN_NAME = 'DISH_ID'
            AND cc.POSITION = 2
      );
    require_condition(
        v_count = 1,
        'CART_ITEM unique constraint on (USER_ID, DISH_ID) is not enabled and validated'
    );

    SELECT COUNT(*)
    INTO v_count
    FROM USER_CONSTRAINTS c
    WHERE c.TABLE_NAME = 'CART_ITEM'
      AND c.CONSTRAINT_TYPE = 'R'
      AND (c.STATUS <> 'ENABLED' OR c.VALIDATED <> 'VALIDATED');
    require_condition(v_count = 0, 'One or more CART_ITEM foreign keys are disabled or unvalidated');

    FOR expected_fk IN (
        SELECT 'CART_ITEM' table_name, 'FK_CART_USER' constraint_name,
               'USER_ID' source_column, 'APP_USER' parent_table
        FROM DUAL
        UNION ALL
        SELECT 'CART_ITEM', 'FK_CART_DISH', 'DISH_ID', 'DISH' FROM DUAL
        UNION ALL
        SELECT 'ORDER_ITEM', 'FK_ORDER_ITEM_ORDER', 'ORDER_ID', 'RESTAURANT_ORDER'
        FROM DUAL
        UNION ALL
        SELECT 'ORDER_ITEM', 'FK_ORDER_ITEM_DISH', 'DISH_ID', 'DISH' FROM DUAL
    ) LOOP
        SELECT COUNT(*)
        INTO v_count
        FROM USER_CONSTRAINTS c
        JOIN USER_CONSTRAINTS parent_constraint
            ON parent_constraint.CONSTRAINT_NAME = c.R_CONSTRAINT_NAME
        WHERE c.TABLE_NAME = expected_fk.table_name
          AND c.CONSTRAINT_NAME = expected_fk.constraint_name
          AND c.CONSTRAINT_TYPE = 'R'
          AND c.STATUS = 'ENABLED'
          AND c.VALIDATED = 'VALIDATED'
          AND parent_constraint.TABLE_NAME = expected_fk.parent_table
          AND parent_constraint.CONSTRAINT_TYPE IN ('P', 'U')
          AND (
              SELECT COUNT(*)
              FROM USER_CONS_COLUMNS cc
              WHERE cc.TABLE_NAME = c.TABLE_NAME
                AND cc.CONSTRAINT_NAME = c.CONSTRAINT_NAME
          ) = 1
          AND EXISTS (
              SELECT 1
              FROM USER_CONS_COLUMNS cc
              WHERE cc.TABLE_NAME = c.TABLE_NAME
                AND cc.CONSTRAINT_NAME = c.CONSTRAINT_NAME
                AND cc.COLUMN_NAME = expected_fk.source_column
                AND cc.POSITION = 1
          )
          AND (
              SELECT COUNT(*)
              FROM USER_CONS_COLUMNS pc
              WHERE pc.TABLE_NAME = parent_constraint.TABLE_NAME
                AND pc.CONSTRAINT_NAME = parent_constraint.CONSTRAINT_NAME
          ) = 1
          AND EXISTS (
              SELECT 1
              FROM USER_CONS_COLUMNS pc
              WHERE pc.TABLE_NAME = parent_constraint.TABLE_NAME
                AND pc.CONSTRAINT_NAME = parent_constraint.CONSTRAINT_NAME
                AND pc.COLUMN_NAME = 'ID'
                AND pc.POSITION = 1
          );
        require_condition(
            v_count = 1,
            'Required foreign key is missing, mismatched, disabled, or unvalidated: '
                || expected_fk.constraint_name
        );
    END LOOP;

    SELECT COUNT(*)
    INTO v_count
    FROM USER_CONSTRAINTS c
    WHERE c.TABLE_NAME = 'ORDER_ITEM'
      AND c.CONSTRAINT_TYPE = 'P'
      AND c.STATUS = 'ENABLED'
      AND c.VALIDATED = 'VALIDATED'
      AND (
          SELECT COUNT(*)
          FROM USER_CONS_COLUMNS cc
          WHERE cc.TABLE_NAME = c.TABLE_NAME
            AND cc.CONSTRAINT_NAME = c.CONSTRAINT_NAME
      ) = 1
      AND EXISTS (
          SELECT 1
          FROM USER_CONS_COLUMNS cc
          WHERE cc.TABLE_NAME = c.TABLE_NAME
            AND cc.CONSTRAINT_NAME = c.CONSTRAINT_NAME
            AND cc.COLUMN_NAME = 'ID'
            AND cc.POSITION = 1
      );
    require_condition(v_count = 1, 'ORDER_ITEM primary key on ID is not enabled and validated');

    SELECT COUNT(*)
    INTO v_count
    FROM USER_CONSTRAINTS c
    WHERE c.TABLE_NAME = 'ORDER_ITEM'
      AND c.CONSTRAINT_TYPE = 'R'
      AND (c.STATUS <> 'ENABLED' OR c.VALIDATED <> 'VALIDATED');
    require_condition(v_count = 0, 'One or more ORDER_ITEM foreign keys are disabled or unvalidated');

    SELECT COUNT(*)
    INTO v_count
    FROM USER_TAB_COLUMNS
    WHERE (TABLE_NAME = 'CART_ITEM' AND COLUMN_NAME = 'CART_REVISION')
       OR (
           TABLE_NAME = 'ORDER_ITEM'
           AND COLUMN_NAME IN ('SOURCE_CART_ITEM_ID', 'SOURCE_CART_ITEM_REVISION')
       );
    require_condition(v_count = 0, 'One or more migration columns already exist');

    SELECT COUNT(*)
    INTO v_count
    FROM USER_CONSTRAINTS
    WHERE CONSTRAINT_NAME IN (
        'CK_CART_ITEM_REVISION',
        'CK_ORDER_ITEM_CART_SNAPSHOT'
    );
    require_condition(v_count = 0, 'One or more new constraint names already exist');
END;
/

-- If the fail-fast block reports STOP or an error, do not continue. Resolve the
-- reported schema issue and rerun the complete preflight before applying DDL.

-- Do not add or alter ORDER_ITEM.DISH_ID or FK_ORDER_ITEM_DISH.
-- Existing ORDER_ITEM rows retain NULL snapshot values; no historical cart
-- identity or revision is inferred or backfilled.

ALTER TABLE CART_ITEM
    ADD (CART_REVISION NUMBER(19) DEFAULT 0 NOT NULL);

ALTER TABLE CART_ITEM
    ADD CONSTRAINT CK_CART_ITEM_REVISION
        CHECK (CART_REVISION >= 0)
        ENABLE VALIDATE;

ALTER TABLE ORDER_ITEM
    ADD (
        SOURCE_CART_ITEM_ID NUMBER,
        SOURCE_CART_ITEM_REVISION NUMBER(19)
    );

ALTER TABLE ORDER_ITEM
    ADD CONSTRAINT CK_ORDER_ITEM_CART_SNAPSHOT
        CHECK (
            (
                SOURCE_CART_ITEM_ID IS NULL
                AND SOURCE_CART_ITEM_REVISION IS NULL
            )
            OR
            (
                SOURCE_CART_ITEM_ID IS NOT NULL
                AND SOURCE_CART_ITEM_ID > 0
                AND SOURCE_CART_ITEM_REVISION IS NOT NULL
                AND SOURCE_CART_ITEM_REVISION >= 0
            )
        )
        ENABLE VALIDATE;

-- Recovery guidance: after a failure, rerun the preflight queries and inspect
-- USER_TAB_COLUMNS and USER_CONSTRAINTS. Determine exactly which DDL statements
-- committed, then prepare a reviewed, state-specific forward-recovery script.
-- Do not drop columns or constraints automatically; retain these additive
-- columns if application code is rolled back.
