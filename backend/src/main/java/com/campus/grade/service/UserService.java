package com.campus.grade.service;

import com.campus.grade.domain.Role;
import com.campus.grade.dto.AdminDtos;
import com.campus.grade.exception.ApiException;
import com.campus.grade.repository.BaseDataRepository;
import com.campus.grade.repository.UserRepository;
import com.campus.grade.security.AuthUser;
import com.campus.grade.security.PasswordHasher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final BaseDataRepository baseDataRepository;
    private final PasswordHasher passwordHasher;

    public UserService(UserRepository userRepository, BaseDataRepository baseDataRepository,
                       PasswordHasher passwordHasher) {
        this.userRepository = userRepository;
        this.baseDataRepository = baseDataRepository;
        this.passwordHasher = passwordHasher;
    }

    public List<AdminDtos.UserRow> listUsers(String role, String keyword) {
        String normalizedRole = null;
        if (role != null && !role.isBlank()) {
            try {
                normalizedRole = Role.valueOf(role.trim().toUpperCase()).name();
            } catch (IllegalArgumentException ex) {
                throw ApiException.badRequest("未知的角色筛选条件");
            }
        }
        return userRepository.list(normalizedRole, keyword);
    }

    private Long validateRoleReference(Role role, Long refId, Long excludeId) {
        if (role == Role.ADMIN) {
            if (refId != null) {
                throw ApiException.badRequest("管理员账号不绑定教师或学生档案");
            }
            return null;
        }
        if (refId == null) {
            throw ApiException.badRequest(role == Role.TEACHER ? "请选择要绑定的教师档案" : "请选择要绑定的学生档案");
        }
        if (role == Role.TEACHER && !baseDataRepository.teacherExists(refId)) {
            throw ApiException.badRequest("所选教师档案不存在");
        }
        if (role == Role.STUDENT && !baseDataRepository.studentExists(refId)) {
            throw ApiException.badRequest("所选学生档案不存在");
        }
        if (userRepository.findRoleRefConflict(role, refId, excludeId).isPresent()) {
            throw ApiException.conflict(role == Role.TEACHER ? "该教师已绑定其他登录账号" : "该学生已绑定其他登录账号");
        }
        return refId;
    }

    @Transactional
    public AdminDtos.UserRow create(AdminDtos.UserCreate request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsUsername(username)) {
            throw ApiException.conflict("用户名已存在，请更换后重试");
        }
        Long refId = validateRoleReference(request.role(), request.refId(), null);
        long id = userRepository.insert(username, passwordHasher.hash(request.password()),
                request.displayName().trim(), request.role(), refId);
        return userRepository.findRowById(id)
                .orElseThrow(() -> ApiException.notFound("账号创建失败"));
    }

    @Transactional
    public AdminDtos.UserRow update(Long id, AdminDtos.UserUpdate request, AuthUser currentAdmin) {
        UserRepository.UserAccount existing = userRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("账号不存在或已被删除"));
        if (id.equals(currentAdmin.id())) {
            if (!request.enabled()) {
                throw ApiException.badRequest("不能停用当前登录的管理员账号");
            }
            if (request.role() != Role.ADMIN) {
                throw ApiException.badRequest("不能修改当前登录账号的管理员角色");
            }
            if (request.refId() != null) {
                throw ApiException.badRequest("管理员账号不绑定教师或学生档案");
            }
        }
        Long refId = validateRoleReference(request.role(), request.refId(), id);
        userRepository.update(id, request.displayName().trim(), request.role(), refId, request.enabled());
        if (request.password() != null) {
            userRepository.updatePassword(id, passwordHasher.hash(request.password()));
        }
        return userRepository.findRowById(existing.id())
                .orElseThrow(() -> ApiException.notFound("账号不存在或已被删除"));
    }
}
