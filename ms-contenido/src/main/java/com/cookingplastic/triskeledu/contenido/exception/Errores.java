package com.cookingplastic.triskeledu.contenido.exception;

// Errores de negocio. El ManejadorErrores convierte cada uno en su código HTTP
public final class Errores {
    private Errores() {
    }

    // 404: el recurso no existe (o el rol no lo puede ver, RN-15)
    public static class NoEncontrado extends RuntimeException {
        public NoEncontrado(String mensaje) {
            super(mensaje);
        }
    }

    // 403: BKD-05, el rol o el dueño no permiten la operación
    public static class SinPermiso extends RuntimeException {
        public SinPermiso(String mensaje) {
            super(mensaje);
        }
    }

    // 409: la operación choca con una regla de negocio (RN-14, RN-20, RN-21, RN-30) o con un dato único
    public static class ReglaNegocio extends RuntimeException {
        public ReglaNegocio(String mensaje) {
            super(mensaje);
        }
    }

    // 400: un dato que no se puede validar con @Valid (por ejemplo, un archivo que no es imagen)
    public static class DatoInvalido extends RuntimeException {
        public DatoInvalido(String mensaje) {
            super(mensaje);
        }
    }

    // 503: EXC-06, otro microservicio no respondió
    public static class ServicioNoDisponible extends RuntimeException {
        public ServicioNoDisponible(String mensaje) {
            super(mensaje);
        }
    }
}
