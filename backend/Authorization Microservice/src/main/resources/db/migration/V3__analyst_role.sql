DO $$
DECLARE
    constraint_name text;
BEGIN
    FOR constraint_name IN
        SELECT conname FROM pg_constraint WHERE conrelid = 'credentials'::regclass AND contype = 'c'
    LOOP
        EXECUTE format('ALTER TABLE credentials DROP CONSTRAINT %I', constraint_name);
    END LOOP;
END $$;
