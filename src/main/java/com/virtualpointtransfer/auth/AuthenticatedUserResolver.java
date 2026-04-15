package com.virtualpointtransfer.auth;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.virtualpointtransfer.common.ApiException;
import com.virtualpointtransfer.common.ErrorCode;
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
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }

        try {
            return Long.valueOf(xUserIdHeader);
        } catch (NumberFormatException exception) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
    }

    private void validateUserExists(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
    }
}
