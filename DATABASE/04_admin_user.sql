-- Register an account through POST /api/auth/register, then replace the email below and run this script.
UPDATE APP_USER
SET ROLE = 'ADMIN'
WHERE EMAIL = LOWER('admin@example.com');

COMMIT;
