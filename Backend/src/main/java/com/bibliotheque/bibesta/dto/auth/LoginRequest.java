package com.bibliotheque.bibesta.dto.auth;

public record LoginRequest(
        String identifiant,
        String motDePasse) {
}