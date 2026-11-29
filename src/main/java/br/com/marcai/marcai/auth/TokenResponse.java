package br.com.marcai.marcai.auth;

public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {}
