package com.bizflow.bizflow.service;

import com.bizflow.bizflow.repository.AuthRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class BusinessMembershipService {
    private final AuthRepository authRepository;

    public Member requireMember(String email) {
        Long businessId = requireBusinessId(email);
        var matchingUser = authRepository.findUserByEmailAndEnabled(email, true);
        if (matchingUser.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active user was found.");
        }
        var user = matchingUser.get();
        Long userId = user.getId();
        return new Member(businessId, userId);
    }

    private Long requireBusinessId(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
        }
        Long businessId = authRepository.findBusinessIdByUserEmail(email);
        if (businessId == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No business membership was found.");
        }
        return businessId;
    }

    public record Member(Long businessId, Long userId) {
    }
}
