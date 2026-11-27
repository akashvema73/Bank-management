package com.villagebank;
public class ForbiddenException extends RuntimeException {
    public ForbiddenException() { super("Access denied"); }
}
