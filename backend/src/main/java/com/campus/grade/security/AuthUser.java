package com.campus.grade.security;

import com.campus.grade.domain.Role;

public record AuthUser(Long id, String username, String displayName, Role role, Long refId) {
}
