package modelo;

import java.io.Serializable;

/**
 * Java Bean (Tema 3, 3.8.3): constructor sin argumentos, atributos privados
 * con get/set e implementa Serializable. Es lo que JSON-B necesita (Tema 4, 4.3.5).
 */
public class Animal implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;          // lo asigna el DAO al crear (0 = todavía no guardado)
    private String nombre;
    private Especie especie;
    private int edad;
    private EstadoSalud estadoSalud;
    private TipoRegistro tipoRegistro;
    private boolean disponible;

    /** Constructor vacío: obligatorio para que JSON-B pueda reconstruir el objeto. */
    public Animal() {
    }

    /**
     * Constructor para el uso normal: pasa por los setters para validar los datos.
     * No recibe el ID: lo asigna el DAO al guardar el animal.
     */
    public Animal(String nombre, Especie especie, int edad,
                  EstadoSalud estadoSalud, TipoRegistro tipoRegistro, boolean disponible) {
        setNombre(nombre);
        setEspecie(especie);
        setEdad(edad);
        setEstadoSalud(estadoSalud);
        setTipoRegistro(tipoRegistro);
        setDisponible(disponible);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("El ID del animal debe ser mayor que 0");
        }
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del animal no puede estar vacío");
        }
        this.nombre = nombre;
    }

    public Especie getEspecie() {
        return especie;
    }

    public void setEspecie(Especie especie) {
        if (especie == null) {
            throw new IllegalArgumentException("La especie es obligatoria");
        }
        this.especie = especie;
    }

    public int getEdad() {
        return edad;
    }

    public void setEdad(int edad) {
        if (edad < 0) {
            throw new IllegalArgumentException("La edad no puede ser negativa");
        }
        this.edad = edad;
    }

    public EstadoSalud getEstadoSalud() {
        return estadoSalud;
    }

    public void setEstadoSalud(EstadoSalud estadoSalud) {
        this.estadoSalud = estadoSalud;
    }

    public TipoRegistro getTipoRegistro() {
        return tipoRegistro;
    }

    public void setTipoRegistro(TipoRegistro tipoRegistro) {
        this.tipoRegistro = tipoRegistro;
    }

    public boolean isDisponible() {
        return disponible;
    }

    public void setDisponible(boolean disponible) {
        this.disponible = disponible;
    }

    @Override
    public String toString() {
        return "Animal [id: " + id + ", nombre: " + nombre + ", especie: " + especie
                + ", edad: " + edad + ", salud: " + estadoSalud
                + ", registro: " + tipoRegistro + ", disponible: " + disponible + "]";
    }
}
