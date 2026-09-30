package com.smartpark.domain.auth.service;

public record PasswordChangedEvent(Long userId, Long resetTokenId) { }
