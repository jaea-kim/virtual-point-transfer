package com.virtualpointtransfer.auth;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.virtualpointtransfer.common.exception.UnauthorizedException;
import com.virtualpointtransfer.repository.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthenticatedUserResolver {

    private final UserRepository userRepository;

    public Long resolveAuthenticatedUserId(String xUserIdHeader) {
        Long userId = parseUserId(xUserIdHeader);
        validateUserExists(userId);
        return userId;
    }

    private Long parseUserId(String xUserIdHeader) {
        if (!StringUtils.hasText(xUserIdHeader)) {
            throw new UnauthorizedException("X-USER-ID 헤더는 필수입니다.");
        }

        try {
            return Long.valueOf(xUserIdHeader);
        } catch (NumberFormatException exception) {
            throw new UnauthorizedException("X-USER-ID는 숫자여야 합니다.");
        }
    }

    private void validateUserExists(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new UnauthorizedException("사용자를 찾을 수 없습니다.");
        }
    }
}
