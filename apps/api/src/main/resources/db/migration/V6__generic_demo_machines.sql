-- The demo farm's machines used manufacturer names. Databases seeded before this change get the
-- same generic names that DemoDataSeeder now gives. Only the demo machines match all three values.
UPDATE "Machine" SET "name" = 'Main tractor', "brand" = NULL, "model" = NULL
WHERE "name" = 'Fendt 724' AND "brand" = 'Fendt' AND "model" = '724 Vario';

UPDATE "Machine" SET "name" = 'Combine harvester', "brand" = NULL, "model" = NULL
WHERE "name" = 'Claas Lexion' AND "brand" = 'Claas' AND "model" = 'Lexion 760';

UPDATE "Machine" SET "name" = 'Self-propelled sprayer', "brand" = NULL, "model" = NULL
WHERE "name" = 'John Deere R4040' AND "brand" = 'John Deere' AND "model" = 'R4040i';
