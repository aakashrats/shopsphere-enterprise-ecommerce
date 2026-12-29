
package com.shopsphere.service;

import com.shopsphere.entity.RefreshToken;
import com.shopsphere.entity.User;

public interface RefreshTokenService {

    RefreshToken createRefreshToken(User user);

    RefreshToken verifyRefreshToken(String token);

    RefreshToken rotateRefreshToken(String token);

    void revokeRefreshToken(String token);

    int revokeAllByUserId(Long userId);
}
