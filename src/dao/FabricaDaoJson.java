package dao;

import dao.AdopcionDao;
import dao.AdoptanteDao;
import dao.AnimalDao;
import dao.FabricaDao;
import dao.Validaciones;

import java.nio.file.Path;

/** Crea los tres DAO que guardan sus datos en ficheros JSON dentro de un directorio. */
public class FabricaDaoJson implements FabricaDao {

    private final dao.json.AnimalDaoJson animales;
    private final dao.json.AdoptanteDaoJson adoptantes;
    private final AdopcionDaoJson adopciones;

    public FabricaDaoJson(Path directorio) {
        Validaciones.requerirNoNulo(directorio, "El directorio");
        this.animales = new dao.json.AnimalDaoJson(directorio);
        this.adoptantes = new dao.json.AdoptanteDaoJson(directorio);
        this.adopciones = new AdopcionDaoJson(directorio, animales, adoptantes);
        // Los DAO de animales y adoptantes necesitan conocer las adopciones (para no
        // borrar a quien tiene adopciones) y viceversa: se enlazan una vez creados.
        this.animales.setAdopciones(adopciones);
        this.adoptantes.setAdopciones(adopciones);
    }

    @Override
    public AnimalDao animales() {
        return animales;
    }

    @Override
    public AdoptanteDao adoptantes() {
        return adoptantes;
    }

    @Override
    public AdopcionDao adopciones() {
        return adopciones;
    }

    /** Los ficheros se abren y cierran en cada operación: no hay nada que liberar. */
    @Override
    public void close() {
    }
}