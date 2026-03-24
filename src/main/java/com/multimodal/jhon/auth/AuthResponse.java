package com.multimodal.jhon.auth;

public record AuthResponse(
        String token,
        String email,
        String name) {
}
