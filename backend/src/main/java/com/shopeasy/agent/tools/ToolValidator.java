package com.shopeasy.agent.tools;

import com.shopeasy.agent.service.ToolException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ToolValidator {

    private final Validator validator;

    public ToolValidator(Validator validator) {
        this.validator = validator;
    }

    // Throws ToolException with a readable message if the input is invalid.
    public <T> T check(T input) {
        Set<ConstraintViolation<T>> errors = validator.validate(input);
        if (!errors.isEmpty()) {
            String message = errors.stream()
                    .map(e -> e.getPropertyPath() + " " + e.getMessage())
                    .collect(Collectors.joining(", "));
            throw new ToolException("Invalid input: " + message);
        }
        return input;
    }
}
