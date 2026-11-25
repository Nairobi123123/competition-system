-- Passwords must always be written by the application as BCrypt hashes.
ALTER TABLE comp_user
    ALTER COLUMN password DROP DEFAULT;
