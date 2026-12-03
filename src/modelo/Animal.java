package modelo;

import java.io.Serializable;

/**
 * Java Bean (Tema 3, 3.8.3): constructor sin argumentos, atributos privados
 * con get/set e implementa Serializable. Es lo que JSON-B necesita (Tema 4, 4.3.5).
 */
public class Animal implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String nombre;
    private Especie especie;
    private int edad;
    private EstadoSalud estadoSalud;
    private TipoRegistro tipoRegistro;
    private boolean disponible;

    /** Constructor vacío: obligatorio para que JSON-B pueda reconstruir el objeto. */
    public Animal() {
    }

    /** Constructor para el uso normal: pasa por los setters para validar los datos. */
    public Animal(String id, String nombre, Especie especie, int edad,
                  EstadoSalud estadoSalud, TipoRegistro tipoRegistro, boolean disponible) {
        setId(id);
        setNombre(nombre);
        setEspecie(especie);
        setEdad(edad);
        setEstadoSalud(estadoSalud);
        setTipoRegistro(tipoRegistro);
        setDisponible(disponible);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("El ID del animal no puede estar vacío");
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
        if (estadoSalud == null) {
            throw new IllegalArgumentException("El estado de salud es obligatorio");
        }
        this.estadoSalud = estadoSalud;
    }

    public TipoRegistro getTipoRegistro() {
        return tipoRegistro;
    }

    public void setTipoRegistro(TipoRegistro tipoRegistro) {
        if (tipoRegistro == null) {
            throw new IllegalArgumentException("El tipo de registro es obligatorio");
        }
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