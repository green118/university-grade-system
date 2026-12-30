package com.campus.grade.service;

import com.campus.grade.domain.Role;
import com.campus.grade.dto.AuthDtos;
import com.campus.grade.exception.ApiException;
import com.campus.grade.repository.UserRepository;
import com.campus.grade.security.AuthUser;
import com.campus.grade.security.PasswordHasher;
import com.campus.grade.security.TokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final TokenService tokenService;

    public AuthService(UserRepository userRepository, PasswordHasher passwordHasher, TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.tokenService = tokenService;
    }

    private AuthDtos.UserView toView(UserRepository.UserAccount account) {
        return new AuthDtos.UserView(account.id(), account.username(), account.displayName(), account.role(),
                account.refId());
    }

    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest request) {
        String username = request.username().trim();
        UserRepository.UserAccount account = userRepository.findByUsername(username)
                .orElseThrow(() -> ApiException.unauthorized("用户名或密码错误"));
        if (!passwordHasher.matches(request.password(), account.passwordHash())) {
            throw ApiException.unauthorized("用户名或密码错误");
        }
        if (!account.enabled()) {
            throw ApiException.forbidden("账号已被停用，请联系教务管理员");
        }
        TokenService.IssuedToken issued = tokenService.issue(account);
        return new AuthDtos.LoginResponse(issued.token(), issued.expiresAt(), toView(account));
    }

    public AuthDtos.UserView me(AuthUser user) {
        UserRepository.UserAccount account = userRepository.findById(user.id())
                .orElseThrow(() -> ApiException.unauthorized("账号不存在或已被删除"));
        return toView(account);
    }

    @Transactional
    public void changePassword(AuthUser user, AuthDtos.ChangePasswordRequest request) {
        UserRepository.UserAccount account = userRepository.findById(user.id())
                .orElseThrow(() -> ApiException.unauthorized("账号不存在或已被删除"));
        if (!passwordHasher.matches(request.oldPassword(), account.passwordHash())) {
            throw ApiException.badRequest("当前密码不正确");
        }
        if (passwordHasher.matches(request.newPassword(), account.passwordHash())) {
            throw ApiException.badRequest("新密码不能与当前密码相同");
        }
        userRepository.updatePassword(account.id(), passwordHasher.hash(request.newPassword()));
    }
}
