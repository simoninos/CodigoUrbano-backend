package com.cookingplastic.triskeledu.usuarios.exception;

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

    // 503: EXC-06, otro microservicio no respondió
    public static class ServicioNoDisponible extends RuntimeException {
        public ServicioNoDisponible(String mensaje) {
            super(mensaje);
        }
    }

    // 401: RN-19, correo o contraseña incorrectos. El mensaje no dice cuál de los dos falló
    public static class NoAutorizado extends RuntimeException {
        public NoAutorizado(String mensaje) {
            super(mensaje);
        }
    }

    // Error de un campo concreto, para mostrarlo bajo ese campo en la app (RN-18).
    // 409 si el dato ya existe (correo o nombre repetido); 400 si no es válido (código o contraseña actual)
    public static class ErrorDeCampo extends RuntimeException {
        private final String campo;
        private final boolean conflicto;

        private ErrorDeCampo(String campo, String mensaje, boolean conflicto) {
            super(mensaje);
            this.campo = campo;
            this.conflicto = conflicto;
        }

        public static ErrorDeCampo enUso(String campo, String mensaje) {
            return new ErrorDeCampo(campo, mensaje, true);
        }

        public static ErrorDeCampo invalido(String campo, String mensaje) {
            return new ErrorDeCampo(campo, mensaje, false);
        }

        public String campo() {
            return campo;
        }

        public boolean conflicto() {
            return conflicto;
        }
    }
}
