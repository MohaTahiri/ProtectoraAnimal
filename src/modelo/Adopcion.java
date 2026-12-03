package modelo;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * Java Bean (Tema 3, 3.8.3): constructor sin argumentos, atributos privados
 * con get/set e implementa Serializable. Es lo que JSON-B necesita (Tema 4, 4.3.5).
 */
public class Adopcion implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String animalId;
    private String adoptanteId;
    private LocalDate fecha;   // Tema 4, 4.3.5.2: JSON-B trata java.time sin adaptadores
    private String observaciones;

    /** Constructor vacío: obligatorio para que JSON-B pueda reconstruir el objeto. */
    public Adopcion() {
    }

    /** Constructor para el uso normal: pasa por los setters para validar los datos. */
    public Adopcion(String id, String animalId, String adoptanteId,
                    LocalDate fecha, String observaciones) {
        setId(id);
        setAnimalId(animalId);
        setAdoptanteId(adoptanteId);
        setFecha(fecha);
        setObservaciones(observaciones);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("El ID de la adopción no puede estar vacío");
        }
        this.id = id;
    }

    public String getAnimalId() {
        return animalId;
    }

    public void setAnimalId(String animalId) {
        if (animalId == null || animalId.isBlank()) {
            throw new IllegalArgumentException("La adopción debe indicar el animal");
        }
        this.animalId = animalId;
    }

    public String getAdoptanteId() {
        return adoptanteId;
    }

    public void setAdoptanteId(String adoptanteId) {
        if (adoptanteId == null || adoptanteId.isBlank()) {
            throw new IllegalArgumentException("La adopción debe indicar el adoptante");
        }
        this.adoptanteId = adoptanteId;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        if (fecha == null) {
            throw new IllegalArgumentException("La fecha de adopción es obligatoria");
        }
        this.fecha = fecha;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public void setObservaciones(String observaciones) {
        this.observaciones = observaciones;
    }

    @Override
    public String toString() {
        return "Adopcion [id: " + id + ", animal: " + animalId + ", adoptante: " + adoptanteId
                + ", fecha: " + fecha + ", observaciones: " + observaciones + "]";
    }
}
