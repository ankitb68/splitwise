package com.splitwise.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class DuplicateResourceException extends RuntimeException {

    private final String resourceType;
    private final String field;
    private final Object value;

    public DuplicateResourceException(String resourceType, String field, Object value) {
        super(resourceType + " already exists with " + field + ": " + value);
        this.resourceType = resourceType;
        this.field = field;
        this.value = value;
    }

    public String getResourceType() { return resourceType; }
    public String getField() { return field; }
    public Object getValue() { return value; }
}
