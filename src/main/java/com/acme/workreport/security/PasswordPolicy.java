package com.acme.workreport.security;

import com.acme.workreport.exception.ApiException;

import java.security.SecureRandom;

public final class PasswordPolicy {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordPolicy() {
    }

    /** At least 10 characters with a letter and a digit. */
    public static boolean isAcceptable(String password) {
        if (password == null || password.length() < 10 || password.length() > 100) {
            return false;
        }
        boolean letter = false;
        boolean digit = false;
        for (char c : password.toCharArray()) {
            letter |= Character.isLetter(c);
            digit |= Character.isDigit(c);
        }
        return letter && digit;
    }

    public static void require(String password) {
        if (!isAcceptable(password)) {
            throw ApiException.badRequest("WEAK_PASSWORD", "Use at least 10 characters including a letter and a number.");
        }
    }

    /** 14 random characters from an unambiguous alphabet, guaranteed to satisfy the policy. */
    public static String generateTemporary() {
        while (true) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 14; i++) {
                sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (isAcceptable(candidate)) {
                return candidate;
            }
        }
    }
}
