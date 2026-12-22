package tn.esprit.tabaani.lieux.exceptions;

public class LocationIndisponibleException
        extends RuntimeException {

    public LocationIndisponibleException(
            String message,
            Throwable cause
    ) {
        super(message, cause);
    }
}