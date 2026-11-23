-- Una base por microservicio en el mismo servidor MySQL. Las tablas las crea cada servicio (ddl-auto=update)
CREATE DATABASE IF NOT EXISTS triskeledu_usuarios CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS triskeledu_contenido CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS triskeledu_progreso CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- El usuario de la aplicación solo tiene permisos sobre estas tres bases
GRANT ALL PRIVILEGES ON triskeledu_usuarios.* TO 'triskeledu'@'%';
GRANT ALL PRIVILEGES ON triskeledu_contenido.* TO 'triskeledu'@'%';
GRANT ALL PRIVILEGES ON triskeledu_progreso.* TO 'triskeledu'@'%';
FLUSH PRIVILEGES;
