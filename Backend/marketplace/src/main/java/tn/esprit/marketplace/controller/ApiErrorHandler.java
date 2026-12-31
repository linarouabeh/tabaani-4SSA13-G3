package tn.esprit.marketplace.controller;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestControllerAdvice
public class ApiErrorHandler {
    // Suppression d'un élément encore utilisé (catégorie avec matériel, matériel réservé...)
    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> used(DataIntegrityViolationException e) {
        return Map.of("message", "Opération impossible : cet élément est lié à d'autres données");
    }
}
