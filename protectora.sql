-- =====================================================================
-- Protectora de animales - Script de creación de la base de datos
-- SGBD: PostgreSQL (probado en un contenedor de Docker)
--
-- Uso: ejecutar conectado a la base de datos de la aplicación
-- (en nuestro caso, "aprendizaje"), por ejemplo desde DBeaver.
-- Se puede ejecutar varias veces: no da error si ya existe todo.
--
-- La aplicación ejecuta estas mismas sentencias al arrancar
-- (GestorConexiones.crearTablas()), así que este script sirve para
-- crear la base de datos a mano o revisarla sin ejecutar el programa.
-- =====================================================================


-- ---------------------------------------------------------------------
-- Tabla animales
-- Los enums de Java (Especie, EstadoSalud, TipoRegistro) se guardan
-- como texto con su nombre (PERRO, SANO, RESCATADO...).
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS animales (
    id            INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre        VARCHAR(50) NOT NULL,
    especie       VARCHAR(20) NOT NULL,
    edad          INT NOT NULL CHECK (edad >= 0),
    estado_salud  VARCHAR(30),
    tipo_registro VARCHAR(30),
    disponible    BOOLEAN NOT NULL DEFAULT TRUE
);


-- ---------------------------------------------------------------------
-- Tabla adoptantes
-- El email es UNIQUE: no puede haber dos adoptantes con el mismo.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS adoptantes (
    id       INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre   VARCHAR(100) NOT NULL,
    email    VARCHAR(100) NOT NULL UNIQUE,
    telefono VARCHAR(20)
);


-- ---------------------------------------------------------------------
-- Tabla adopciones
-- Relaciona un animal con un adoptante (relación N:M entre ambos,
-- con atributos propios: fecha y observaciones).
-- Las claves ajenas impiden adoptar un animal o un adoptante que no
-- existen, y borrar un animal o un adoptante que tiene adopciones.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS adopciones (
    id            INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    animal_id     INT NOT NULL,
    adoptante_id  INT NOT NULL,
    fecha         DATE NOT NULL,
    observaciones VARCHAR(255),
    CONSTRAINT fk_adopciones_animales
        FOREIGN KEY (animal_id) REFERENCES animales (id),
    CONSTRAINT fk_adopciones_adoptantes
        FOREIGN KEY (adoptante_id) REFERENCES adoptantes (id)
);


-- ---------------------------------------------------------------------
-- Procedimiento almacenado contar_adopciones
-- Devuelve en p_total el número de adopciones de un adoptante.
-- Si el adoptante no existe, lanza un error con el estado SQL P0002
-- (no_data_found), que Java traduce a EntidadNoEncontradaException.
-- Desde Java se llama con: CALL contar_adopciones(?, ?)
-- ---------------------------------------------------------------------
CREATE OR REPLACE PROCEDURE contar_adopciones(p_adoptante_id integer,
                                              INOUT p_total integer)
LANGUAGE plpgsql
AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM adoptantes WHERE id = p_adoptante_id) THEN
        RAISE EXCEPTION 'No existe el adoptante %', p_adoptante_id
            USING ERRCODE = 'P0002';
    END IF;

    SELECT count(*) INTO p_total
    FROM adopciones
    WHERE adoptante_id = p_adoptante_id;
END;
$$;


-- ---------------------------------------------------------------------
-- Prueba manual del procedimiento (opcional, desde DBeaver)
-- ---------------------------------------------------------------------
-- CALL contar_adopciones(1, NULL);     -- devuelve p_total
-- CALL contar_adopciones(999999, NULL); -- ERROR: No existe el adoptante 999999
