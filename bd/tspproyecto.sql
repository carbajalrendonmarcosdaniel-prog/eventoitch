-- =====================================================================
--  EventoITCH - Script de base de datos (reinicio completo)
--  Uso: ejecutar COMPLETO en MySQL Workbench (rayo "Execute all").
--  BORRA todas las tablas de tspproyecto (nuevas y antiguas) y las crea
--  de nuevo con la estructura que usa el proyecto, más datos de prueba.
--  Se puede ejecutar las veces que quieras: siempre queda igual.
--
--  Datos de prueba pensados para la revisión:
--   * Eventos PASADOS con asistencias ya registradas (la app solo deja
--     registrar asistencia del día actual, por eso se cargan aquí), incluidos
--     dos en la "Cancha de futbol" (al aire libre) con su consulta de clima.
--   * DOS eventos HOY de 07:00 a 20:00 ("Plática de Bienvenida" y "Taller de
--     Robótica") con alumnos, un docente y un invitado ya inscritos, sus
--     códigos QR ya generados (ver la tabla de abajo) y algunas entradas de
--     hoy ya registradas, para demostrar el pase de lista con QR en vivo.
--   * Eventos FUTUROS para la portada pública, incluido uno en sábado
--     que se permite porque ese día está en dia_habilitado.
--
--  Cuentas de prueba (usuario / contraseña). Las contraseñas se guardan
--  cifradas con BCrypt en la tabla autenticacion:
--   ADMINISTRADOR  admin          / admin123
--   ORGANIZADOR    organizador    / org123
--   DOCENTE        MOPP800101AB1  / docente123
--   ESTUDIANTE     22520101       / alumno123   (Ana López; también 22520102,
--                  22520103, 22520104, 25520201, 25520202 con alumno123)
--   INVITADO       SAGR750505XY2  / invitado123
--
--  Códigos QR de HOY (se escriben o pegan en Asistencia, o se leen con lector):
--   Plática de Bienvenida:  QR-BIENV-CARLOS   QR-BIENV-FERNANDA   QR-BIENV-LUIS
--                           QR-BIENV-RICARDO (invitado)   QR-BIENV-ANA (ya registró entrada hoy)
--   Taller de Robótica:     QR-ROBOT-JORGE    QR-ROBOT-PATRICIA (docente)
--                           QR-ROBOT-MARIA (ya registró entrada hoy)
--   De otro evento (para probar el rechazo): QR-CONF-ANA (Conferencia)
-- =====================================================================
-- Los acentos del script vienen en UTF-8 (necesario cuando lo carga el contenedor de MySQL en Docker)
SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS tspproyecto CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE tspproyecto;

-- ---------------------------------------------------------------------
-- 1) BORRAR TODO (tablas actuales y duplicadas de versiones anteriores)
-- ---------------------------------------------------------------------
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS solicitud;
DROP TABLE IF EXISTS reporte;
DROP TABLE IF EXISTS constancia;
DROP TABLE IF EXISTS clima;
DROP TABLE IF EXISTS asistencia;
DROP TABLE IF EXISTS codigo_qr;
DROP TABLE IF EXISTS inscripcion;
DROP TABLE IF EXISTS notificacion;
DROP TABLE IF EXISTS dia_habilitado;
DROP TABLE IF EXISTS agenda;
DROP TABLE IF EXISTS agendas;      -- antigua
DROP TABLE IF EXISTS eventos;
DROP TABLE IF EXISTS evento;       -- antigua
DROP TABLE IF EXISTS espacios;
DROP TABLE IF EXISTS espacio;      -- antigua
DROP TABLE IF EXISTS categorias;
DROP TABLE IF EXISTS categoria;    -- antigua
DROP TABLE IF EXISTS autenticacion;
DROP TABLE IF EXISTS usuario;
DROP TABLE IF EXISTS tipo_usuario;
SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------------------
-- 2) CREAR TABLAS (mismos nombres y columnas que las entidades Java)
-- ---------------------------------------------------------------------
-- Módulos 1 y 2: Tipo de usuario (rol) 1 --< Usuario 1 -- 1 Autenticación
CREATE TABLE tipo_usuario (
  id          INT          NOT NULL AUTO_INCREMENT,
  nombre      VARCHAR(30)  NOT NULL,
  descripcion VARCHAR(255),
  estatus     INT          NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_tipo_usuario_nombre (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE usuario (
  id              INT          NOT NULL AUTO_INCREMENT,
  nombre          VARCHAR(80)  NOT NULL,
  apellidos       VARCHAR(100) NOT NULL,
  numero_control  VARCHAR(30)  NOT NULL,
  email           VARCHAR(120) NOT NULL,
  telefono        VARCHAR(20),
  fotografia      VARCHAR(255),
  tipo_usuario_id INT          NOT NULL,
  estatus         INT          NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_usuario_numero_control (numero_control),
  UNIQUE KEY uk_usuario_email (email),
  CONSTRAINT fk_usuario_tipo FOREIGN KEY (tipo_usuario_id) REFERENCES tipo_usuario (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE autenticacion (
  id            INT          NOT NULL AUTO_INCREMENT,
  usuario_id    INT          NOT NULL,
  username      VARCHAR(50)  NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  rol_id        INT          NOT NULL,
  ultimo_acceso DATETIME(6),
  estatus       INT          NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_autenticacion_usuario (usuario_id),
  UNIQUE KEY uk_autenticacion_username (username),
  CONSTRAINT fk_autenticacion_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
  CONSTRAINT fk_autenticacion_rol     FOREIGN KEY (rol_id)     REFERENCES tipo_usuario (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE categorias (
  id                  INT          NOT NULL AUTO_INCREMENT,
  nombre              VARCHAR(255),
  descripcion         VARCHAR(255),
  color_identificador VARCHAR(255),
  estatus             INT,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE espacios (
  id               INT          NOT NULL AUTO_INCREMENT,
  nombre           VARCHAR(255),
  foto_lugar       VARCHAR(255),
  tipo             VARCHAR(255),
  capacidad        INT,
  es_al_aire_libre TINYINT(1),
  ubicacion_fisica VARCHAR(255),
  estado           VARCHAR(255),
  estatus          INT,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE eventos (
  id               INT          NOT NULL AUTO_INCREMENT,
  titulo           VARCHAR(255),
  descripcion      TEXT,
  id_categoria     INT,
  id_espacio       INT,
  organizador      VARCHAR(255),
  cupo_maximo      INT,
  es_al_aire_libre TINYINT(1),
  estado           VARCHAR(255),
  estatus          INT,
  PRIMARY KEY (id),
  CONSTRAINT fk_eventos_categoria FOREIGN KEY (id_categoria) REFERENCES categorias (id),
  CONSTRAINT fk_eventos_espacio   FOREIGN KEY (id_espacio)   REFERENCES espacios (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE agenda (
  id                    INT          NOT NULL AUTO_INCREMENT,
  evento_id             INT          NOT NULL,
  espacio_id            INT          NOT NULL,
  fecha_inicio          DATE         NOT NULL,
  fecha_fin             DATE         NOT NULL,
  hora_inicio           TIME(6)      NOT NULL,
  hora_fin              TIME(6)      NOT NULL,
  estado_disponibilidad VARCHAR(255) NOT NULL,
  estatus               INT          NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_agenda_evento  FOREIGN KEY (evento_id)  REFERENCES eventos (id),
  CONSTRAINT fk_agenda_espacio FOREIGN KEY (espacio_id) REFERENCES espacios (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Excepciones de calendario: sábados/domingos que el administrador habilita
CREATE TABLE dia_habilitado (
  id      INT          NOT NULL AUTO_INCREMENT,
  fecha   DATE         NOT NULL,
  motivo  VARCHAR(200),
  estatus INT          NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_dia_habilitado_fecha (fecha)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE inscripcion (
  id                INT          NOT NULL AUTO_INCREMENT,
  evento_id         INT          NOT NULL,
  tipo_participante ENUM('DOCENTE','ESTUDIANTE','INVITADO'),
  id_usuario        INT,          -- participante registrado (de su perfil salen nombre, no. control y correo)
  estudiante        VARCHAR(150) NOT NULL,
  numero_control    VARCHAR(30),
  email             VARCHAR(120),
  fecha_inscripcion DATETIME(6)  NOT NULL,
  estado            VARCHAR(255) NOT NULL,
  estatus           INT          NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_inscripcion_evento  FOREIGN KEY (evento_id)  REFERENCES eventos (id),
  CONSTRAINT fk_inscripcion_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE codigo_qr (
  id                INT          NOT NULL AUTO_INCREMENT,
  inscripcion_id    INT          NOT NULL,
  codigo_hash       VARCHAR(150) NOT NULL,
  qr_imagen_base64  LONGTEXT,
  fecha_generacion  DATETIME(6)  NOT NULL,
  fecha_expiracion  DATETIME(6),
  fue_usado         TINYINT(1)   NOT NULL,
  estatus           INT          NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_qr_inscripcion (inscripcion_id),
  UNIQUE KEY uk_qr_hash (codigo_hash),
  CONSTRAINT fk_qr_inscripcion FOREIGN KEY (inscripcion_id) REFERENCES inscripcion (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE asistencia (
  id                 INT          NOT NULL AUTO_INCREMENT,
  inscripcion_id     INT          NOT NULL,
  evento_id          INT          NOT NULL,
  estudiante         VARCHAR(150) NOT NULL,
  fecha_asistencia   DATE         NOT NULL,
  fecha_hora_entrada DATETIME(6)  NOT NULL,
  metodo_validacion  VARCHAR(255) NOT NULL,
  asistio            TINYINT(1)   NOT NULL,
  estatus            INT          NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_asistencia_inscripcion FOREIGN KEY (inscripcion_id) REFERENCES inscripcion (id),
  CONSTRAINT fk_asistencia_evento      FOREIGN KEY (evento_id)      REFERENCES eventos (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE notificacion (
  id          INT          NOT NULL AUTO_INCREMENT,
  usuario     VARCHAR(150) NOT NULL,
  numero_control VARCHAR(30),     -- destinatario (cada usuario ve solo las suyas)
  titulo      VARCHAR(150) NOT NULL,
  mensaje     TEXT         NOT NULL,
  tipo        VARCHAR(255) NOT NULL,
  fecha_envio DATETIME(6)  NOT NULL,
  leido       TINYINT(1)   NOT NULL,
  estatus     INT          NOT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Módulo 12: consultas a la API del clima
CREATE TABLE clima (
  id                  INT          NOT NULL AUTO_INCREMENT,
  evento_id           INT          NOT NULL,
  fecha_evento        DATE         NOT NULL,
  ciudad              VARCHAR(100) NOT NULL,
  latitud             DOUBLE,
  longitud            DOUBLE,
  temperatura         DOUBLE,
  probabilidad_lluvia INT,
  condicion_climatica VARCHAR(100),
  velocidad_viento    DOUBLE,
  fecha_consulta      DATETIME(6)  NOT NULL,
  alerta_riesgo       TINYINT(1)   NOT NULL,
  motivo_riesgo       VARCHAR(255),
  estatus             INT          NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_clima_evento FOREIGN KEY (evento_id) REFERENCES eventos (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Módulo 10: constancias (el PDF se genera al vuelo desde /constancia/pdf/{folio})
CREATE TABLE constancia (
  id                INT          NOT NULL AUTO_INCREMENT,
  inscripcion_id    INT          NOT NULL,
  evento_id         INT          NOT NULL,
  estudiante        VARCHAR(150) NOT NULL,
  folio_unico       VARCHAR(40)  NOT NULL,
  fecha_emision     DATETIME(6)  NOT NULL,
  url_documento_pdf VARCHAR(255),
  plantilla_usada   VARCHAR(50),
  dias_asistidos    INT,
  dias_evento       INT,
  estatus           INT          NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_constancia_inscripcion (inscripcion_id),
  UNIQUE KEY uk_constancia_folio (folio_unico),
  CONSTRAINT fk_constancia_inscripcion FOREIGN KEY (inscripcion_id) REFERENCES inscripcion (id),
  CONSTRAINT fk_constancia_evento      FOREIGN KEY (evento_id)      REFERENCES eventos (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Módulo 13: historial de reportes
-- Solicitudes: proponer organizar un evento (estudiante, docente, invitado)
-- o pedir entrar a un evento (docente, invitado). Las revisa el administrador.
CREATE TABLE solicitud (
  id               INT          NOT NULL AUTO_INCREMENT,
  tipo             VARCHAR(20)  NOT NULL,   -- ORGANIZAR_EVENTO, INSCRIPCION
  id_usuario       INT          NOT NULL,
  id_evento        INT,                     -- INSCRIPCION: evento pedido; ORGANIZAR_EVENTO: evento creado al aprobar
  titulo           VARCHAR(255),
  descripcion      TEXT,
  id_categoria     INT,
  id_espacio       INT,
  cupo_maximo      INT,
  fecha_propuesta  DATE,
  comentario       TEXT,
  estado           VARCHAR(20)  NOT NULL,   -- PENDIENTE, APROBADA, RECHAZADA
  respuesta        VARCHAR(255),
  fecha_solicitud  DATETIME(6)  NOT NULL,
  fecha_respuesta  DATETIME(6),
  estatus          INT          NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_solicitud_usuario   FOREIGN KEY (id_usuario)   REFERENCES usuario (id),
  CONSTRAINT fk_solicitud_evento    FOREIGN KEY (id_evento)    REFERENCES eventos (id),
  CONSTRAINT fk_solicitud_categoria FOREIGN KEY (id_categoria) REFERENCES categorias (id),
  CONSTRAINT fk_solicitud_espacio   FOREIGN KEY (id_espacio)   REFERENCES espacios (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE reporte (
  id                INT          NOT NULL AUTO_INCREMENT,
  tipo_reporte      VARCHAR(40)  NOT NULL,
  parametros_filtro VARCHAR(255),
  fecha_generacion  DATETIME(6)  NOT NULL,
  datos_resumen     TEXT,
  estatus           INT          NOT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- 3) CATÁLOGOS
-- ---------------------------------------------------------------------
INSERT INTO tipo_usuario (nombre, descripcion, estatus) VALUES
('ADMINISTRADOR', 'Administra catálogos, usuarios, días habilitados y corrige asistencias', 1),
('ORGANIZADOR',   'Gestiona eventos, agenda, inscripciones, asistencia, clima, notificaciones, constancias y reportes', 1),
('DOCENTE',       'Consulta eventos y la asistencia de los alumnos; puede participar en eventos', 1),
('ESTUDIANTE',    'Se inscribe a eventos, presenta su QR, consulta su asistencia, constancias y notificaciones', 1),
('INVITADO',      'Participa en eventos (lo inscribe el organizador); consulta su QR y constancias', 1);

SET @t_admin = (SELECT id FROM tipo_usuario WHERE nombre = 'ADMINISTRADOR');
SET @t_org   = (SELECT id FROM tipo_usuario WHERE nombre = 'ORGANIZADOR');
SET @t_doc   = (SELECT id FROM tipo_usuario WHERE nombre = 'DOCENTE');
SET @t_est   = (SELECT id FROM tipo_usuario WHERE nombre = 'ESTUDIANTE');
SET @t_inv   = (SELECT id FROM tipo_usuario WHERE nombre = 'INVITADO');

INSERT INTO usuario (nombre, apellidos, numero_control, email, telefono, fotografia, tipo_usuario_id, estatus) VALUES
('Administrador', 'del Sistema',      'ADMIN0001',     'admin@chilpancingo.tecnm.mx',       NULL,         NULL, @t_admin, 1),
('Laura',         'Vargas Núñez',     'VANL850303QW1', 'lvargas@chilpancingo.tecnm.mx',     '7471234567', NULL, @t_org,   1),
('Patricia',      'Morales',          'MOPP800101AB1', 'pmorales@chilpancingo.tecnm.mx',    '7477654321', NULL, @t_doc,   1),
('Ricardo',       'Salgado',          'SAGR750505XY2', 'rsalgado@ejemplo.com',              NULL,         NULL, @t_inv,   1),
('Ana',           'López Ramírez',    '22520101',      'l22520101@chilpancingo.tecnm.mx',   NULL,         NULL, @t_est,   1),
('Luis',          'Hernández Soto',   '22520102',      'l22520102@chilpancingo.tecnm.mx',   NULL,         NULL, @t_est,   1),
('María',         'García Torres',    '22520103',      'l22520103@chilpancingo.tecnm.mx',   NULL,         NULL, @t_est,   1),
('Jorge',         'Martínez Ruiz',    '22520104',      'l22520104@chilpancingo.tecnm.mx',   NULL,         NULL, @t_est,   1),
('Carlos',        'Pérez Díaz',       '25520201',      'l25520201@chilpancingo.tecnm.mx',   NULL,         NULL, @t_est,   1),
('Fernanda',      'Ríos Castro',      '25520202',      'l25520202@chilpancingo.tecnm.mx',   NULL,         NULL, @t_est,   1);

-- Contraseñas cifradas con BCrypt (ver la tabla de cuentas al inicio del script)
INSERT INTO autenticacion (usuario_id, username, password_hash, rol_id, ultimo_acceso, estatus)
SELECT u.id,
       CASE u.numero_control WHEN 'ADMIN0001' THEN 'admin' WHEN 'VANL850303QW1' THEN 'organizador' ELSE u.numero_control END,
       CASE u.tipo_usuario_id
         WHEN @t_admin THEN '$2a$10$CZfL913oxAXfl98XhB8ciOOWDnyftseP29QwIu/HvSCHgjKA8CZVq'  -- admin123
         WHEN @t_org   THEN '$2a$10$XlejCSOy5iJSKtO3kxiVJ.LNh.GGIo/DSrNjCe8aTM0MMA.uXfmH.'  -- org123
         WHEN @t_doc   THEN '$2a$10$.UcRsSNpXfSvhFuOs7wj3eiR9FfCvGN63paQ2PhXD4vWneOowJrNS'  -- docente123
         WHEN @t_est   THEN '$2a$10$5txOUoj3L0pBUfr9cLCsfe4A9/M4QQH9d1W7ofsfqF4jh4OMpAwoa'  -- alumno123
         ELSE               '$2a$10$LM4FB2t.zN4KPicEz0gm3uIrGgmfjQajWT4bBfPgaBg3ZOBZmJWDG'  -- invitado123
       END,
       u.tipo_usuario_id, NULL, 1
FROM usuario u;

INSERT INTO espacios (nombre, tipo, capacidad, es_al_aire_libre, ubicacion_fisica, estado, foto_lugar, estatus) VALUES
('Edificio Administrativo', 'AULA',      50, 1, 'Afuera de la dirección', 'DISPONIBLE', 'eae0165b-18e3-41a8-9c5a-d9156e518bef_itch-tecnologico-de-chilpancingo-696x464.jpg', 1),
('Sala Audio Visual',       'AUDITORIO', 45, 0, 'Alado de la cafetería',  'DISPONIBLE', '35f2afe5-84e2-4f9a-ad96-c051e8bc225b_OIP_(1).webp', 1),
('Cancha de futbol',        'CANCHA',    50, 1, 'arriba de los edificios f', 'DISPONIBLE', '79365c07-b49b-4280-b328-47b5d37452ea_OIP.webp', 1);

INSERT INTO categorias (nombre, descripcion, color_identificador, estatus) VALUES
('Académico', 'Talleres, conferencias y cursos', '#0882a1', 1),
('Deportivo', 'Torneos y actividades físicas',   '#2e8b57', 1),
('Cultural',  'Eventos artísticos y culturales', '#b8860b', 1);

SET @cat_acad   = (SELECT id FROM categorias WHERE nombre = 'Académico');
SET @cat_dep    = (SELECT id FROM categorias WHERE nombre = 'Deportivo');
SET @cat_cult   = (SELECT id FROM categorias WHERE nombre = 'Cultural');
SET @esp_admin  = (SELECT id FROM espacios WHERE nombre = 'Edificio Administrativo');
SET @esp_sala   = (SELECT id FROM espacios WHERE nombre = 'Sala Audio Visual');
SET @esp_cancha = (SELECT id FROM espacios WHERE nombre = 'Cancha de futbol');

-- ---------------------------------------------------------------------
-- 4) EVENTOS
-- ---------------------------------------------------------------------
INSERT INTO eventos (titulo, descripcion, id_categoria, id_espacio, organizador, cupo_maximo, es_al_aire_libre, estado, estatus) VALUES
('Taller de Programación',    'Taller práctico de Java y Spring Boot',            @cat_acad, @esp_admin, 'Depto. de Sistemas',       3, 0, 'FINALIZADO', 1),
('Conferencia de Tecnología', 'Charla sobre inteligencia artificial',             @cat_acad, @esp_sala,  'Depto. de Sistemas',      40, 0, 'FINALIZADO', 1),
('Plática de Bienvenida',     'Plática informativa para alumnos de nuevo ingreso', @cat_acad, @esp_sala,  'Servicios Escolares',     45, 0, 'PROGRAMADO', 1),
('Semana de Ingeniería',      'Conferencias y talleres de las ingenierías',        @cat_acad, @esp_sala,  'Subdirección Académica',  40, 0, 'PROGRAMADO', 1),
('Torneo de Básquetbol',      'Torneo interno entre carreras',                     @cat_dep,  @esp_admin, 'Actividades Deportivas',  50, 1, 'PROGRAMADO', 1),
('Muestra de Danza',          'Presentación del grupo de danza folclórica',        @cat_cult, @esp_sala,  'Actividades Culturales',  45, 0, 'PROGRAMADO', 1),
('Taller de Robótica',        'Armado y programación de robots seguidores de línea', @cat_acad, @esp_admin, 'Depto. de Sistemas',     20, 0, 'PROGRAMADO', 1),
-- Ya realizados en la Cancha de futbol (al aire libre)
('Torneo Relámpago de Fútbol', 'Torneo de fútbol 7 entre carreras',                @cat_dep,  @esp_cancha, 'Actividades Deportivas', 30, 1, 'FINALIZADO', 1),
('Rally de Activación Física', 'Circuito de activación física para toda la comunidad', @cat_dep, @esp_cancha, 'Actividades Deportivas', 50, 1, 'FINALIZADO', 1);

-- "Al aire libre" no se captura en el evento: se hereda de su espacio
UPDATE eventos e JOIN espacios s ON s.id = e.id_espacio SET e.es_al_aire_libre = s.es_al_aire_libre;

SET @ev_taller = (SELECT id FROM eventos WHERE titulo = 'Taller de Programación');
SET @ev_conf   = (SELECT id FROM eventos WHERE titulo = 'Conferencia de Tecnología');
SET @ev_hoy    = (SELECT id FROM eventos WHERE titulo = 'Plática de Bienvenida');
SET @ev_semana = (SELECT id FROM eventos WHERE titulo = 'Semana de Ingeniería');
SET @ev_torneo = (SELECT id FROM eventos WHERE titulo = 'Torneo de Básquetbol');
SET @ev_danza  = (SELECT id FROM eventos WHERE titulo = 'Muestra de Danza');
SET @ev_robot  = (SELECT id FROM eventos WHERE titulo = 'Taller de Robótica');
SET @ev_futbol = (SELECT id FROM eventos WHERE titulo = 'Torneo Relámpago de Fútbol');
SET @ev_rally  = (SELECT id FROM eventos WHERE titulo = 'Rally de Activación Física');

-- ---------------------------------------------------------------------
-- 5) AGENDA (lunes a viernes, 07:00 a 20:00)
--    Las fechas futuras y la de hoy se calculan con CURDATE() para que el
--    script siga sirviendo aunque se ejecute otro día.
-- ---------------------------------------------------------------------
-- Pasados (para el historial de asistencias)
INSERT INTO agenda (evento_id, espacio_id, fecha_inicio, fecha_fin, hora_inicio, hora_fin, estado_disponibilidad, estatus) VALUES
(@ev_taller, @esp_admin, '2026-11-09', '2026-11-12', '09:00:00', '14:00:00', 'FINALIZADO', 1),
(@ev_conf,   @esp_sala,  '2026-11-20', '2026-11-20', '10:00:00', '12:00:00', 'FINALIZADO', 1),
-- Cancha de futbol: martes y miércoles 17-18/nov (torneo) y miércoles 25/nov (rally)
(@ev_futbol, @esp_cancha, '2026-11-17', '2026-11-18', '08:00:00', '13:00:00', 'FINALIZADO', 1),
(@ev_rally,  @esp_cancha, '2026-11-25', '2026-11-25', '07:00:00', '09:00:00', 'FINALIZADO', 1);

-- HOY, todo el horario del plantel: permite demostrar el pase de lista en vivo (dos eventos en espacios distintos)
INSERT INTO agenda (evento_id, espacio_id, fecha_inicio, fecha_fin, hora_inicio, hora_fin, estado_disponibilidad, estatus) VALUES
(@ev_hoy,   @esp_sala,  CURDATE(), CURDATE(), '07:00:00', '20:00:00', 'RESERVADO', 1),
(@ev_robot, @esp_admin, CURDATE(), CURDATE(), '07:00:00', '20:00:00', 'RESERVADO', 1);
-- Si el script se ejecuta en sábado o domingo, ese día se habilita para que la demostración funcione
INSERT INTO dia_habilitado (fecha, motivo, estatus)
SELECT CURDATE(), 'Demostración del pase de lista (script de prueba)', 1 FROM DUAL WHERE WEEKDAY(CURDATE()) >= 5;

-- Futuros: lunes a miércoles de la próxima semana
SET @prox_lunes = DATE_ADD(CURDATE(), INTERVAL (7 - WEEKDAY(CURDATE())) DAY);
INSERT INTO agenda (evento_id, espacio_id, fecha_inicio, fecha_fin, hora_inicio, hora_fin, estado_disponibilidad, estatus) VALUES
(@ev_semana, @esp_sala, @prox_lunes, DATE_ADD(@prox_lunes, INTERVAL 2 DAY), '09:00:00', '14:00:00', 'RESERVADO', 1),
(@ev_danza,  @esp_sala, DATE_ADD(@prox_lunes, INTERVAL 3 DAY), DATE_ADD(@prox_lunes, INTERVAL 3 DAY), '16:00:00', '18:00:00', 'RESERVADO', 1);

-- Sábado de la próxima semana: habilitado como excepción por el administrador
SET @prox_sabado = DATE_ADD(@prox_lunes, INTERVAL 5 DAY);
INSERT INTO dia_habilitado (fecha, motivo, estatus) VALUES
(@prox_sabado, 'Torneo deportivo interno entre carreras', 1);
INSERT INTO agenda (evento_id, espacio_id, fecha_inicio, fecha_fin, hora_inicio, hora_fin, estado_disponibilidad, estatus) VALUES
(@ev_torneo, @esp_admin, @prox_sabado, @prox_sabado, '09:00:00', '13:00:00', 'RESERVADO', 1);

-- ---------------------------------------------------------------------
-- 6) INSCRIPCIONES
--    Los QR de los eventos de hoy se cargan más abajo con un código fácil de
--    escribir; la imagen la dibuja la app la primera vez que se abre "Ver QR".
--    Los demás QR los genera la app al abrir "Ver QR".
-- ---------------------------------------------------------------------
INSERT INTO inscripcion (evento_id, tipo_participante, estudiante, numero_control, email, fecha_inscripcion, estado, estatus) VALUES
-- Taller (cupo 3): 3 inscritos y 1 en lista de espera
(@ev_taller, 'ESTUDIANTE', 'Ana López Ramírez',      '22520101', 'l22520101@chilpancingo.tecnm.mx', '2026-11-03 10:15:00', 'INSCRITO',        1),
(@ev_taller, 'ESTUDIANTE', 'Luis Hernández Soto',    '22520102', 'l22520102@chilpancingo.tecnm.mx', '2026-11-03 11:02:00', 'INSCRITO',        1),
(@ev_taller, 'ESTUDIANTE', 'María García Torres',    '22520103', 'l22520103@chilpancingo.tecnm.mx', '2026-11-04 09:40:00', 'INSCRITO',        1),
(@ev_taller, 'ESTUDIANTE', 'Jorge Martínez Ruiz',    '22520104', 'l22520104@chilpancingo.tecnm.mx', '2026-11-05 13:20:00', 'EN_LISTA_ESPERA', 1),
-- Conferencia: un docente y un invitado (los inscribe el organizador) y un alumno
(@ev_conf,   'DOCENTE',    'Patricia Morales',       'MOPP800101AB1', 'pmorales@chilpancingo.tecnm.mx', '2026-11-16 08:30:00', 'INSCRITO', 1),
(@ev_conf,   'INVITADO',   'Ricardo Salgado',        'SAGR750505XY2', 'rsalgado@ejemplo.com',           '2026-11-16 08:35:00', 'INSCRITO', 1),
(@ev_conf,   'ESTUDIANTE', 'Ana López Ramírez',      '22520101', 'l22520101@chilpancingo.tecnm.mx', '2026-11-17 12:00:00', 'INSCRITO', 1),
-- Eventos de HOY: para registrar la entrada con QR en vivo
(@ev_hoy,    'ESTUDIANTE', 'Carlos Pérez Díaz',      '25520201', 'l25520201@chilpancingo.tecnm.mx', NOW() - INTERVAL 2 DAY, 'INSCRITO', 1),
(@ev_hoy,    'ESTUDIANTE', 'Fernanda Ríos Castro',   '25520202', 'l25520202@chilpancingo.tecnm.mx', NOW() - INTERVAL 1 DAY, 'INSCRITO', 1),
(@ev_hoy,    'ESTUDIANTE', 'Ana López Ramírez',      '22520101', 'l22520101@chilpancingo.tecnm.mx', NOW() - INTERVAL 3 DAY, 'INSCRITO', 1),
(@ev_hoy,    'ESTUDIANTE', 'Luis Hernández Soto',    '22520102', 'l22520102@chilpancingo.tecnm.mx', NOW() - INTERVAL 3 DAY, 'INSCRITO', 1),
(@ev_hoy,    'INVITADO',   'Ricardo Salgado',        'SAGR750505XY2', 'rsalgado@ejemplo.com',           NOW() - INTERVAL 2 DAY, 'INSCRITO', 1),
(@ev_robot,  'ESTUDIANTE', 'María García Torres',    '22520103', 'l22520103@chilpancingo.tecnm.mx', NOW() - INTERVAL 4 DAY, 'INSCRITO', 1),
(@ev_robot,  'ESTUDIANTE', 'Jorge Martínez Ruiz',    '22520104', 'l22520104@chilpancingo.tecnm.mx', NOW() - INTERVAL 4 DAY, 'INSCRITO', 1),
(@ev_robot,  'DOCENTE',    'Patricia Morales',       'MOPP800101AB1', 'pmorales@chilpancingo.tecnm.mx', NOW() - INTERVAL 3 DAY, 'INSCRITO', 1),
-- Cancha de futbol (eventos ya realizados)
(@ev_futbol, 'ESTUDIANTE', 'Carlos Pérez Díaz',      '25520201', 'l25520201@chilpancingo.tecnm.mx', '2026-11-12 10:00:00', 'INSCRITO', 1),
(@ev_futbol, 'ESTUDIANTE', 'Luis Hernández Soto',    '22520102', 'l22520102@chilpancingo.tecnm.mx', '2026-11-12 10:20:00', 'INSCRITO', 1),
(@ev_futbol, 'ESTUDIANTE', 'Jorge Martínez Ruiz',    '22520104', 'l22520104@chilpancingo.tecnm.mx', '2026-11-12 11:05:00', 'INSCRITO', 1),
(@ev_futbol, 'ESTUDIANTE', 'Fernanda Ríos Castro',   '25520202', 'l25520202@chilpancingo.tecnm.mx', '2026-11-13 09:30:00', 'INSCRITO', 1),
(@ev_futbol, 'ESTUDIANTE', 'María García Torres',    '22520103', 'l22520103@chilpancingo.tecnm.mx', '2026-11-13 12:00:00', 'INSCRITO', 1),
(@ev_futbol, 'DOCENTE',    'Patricia Morales',       'MOPP800101AB1', 'pmorales@chilpancingo.tecnm.mx', '2026-11-13 13:00:00', 'INSCRITO', 1),
(@ev_rally,  'ESTUDIANTE', 'Ana López Ramírez',      '22520101', 'l22520101@chilpancingo.tecnm.mx', '2026-11-20 08:00:00', 'INSCRITO', 1),
(@ev_rally,  'ESTUDIANTE', 'Carlos Pérez Díaz',      '25520201', 'l25520201@chilpancingo.tecnm.mx', '2026-11-20 08:10:00', 'INSCRITO', 1),
(@ev_rally,  'ESTUDIANTE', 'Fernanda Ríos Castro',   '25520202', 'l25520202@chilpancingo.tecnm.mx', '2026-11-21 09:00:00', 'INSCRITO', 1),
(@ev_rally,  'INVITADO',   'Ricardo Salgado',        'SAGR750505XY2', 'rsalgado@ejemplo.com',           '2026-11-21 09:30:00', 'INSCRITO', 1);

-- Cada inscripción queda ligada a su usuario registrado (llave foránea id_usuario)
-- y con el mismo nombre y correo de su perfil
UPDATE inscripcion i JOIN usuario u ON u.numero_control = i.numero_control
SET i.id_usuario = u.id, i.estudiante = CONCAT(u.nombre, ' ', u.apellidos), i.email = u.email;

-- Códigos QR ya generados para los eventos de hoy (y uno de la Conferencia para probar el rechazo).
-- qr_imagen_base64 va vacío: la app dibuja la imagen al abrir "Ver QR".
INSERT INTO codigo_qr (inscripcion_id, codigo_hash, qr_imagen_base64, fecha_generacion, fecha_expiracion, fue_usado, estatus)
SELECT i.id, q.codigo, NULL, NOW(), TIMESTAMP(CURDATE(), '20:00:00'), q.usado, 1
FROM inscripcion i
JOIN (
  SELECT @ev_hoy   AS ev, '25520201'      AS nc, 'QR-BIENV-CARLOS'   AS codigo, 0 AS usado UNION ALL
  SELECT @ev_hoy,         '25520202',            'QR-BIENV-FERNANDA',           0 UNION ALL
  SELECT @ev_hoy,         '22520101',            'QR-BIENV-ANA',                1 UNION ALL
  SELECT @ev_hoy,         '22520102',            'QR-BIENV-LUIS',               0 UNION ALL
  SELECT @ev_hoy,         'SAGR750505XY2',       'QR-BIENV-RICARDO',            0 UNION ALL
  SELECT @ev_robot,       '22520103',            'QR-ROBOT-MARIA',              1 UNION ALL
  SELECT @ev_robot,       '22520104',            'QR-ROBOT-JORGE',              0 UNION ALL
  SELECT @ev_robot,       'MOPP800101AB1',       'QR-ROBOT-PATRICIA',           0 UNION ALL
  SELECT @ev_conf,        '22520101',            'QR-CONF-ANA',                 1
) q ON q.ev = i.evento_id AND q.nc = i.numero_control;

-- Entradas de HOY ya registradas (para que la lista del día ya muestre presentes)
INSERT INTO asistencia (inscripcion_id, evento_id, estudiante, fecha_asistencia, fecha_hora_entrada, metodo_validacion, asistio, estatus)
SELECT i.id, i.evento_id, i.estudiante, CURDATE(), TIMESTAMP(CURDATE(), '07:05:00'), 'QR', 1, 1
FROM inscripcion i
WHERE (i.evento_id = @ev_hoy AND i.numero_control = '22520101')
   OR (i.evento_id = @ev_robot AND i.numero_control = '22520103');

-- ---------------------------------------------------------------------
-- 7) ASISTENCIAS DE DÍAS PASADOS
--    La app solo permite registrar la del día actual; estas se cargan
--    directamente para demostrar el historial en la revisión.
-- ---------------------------------------------------------------------
INSERT INTO asistencia (inscripcion_id, evento_id, estudiante, fecha_asistencia, fecha_hora_entrada, metodo_validacion, asistio, estatus)
SELECT i.id, i.evento_id, i.estudiante, d.dia, TIMESTAMP(d.dia, d.hora), d.metodo, d.asistio, 1
FROM inscripcion i
JOIN (
  SELECT 'Ana López Ramírez'   AS est, DATE('2026-11-09') AS dia, TIME('08:41:12') AS hora, 'QR'     AS metodo, 1 AS asistio UNION ALL
  SELECT 'Luis Hernández Soto',        '2026-11-09',            '08:55:30',           'QR',               1 UNION ALL
  SELECT 'María García Torres',        '2026-11-09',            '09:03:05',           'MANUAL',           1 UNION ALL
  SELECT 'Ana López Ramírez',          '2026-11-10',            '08:47:51',           'QR',               1 UNION ALL
  SELECT 'Luis Hernández Soto',        '2026-11-10',            '09:00:00',           'MANUAL',           0 UNION ALL
  SELECT 'María García Torres',        '2026-11-11',            '08:52:18',           'QR',               1
) d ON d.est = i.estudiante
WHERE i.evento_id = @ev_taller AND i.estado = 'INSCRITO';

INSERT INTO asistencia (inscripcion_id, evento_id, estudiante, fecha_asistencia, fecha_hora_entrada, metodo_validacion, asistio, estatus)
SELECT i.id, i.evento_id, i.estudiante, '2026-11-20', TIMESTAMP('2026-11-20', '09:45:00'), 'QR', 1, 1
FROM inscripcion i
WHERE i.evento_id = @ev_conf AND i.estado = 'INSCRITO';

-- Cancha de futbol: torneo (2 días) y rally (1 día). María no asistió al torneo y Fernanda no fue al rally.
INSERT INTO asistencia (inscripcion_id, evento_id, estudiante, fecha_asistencia, fecha_hora_entrada, metodo_validacion, asistio, estatus)
SELECT i.id, i.evento_id, i.estudiante, d.dia, TIMESTAMP(d.dia, d.hora), d.metodo, 1, 1
FROM inscripcion i
JOIN (
  SELECT @ev_futbol AS ev, '25520201' AS nc, DATE('2026-11-17') AS dia, TIME('07:42:10') AS hora, 'QR' AS metodo UNION ALL
  SELECT @ev_futbol, '25520201',      '2026-11-18', '07:50:31', 'QR'     UNION ALL
  SELECT @ev_futbol, '22520102',      '2026-11-17', '07:55:02', 'QR'     UNION ALL
  SELECT @ev_futbol, '22520104',      '2026-11-17', '07:48:44', 'QR'     UNION ALL
  SELECT @ev_futbol, '22520104',      '2026-11-18', '07:58:15', 'MANUAL' UNION ALL
  SELECT @ev_futbol, '25520202',      '2026-11-18', '08:03:27', 'QR'     UNION ALL
  SELECT @ev_futbol, 'MOPP800101AB1', '2026-11-17', '07:40:00', 'MANUAL' UNION ALL
  SELECT @ev_futbol, 'MOPP800101AB1', '2026-11-18', '07:41:00', 'MANUAL' UNION ALL
  SELECT @ev_rally,  '22520101',      '2026-11-25', '06:45:19', 'QR'     UNION ALL
  SELECT @ev_rally,  '25520201',      '2026-11-25', '06:52:08', 'QR'     UNION ALL
  SELECT @ev_rally,  'SAGR750505XY2', '2026-11-25', '06:58:40', 'MANUAL'
) d ON d.ev = i.evento_id AND d.nc = i.numero_control;

-- Consultas de clima que se hicieron antes de los eventos de la cancha (al aire libre).
-- El rally tuvo alerta de lluvia y el organizador decidió MANTENERLO; después se realizó.
INSERT INTO clima (evento_id, fecha_evento, ciudad, latitud, longitud, temperatura, probabilidad_lluvia, condicion_climatica,
                   velocidad_viento, fecha_consulta, alerta_riesgo, motivo_riesgo, estatus) VALUES
(@ev_futbol, '2026-11-17', 'Chilpancingo', 17.5506, -99.5058, 24.6, 10, 'Parcialmente nublado', 11.8, '2026-11-15 18:20:00', 0, NULL, 1),
(@ev_rally,  '2026-11-25', 'Chilpancingo', 17.5506, -99.5058, 19.2, 65, 'Llovizna',             14.3, '2026-11-23 17:05:00', 1,
 'probabilidad de lluvia de 65% (umbral 60%)', 1);

-- ---------------------------------------------------------------------
-- 7.1) SOLICITUDES de ejemplo (el administrador las ve en "Solicitudes")
-- ---------------------------------------------------------------------
INSERT INTO solicitud (tipo, id_usuario, id_evento, titulo, descripcion, id_categoria, id_espacio, cupo_maximo,
                       fecha_propuesta, comentario, estado, respuesta, fecha_solicitud, fecha_respuesta, estatus) VALUES
-- Pendientes
('ORGANIZAR_EVENTO', (SELECT id FROM usuario WHERE numero_control = 'MOPP800101AB1'), NULL,
 'Concurso de Programación', 'Concurso por equipos de resolución de problemas con Java', @cat_acad, @esp_sala, 30,
 DATE_ADD(@prox_lunes, INTERVAL 14 DAY), 'Se necesitan 15 computadoras del laboratorio', 'PENDIENTE', NULL, NOW() - INTERVAL 1 DAY, NULL, 1),
('ORGANIZAR_EVENTO', (SELECT id FROM usuario WHERE numero_control = '22520101'), NULL,
 'Torneo de Ajedrez', 'Torneo abierto de ajedrez rápido', @cat_dep, @esp_admin, 20,
 NULL, 'Lo organiza el club de ajedrez', 'PENDIENTE', NULL, NOW() - INTERVAL 5 HOUR, NULL, 1),
('INSCRIPCION', (SELECT id FROM usuario WHERE numero_control = 'SAGR750505XY2'), @ev_semana,
 NULL, NULL, NULL, NULL, NULL, NULL, 'Me interesa dar una plática en la Semana de Ingeniería', 'PENDIENTE', NULL, NOW() - INTERVAL 3 HOUR, NULL, 1),
('INSCRIPCION', (SELECT id FROM usuario WHERE numero_control = 'MOPP800101AB1'), @ev_danza,
 NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'PENDIENTE', NULL, NOW() - INTERVAL 2 HOUR, NULL, 1),
-- Ya resuelta (rechazada)
('ORGANIZAR_EVENTO', (SELECT id FROM usuario WHERE numero_control = '25520201'), NULL,
 'Fiesta de fin de semestre', 'Convivio con música', @cat_cult, @esp_cancha, 200,
 NULL, NULL, 'RECHAZADA', 'El cupo rebasa la capacidad de la cancha', NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 3 DAY, 1);

-- ---------------------------------------------------------------------
-- 8) NOTIFICACIONES (las que habría generado el sistema)
-- ---------------------------------------------------------------------
INSERT INTO notificacion (usuario, numero_control, titulo, mensaje, tipo, fecha_envio, leido, estatus) VALUES
('Ana López Ramírez',   '22520101', 'Inscripción Confirmada - Taller de Programación', 'Tu inscripción al evento ''Taller de Programación'' ha sido confirmada y tu código QR de acceso ya está disponible.', 'SISTEMA', '2026-11-03 10:15:00', 1, 1),
('Jorge Martínez Ruiz', '22520104', 'En Lista de Espera - Taller de Programación',     'El cupo máximo (3) del evento ''Taller de Programación'' está lleno. Quedaste registrado en Lista de Espera y subirás automáticamente si se libera un lugar.', 'SISTEMA', '2026-11-05 13:20:00', 0, 1),
('Carlos Pérez Díaz',   '25520201', 'Inscripción Confirmada - Plática de Bienvenida',  'Tu inscripción al evento ''Plática de Bienvenida'' ha sido confirmada y tu código QR de acceso ya está disponible.', 'SISTEMA', NOW() - INTERVAL 2 DAY, 0, 1);

-- ---------------------------------------------------------------------
-- Verificación rápida
-- ---------------------------------------------------------------------
SELECT 'tipo_usuario' AS tabla, COUNT(*) AS filas FROM tipo_usuario
UNION ALL SELECT 'usuario',        COUNT(*) FROM usuario
UNION ALL SELECT 'autenticacion',  COUNT(*) FROM autenticacion
UNION ALL SELECT 'categorias',     COUNT(*) FROM categorias
UNION ALL SELECT 'espacios',       COUNT(*) FROM espacios
UNION ALL SELECT 'eventos',        COUNT(*) FROM eventos
UNION ALL SELECT 'agenda',         COUNT(*) FROM agenda
UNION ALL SELECT 'dia_habilitado', COUNT(*) FROM dia_habilitado
UNION ALL SELECT 'inscripcion',    COUNT(*) FROM inscripcion
UNION ALL SELECT 'asistencia',     COUNT(*) FROM asistencia
UNION ALL SELECT 'notificacion',   COUNT(*) FROM notificacion
UNION ALL SELECT 'clima',          COUNT(*) FROM clima
UNION ALL SELECT 'constancia',     COUNT(*) FROM constancia
UNION ALL SELECT 'reporte',        COUNT(*) FROM reporte
UNION ALL SELECT 'solicitud',      COUNT(*) FROM solicitud;
