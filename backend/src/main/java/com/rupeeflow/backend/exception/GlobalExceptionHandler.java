package com.rupeeflow.backend.exception;
import jakarta.servlet.http.HttpServletRequest; import org.springframework.http.*; import org.springframework.security.access.AccessDeniedException; import org.springframework.security.core.AuthenticationException; import org.springframework.validation.FieldError; import org.springframework.web.bind.MethodArgumentNotValidException; import org.springframework.web.bind.annotation.*;
import java.time.Instant; import java.util.*;
@RestControllerAdvice
public class GlobalExceptionHandler {
 @ExceptionHandler(ResourceNotFoundException.class) ResponseEntity<ApiError> notFound(ResourceNotFoundException e,HttpServletRequest r){return error(HttpStatus.NOT_FOUND,e.getMessage(),r,null);}
 @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class) ResponseEntity<ApiError> staticNotFound(org.springframework.web.servlet.resource.NoResourceFoundException e,HttpServletRequest r){return error(HttpStatus.NOT_FOUND,"Resource not found",r,null);}
 @ExceptionHandler(DuplicateResourceException.class) ResponseEntity<ApiError> conflict(DuplicateResourceException e,HttpServletRequest r){return error(HttpStatus.CONFLICT,e.getMessage(),r,null);}
 @ExceptionHandler(BadRequestException.class) ResponseEntity<ApiError> bad(BadRequestException e,HttpServletRequest r){return error(HttpStatus.BAD_REQUEST,e.getMessage(),r,null);}
 @ExceptionHandler(ForbiddenException.class) ResponseEntity<ApiError> forbidden(ForbiddenException e,HttpServletRequest r){return error(HttpStatus.FORBIDDEN,e.getMessage(),r,null);}
 @ExceptionHandler(AuthenticationException.class) ResponseEntity<ApiError> unauthorized(AuthenticationException e,HttpServletRequest r){return error(HttpStatus.UNAUTHORIZED,"Authentication required",r,null);}
 @ExceptionHandler(AccessDeniedException.class) ResponseEntity<ApiError> denied(AccessDeniedException e,HttpServletRequest r){return error(HttpStatus.FORBIDDEN,"Access denied",r,null);}
 @ExceptionHandler(MethodArgumentNotValidException.class) ResponseEntity<ApiError> validation(MethodArgumentNotValidException e,HttpServletRequest r){Map<String,String> fields=new LinkedHashMap<>(); for(FieldError f:e.getBindingResult().getFieldErrors()) fields.put(f.getField(),f.getDefaultMessage()); return error(HttpStatus.BAD_REQUEST,"Validation failed",r,fields);}
 @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
 ResponseEntity<ApiError> malformed(org.springframework.http.converter.HttpMessageNotReadableException e,HttpServletRequest r){
  Map<String,String> fields=new LinkedHashMap<>();
  if(e.getCause() instanceof tools.jackson.databind.DatabindException binding){
   var path=binding.getPath();
   if(!path.isEmpty() && path.getLast().getPropertyName()!=null) fields.put(path.getLast().getPropertyName(),"Invalid value or format");
  }
  return error(HttpStatus.BAD_REQUEST,"Invalid JSON field value or format",r,fields);
 }
 @ExceptionHandler(org.springframework.web.bind.MissingServletRequestParameterException.class)
 ResponseEntity<ApiError> missing(org.springframework.web.bind.MissingServletRequestParameterException e,HttpServletRequest r){return error(HttpStatus.BAD_REQUEST,"Missing query parameter",r,Map.of(e.getParameterName(),"Required"));}
 @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
 ResponseEntity<ApiError> mismatch(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException e,HttpServletRequest r){return error(HttpStatus.BAD_REQUEST,"Invalid parameter",r,Map.of(e.getName(),"Invalid value or format"));}
 @ExceptionHandler(Exception.class) ResponseEntity<ApiError> unknown(Exception e,HttpServletRequest r){return error(HttpStatus.INTERNAL_SERVER_ERROR,"An unexpected error occurred",r,null);}
 private ResponseEntity<ApiError> error(HttpStatus status,String message,HttpServletRequest r,Map<String,String> fields){return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(new ApiError(Instant.now(),status.value(),message,r.getRequestURI(),fields));}
}
