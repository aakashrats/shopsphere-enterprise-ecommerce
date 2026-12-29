
package com.shopsphere.service.impl;

import com.shopsphere.entity.RefreshToken;
import com.shopsphere.entity.User;
import com.shopsphere.exception.RefreshTokenException;
import com.shopsphere.repository.RefreshTokenRepository;
import com.shopsphere.service.RefreshTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${jwt.refresh-expiration:604800000}")
    private long refreshTokenExpiration;

    @Override
    @Transactional
    public RefreshToken createRefreshToken(User user) {

        RefreshToken refreshToken = RefreshToken.builder()
                .token(UUID.randomUUID().toString())
                .user(user)
                .expiryDate(
                        LocalDateTime.now()
                                .plusSeconds(refreshTokenExpiration / 1000)
                )
                .revoked(false)
                .build();

        return refreshTokenRepository.save(refreshToken);
    }

    @Override
    @Transactional(readOnly = true)
    public RefreshToken verifyRefreshToken(String token) {

        RefreshToken refreshToken = refreshTokenRepository.findByToken(token)
                .orElseThrow(() ->
                        new RefreshTokenException("Refresh token not found"));

        validateRefreshToken(refreshToken);

        return refreshToken;
    }

    @Override
    @Transactional
    public RefreshToken rotateRefreshToken(String token) {

        RefreshToken oldToken = refreshTokenRepository
                .findByTokenForUpdate(token)
                .orElseThrow(() ->
                        new RefreshTokenException("Refresh token not found"));

        validateRefreshToken(oldToken);

        oldToken.setRevoked(true);
        refreshTokenRepository.save(oldToken);

        return createRefreshToken(oldToken.getUser());
    }

    @Override
    @Transactional
    public void revokeRefreshToken(String token) {

        RefreshToken refreshToken = refreshTokenRepository.findByToken(token)
                .orElseThrow(() ->
                        new RefreshTokenException("Refresh token not found"));

        if (!refreshToken.isRevoked()) {
            refreshToken.setRevoked(true);
            refreshTokenRepository.save(refreshToken);
        }
    }

    @Override
    @Transactional
    public int revokeAllByUserId(Long userId) {
        return refreshTokenRepository.revokeAllByUserId(userId);
    }

    private void validateRefreshToken(RefreshToken refreshToken) {

        if (refreshToken.isRevoked()) {
            throw new RefreshTokenException(
                    "Refresh token has been revoked");
        }

        if (!refreshToken.getExpiryDate().isAfter(LocalDateTime.now())) {
            throw new RefreshTokenException(
                    "Refresh token has expired");
        }

        if (!"ACTIVE".equalsIgnoreCase(
                refreshToken.getUser().getStatus())) {
            throw new RefreshTokenException(
                    "User account is inactive");
        }
    }
}
