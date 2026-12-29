
package com.shopsphere.service.impl;

import com.shopsphere.dto.request.LoginRequest;
import com.shopsphere.dto.response.LoginResponse;
import com.shopsphere.entity.RefreshToken;
import com.shopsphere.entity.User;
import com.shopsphere.exception.InvalidCredentialsException;
import com.shopsphere.repository.UserRepository;
import com.shopsphere.service.JwtService;
import com.shopsphere.service.RefreshTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthServiceImpl authService;

    private LoginRequest loginRequest;
    private User activeUser;

    @BeforeEach
    void setUp() {
        loginRequest = new LoginRequest();
        loginRequest.setEmail("akash@example.com");
        loginRequest.setPassword("Password@123");

        activeUser = User.builder()
                .id(1L)
                .name("Akash")
                .email("akash@example.com")
                .password("encoded-password")
                .role("CUSTOMER")
                .status("ACTIVE")
                .build();
    }

    @Test
    void loginShouldReturnTokensForValidCredentials() {

        when(userRepository.findByEmail("akash@example.com"))
                .thenReturn(Optional.of(activeUser));

        when(passwordEncoder.matches(
                "Password@123", "encoded-password"))
                .thenReturn(true);

        when(jwtService.generateToken("akash@example.com"))
                .thenReturn("access-token");

        RefreshToken refreshToken = RefreshToken.builder()
                .id(1L)
                .token("refresh-token")
                .user(activeUser)
                .build();

        when(refreshTokenService.createRefreshToken(activeUser))
                .thenReturn(refreshToken);

        LoginResponse response = authService.login(loginRequest);

        assertNotNull(response);
        assertEquals("access-token", response.getAccessToken());
        assertEquals("refresh-token", response.getRefreshToken());
        assertEquals("Bearer", response.getTokenType());

        verify(refreshTokenService).createRefreshToken(activeUser);
    }

    @Test
    void loginShouldRejectUnknownEmail() {

        when(userRepository.findByEmail("akash@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(loginRequest)
        );

        verify(passwordEncoder, never())
                .matches(anyString(), anyString());

        verify(refreshTokenService, never())
                .createRefreshToken(any());
    }

    @Test
    void loginShouldRejectIncorrectPassword() {

        when(userRepository.findByEmail("akash@example.com"))
                .thenReturn(Optional.of(activeUser));

        when(passwordEncoder.matches(
                "Password@123", "encoded-password"))
                .thenReturn(false);

        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(loginRequest)
        );

        verify(refreshTokenService, never())
                .createRefreshToken(any());
    }

    @Test
    void loginShouldRejectInactiveUser() {

        activeUser.setStatus("INACTIVE");

        when(userRepository.findByEmail("akash@example.com"))
                .thenReturn(Optional.of(activeUser));

        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(loginRequest)
        );

        verify(passwordEncoder, never())
                .matches(anyString(), anyString());

        verify(refreshTokenService, never())
                .createRefreshToken(any());
    }

    @Test
    void refreshShouldRotateRefreshToken() {

        RefreshToken newRefreshToken = RefreshToken.builder()
                .id(2L)
                .token("new-refresh-token")
                .user(activeUser)
                .build();

        when(refreshTokenService.rotateRefreshToken("old-refresh-token"))
                .thenReturn(newRefreshToken);

        when(jwtService.generateToken("akash@example.com"))
                .thenReturn("new-access-token");

        LoginResponse response =
                authService.refreshAccessToken("old-refresh-token");

        assertNotNull(response);
        assertEquals("new-access-token", response.getAccessToken());
        assertEquals("new-refresh-token", response.getRefreshToken());
        assertEquals("Bearer", response.getTokenType());

        verify(refreshTokenService)
                .rotateRefreshToken("old-refresh-token");
    }
}
