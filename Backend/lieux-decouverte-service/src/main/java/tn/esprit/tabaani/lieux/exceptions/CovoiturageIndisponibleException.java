package tn.esprit.tabaani.lieux.exceptions;

public class CovoiturageIndisponibleException
        extends RuntimeException {

    public CovoiturageIndisponibleException(
            String message,
            Throwable cause
    ) {
        super(message, cause);
    }
}