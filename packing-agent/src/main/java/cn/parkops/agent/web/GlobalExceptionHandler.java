package cn.parkops.agent.web;

import cn.parkops.agent.client.ParkingCoreException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    @ExceptionHandler(ParkingCoreException.class)
    public ResponseEntity<ApiError> core(ParkingCoreException error) {
        HttpStatus status = error.getStatus() == 401 ? HttpStatus.UNAUTHORIZED
                : error.getStatus() == 403 ? HttpStatus.FORBIDDEN : HttpStatus.BAD_GATEWAY;
        return ResponseEntity.status(status).body(new ApiError(status.value(), error.getMessage(), Instant.now()));
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentNotValidException.class})
    public ResponseEntity<ApiError> invalid(Exception error) {
        return ResponseEntity.badRequest().body(new ApiError(400, "请求参数不正确", Instant.now()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> unavailable(Exception error) {
        log.error("Agent request failed", error);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiError(503, "Agent服务暂时不可用", Instant.now()));
    }
}
