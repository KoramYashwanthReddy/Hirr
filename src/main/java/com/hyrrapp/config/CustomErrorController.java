package com.hyrrapp.config;

import com.hyrrapp.common.api.ErrorResponse;
import com.hyrrapp.common.exception.ErrorCode;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public class CustomErrorController implements ErrorController {

    @RequestMapping("/error")
    public Object handleError(HttpServletRequest request) {
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int statusCode = HttpStatus.INTERNAL_SERVER_ERROR.value();
        if (status != null) {
            try {
                statusCode = Integer.parseInt(status.toString());
            } catch (NumberFormatException ignored) {
            }
        }

        String acceptHeader = request.getHeader("Accept");
        String originalUri = (String) request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        if (originalUri == null) {
            originalUri = request.getRequestURI();
        }

        boolean isHtmlRequest = (acceptHeader != null && acceptHeader.contains(MediaType.TEXT_HTML_VALUE)) 
                || !originalUri.startsWith("/api");

        if (isHtmlRequest) {
            if (statusCode == HttpStatus.UNAUTHORIZED.value()) {
                return "redirect:/401";
            } else if (statusCode == HttpStatus.FORBIDDEN.value()) {
                return "redirect:/403";
            } else if (statusCode == HttpStatus.NOT_FOUND.value()) {
                return "redirect:/404";
            } else if (statusCode == HttpStatus.BAD_REQUEST.value()) {
                return "redirect:/400";
            } else if (statusCode == HttpStatus.TOO_MANY_REQUESTS.value()) {
                return "redirect:/429";
            } else if (statusCode == HttpStatus.SERVICE_UNAVAILABLE.value()) {
                return "redirect:/503";
            } else {
                return "redirect:/500";
            }
        }

        HttpStatus httpStatus = HttpStatus.resolve(statusCode);
        if (httpStatus == null) {
            httpStatus = HttpStatus.INTERNAL_SERVER_ERROR;
        }

        ErrorCode errorCode = ErrorCode.INTERNAL_SERVER_ERROR;
        if (statusCode == 401) errorCode = ErrorCode.UNAUTHORIZED;
        else if (statusCode == 403) errorCode = ErrorCode.ACCESS_DENIED;
        else if (statusCode == 404) errorCode = ErrorCode.RESOURCE_NOT_FOUND;

        ErrorResponse response = ErrorResponse.of(
                statusCode,
                httpStatus.getReasonPhrase(),
                errorCode,
                "An error occurred while processing the request (" + statusCode + ")",
                originalUri
        );

        return ResponseEntity.status(httpStatus).body(response);
    }
}
