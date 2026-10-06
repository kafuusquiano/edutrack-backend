package com.edutrack.security;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.List;

/**
 * Política de contraseña: 8 a 64 caracteres, con mayúscula, minúscula, número y símbolo.
 * Debe coincidir con frontend/src/utils/politicaPassword.js (la lista que ve el usuario al escribirla).
 * El máximo de 64 evita el límite de 72 bytes de BCrypt, que ignora el resto en silencio.
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PasswordSegura.Validador.class)
public @interface PasswordSegura {

    String message() default "no cumple los requisitos de seguridad";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<PasswordSegura, String> {
        @Override
        public boolean isValid(String password, ConstraintValidatorContext ctx) {
            if (password == null) return true;   // la obligatoriedad la decide @NotBlank
            List<String> faltan = new ArrayList<>();
            if (password.length() < 8 || password.length() > 64) faltan.add("entre 8 y 64 caracteres");
            if (!password.chars().anyMatch(Character::isUpperCase)) faltan.add("una mayúscula");
            if (!password.chars().anyMatch(Character::isLowerCase)) faltan.add("una minúscula");
            if (!password.chars().anyMatch(Character::isDigit))     faltan.add("un número");
            if (password.chars().allMatch(Character::isLetterOrDigit)) faltan.add("un símbolo (por ejemplo ! @ # $ %)");
            if (faltan.isEmpty()) return true;

            ctx.disableDefaultConstraintViolation();
            ctx.buildConstraintViolationWithTemplate("debe tener " + String.join(", ", faltan))
               .addConstraintViolation();
            return false;
        }
    }
}
