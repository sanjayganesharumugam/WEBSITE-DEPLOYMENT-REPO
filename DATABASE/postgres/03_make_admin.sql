-- Register an account on the website first, then run this with your email.
UPDATE app_user SET role = 'ADMIN' WHERE email = lower('your@email.com');
