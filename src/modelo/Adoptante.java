package modelo;

import java.io.Serializable;

/**
 * Java Bean (Tema 3, 3.8.3): constructor sin argumentos, atributos privados
 * con get/set e implementa Serializable. Es lo que JSON-B necesita (Tema 4, 4.3.5).
 */
public class Adoptante implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;          // lo asigna el DAO al crear (0 = todavía no guardado)
    private String nombre;
    private String email;
    private String telefono;

    /** Constructor vacío: obligatorio para que JSON-B pueda reconstruir el objeto. */
    public Adoptante() {
    }

    /**
     * Constructor para el uso normal: pasa por los setters para validar los datos.
     * No recibe el ID: lo asigna el DAO al guardar el adoptante.
     */
    public Adoptante(String nombre, String email, String telefono) {
        setNombre(nombre);
        setEmail(email);
        setTelefono(telefono);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("El ID del adoptante debe ser mayor que 0");
        }
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del adoptante no puede estar vacío");
        }
        this.nombre = nombre;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        if (email == null || !email.contains("@")) {
            throw new IllegalArgumentException("El email no es válido: " + email);
        }
        this.email = email;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    @Override
    public String toString() {
        return "Adoptante [id: " + id + ", nombre: " + nombre
                + ", email: " + email + ", teléfono: " + telefono + "]";
    }
}
