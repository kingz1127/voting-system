-- Runs once, on first container creation only.
-- If you add a database here after the container exists, it will NOT run
-- automatically. Either drop the volume (docker compose down -v) or create
-- the database manually with psql.
--
-- Every service owns its own database. No service reads another's database.

CREATE DATABASE identity;
CREATE DATABASE auth;
-- Added as each service is built:
-- CREATE DATABASE voter;
-- CREATE DATABASE election;
-- CREATE DATABASE candidate;
-- CREATE DATABASE ballot;
-- CREATE DATABASE tally;
-- CREATE DATABASE notification;
-- CREATE DATABASE audit;