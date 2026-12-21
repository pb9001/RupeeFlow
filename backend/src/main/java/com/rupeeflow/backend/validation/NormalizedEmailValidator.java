package com.rupeeflow.backend.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Locale;

public final class NormalizedEmailValidator implements ConstraintValidator<ValidNormalizedEmail,String> {
 @Override public boolean isValid(String value, ConstraintValidatorContext context) {
  if(value==null)return true;
  String trimmed=value.trim();
  if(trimmed.isEmpty())return true;
  context.disableDefaultConstraintViolation();
  context.buildConstraintViolationWithTemplate("must be a well-formed email address").addConstraintViolation();
  return java.util.regex.Pattern.matches("(?i)^[A-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?(?:\\.[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?)+$",trimmed.toLowerCase(Locale.ROOT));
 }
}
