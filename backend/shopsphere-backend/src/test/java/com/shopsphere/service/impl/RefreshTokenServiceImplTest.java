
package com.shopsphere.service.impl;

import com.shopsphere.entity.RefreshToken;
import com.shopsphere.entity.User;
import com.shopsphere.exception.RefreshTokenException;
import com.shopsphere.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceImplTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private RefreshTokenServiceImpl refreshTokenService;

    private User activeUser;

    @BeforeEach
    void setUp() {
        activeUser = User.builder()
                .id(1L)
                .name("Akash")
                .email("akash@example.com")
                .password("encoded-password")
                .role("CUSTOMER")
                .status("ACTIVE")
                .build();

        ReflectionTestUtils.setField(
                refreshTokenService,
                "refreshTokenExpiration",
                604800000L
        );
    }

    @Test
    void createRefreshTokenShouldSaveValidToken() {
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RefreshToken result =
                refreshTokenService.createRefreshToken(activeUser);

        assertNotNull(result.getToken());
        assertEquals(activeUser, result.getUser());
        assertFalse(result.isRevoked());
        assertTrue(result.getExpiryDate().isAfter(LocalDateTime.now()));

        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void verifyRefreshTokenShouldReturnValidToken() {
        RefreshToken token = RefreshToken.builder()
                .id(1L)
                .token("valid-token")
                .user(activeUser)
                .expiryDate(LocalDateTime.now().plusDays(1))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByToken("valid-token"))
                .thenReturn(Optional.of(token));

        RefreshToken result =
                refreshTokenService.verifyRefreshToken("valid-token");

        assertEquals(token, result);
        verify(refreshTokenRepository).findByToken("valid-token");
    }

    @Test
    void verifyRefreshTokenShouldRejectUnknownToken() {
        when(refreshTokenRepository.findByToken("unknown-token"))
                .thenReturn(Optional.empty());

        assertThrows(
                RefreshTokenException.class,
                () -> refreshTokenService.verifyRefreshToken("unknown-token")
        );
    }

    @Test
    void verifyRefreshTokenShouldRejectRevokedToken() {
        RefreshToken token = RefreshToken.builder()
                .token("revoked-token")
                .user(activeUser)
                .expiryDate(LocalDateTime.now().plusDays(1))
                .revoked(true)
                .build();

        when(refreshTokenRepository.findByToken("revoked-token"))
                .thenReturn(Optional.of(token));

        assertThrows(
                RefreshTokenException.class,
                () -> refreshTokenService.verifyRefreshToken("revoked-token")
        );
    }

    @Test
    void verifyRefreshTokenShouldRejectExpiredToken() {
        RefreshToken token = RefreshToken.builder()
                .token("expired-token")
                .user(activeUser)
                .expiryDate(LocalDateTime.now().minusDays(1))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByToken("expired-token"))
                .thenReturn(Optional.of(token));

        assertThrows(
                RefreshTokenException.class,
                () -> refreshTokenService.verifyRefreshToken("expired-token")
        );
    }

    @Test
    void verifyRefreshTokenShouldRejectInactiveUser() {
        activeUser.setStatus("INACTIVE");

        RefreshToken token = RefreshToken.builder()
                .token("inactive-user-token")
                .user(activeUser)
                .expiryDate(LocalDateTime.now().plusDays(1))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByToken("inactive-user-token"))
                .thenReturn(Optional.of(token));

        assertThrows(
                RefreshTokenException.class,
                () -> refreshTokenService.verifyRefreshToken(
                        "inactive-user-token"
                )
        );
    }

    @Test
    void rotateRefreshTokenShouldRevokeOldAndCreateNewToken() {
        RefreshToken oldToken = RefreshToken.builder()
                .id(1L)
                .token("old-token")
                .user(activeUser)
                .expiryDate(LocalDateTime.now().plusDays(1))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByTokenForUpdate("old-token"))
                .thenReturn(Optional.of(oldToken));

        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RefreshToken result =
                refreshTokenService.rotateRefreshToken("old-token");

        assertTrue(oldToken.isRevoked());
        assertNotNull(result.getToken());
        assertNotEquals("old-token", result.getToken());
        assertEquals(activeUser, result.getUser());
        assertFalse(result.isRevoked());

        verify(refreshTokenRepository, times(2))
                .save(any(RefreshToken.class));
    }

    @Test
    void revokeRefreshTokenShouldRevokeActiveToken() {
        RefreshToken token = RefreshToken.builder()
                .token("active-token")
                .user(activeUser)
                .expiryDate(LocalDateTime.now().plusDays(1))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByToken("active-token"))
                .thenReturn(Optional.of(token));

        refreshTokenService.revokeRefreshToken("active-token");

        assertTrue(token.isRevoked());
        verify(refreshTokenRepository).save(token);
    }

    @Test
    void revokeRefreshTokenShouldNotSaveAlreadyRevokedToken() {
        RefreshToken token = RefreshToken.builder()
                .token("already-revoked")
                .user(activeUser)
                .expiryDate(LocalDateTime.now().plusDays(1))
                .revoked(true)
                .build();

        when(refreshTokenRepository.findByToken("already-revoked"))
                .thenReturn(Optional.of(token));

        refreshTokenService.revokeRefreshToken("already-revoked");

        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    void revokeAllByUserIdShouldReturnRepositoryCount() {
        when(refreshTokenRepository.revokeAllByUserId(1L))
                .thenReturn(2);

        int result = refreshTokenService.revokeAllByUserId(1L);

        assertEquals(2, result);
        verify(refreshTokenRepository).revokeAllByUserId(1L);
    }
}
