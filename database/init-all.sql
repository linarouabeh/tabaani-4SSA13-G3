-- Une base par microservice (exécuté au 1er démarrage du conteneur MySQL)
CREATE DATABASE IF NOT EXISTS vehicle_rental_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS user_db           CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS payment_db        CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
