package aquarium;

import aquarium.feed.*;
import aquarium.media.*;
import aquarium.post.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Единственное место, где ошибки правил превращаются в коды HTTP. */
@RestControllerAdvice
@ConditionalOnWebApplication
class ApiErrors {
    @ExceptionHandler({InvalidPost.class, CannotFollowSelf.class, InvalidCursor.class, MethodArgumentNotValidException.class})
    ProblemDetail badRequest() { return ProblemDetail.forStatus(HttpStatus.BAD_REQUEST); }

    @ExceptionHandler({PostNotFound.class, AuthorNotFound.class})
    ProblemDetail notFound() { return ProblemDetail.forStatus(HttpStatus.NOT_FOUND); }

    @ExceptionHandler(UnsupportedImage.class)
    ProblemDetail unsupportedImage() { return ProblemDetail.forStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE); }

    @ExceptionHandler(MediaBusy.class)
    ProblemDetail busy() { return ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE); }
}
