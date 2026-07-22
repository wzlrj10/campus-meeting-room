package com.shixun.meetingroom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shixun.meetingroom.dto.LoginRequest;
import com.shixun.meetingroom.dto.RegisterRequest;
import com.shixun.meetingroom.entity.SysRole;
import com.shixun.meetingroom.entity.SysUser;
import com.shixun.meetingroom.exception.BusinessException;
import com.shixun.meetingroom.mapper.SysRoleMapper;
import com.shixun.meetingroom.mapper.SysUserMapper;
import com.shixun.meetingroom.security.JwtUtil;
import com.shixun.meetingroom.security.LoginUser;
import com.shixun.meetingroom.security.UserContext;
import com.shixun.meetingroom.service.AuthService;
import com.shixun.meetingroom.util.PasswordUtil;
import com.shixun.meetingroom.vo.LoginResponse;
import com.shixun.meetingroom.vo.UserProfileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final SysUserMapper sysUserMapper;
    private final SysRoleMapper sysRoleMapper;
    private final JwtUtil jwtUtil;

    @Override
    public LoginResponse login(LoginRequest request) {
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername())
                .eq(SysUser::getDeleted, 0));
        if (user == null || !PasswordUtil.sha256(request.getPassword()).equalsIgnoreCase(user.getPasswordHash())) {
            throw new BusinessException("账号或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() == 0) {
            throw new BusinessException("账号已被禁用");
        }

        SysRole role = sysRoleMapper.selectById(user.getRoleId());
        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getRealName(), role.getRoleCode());
        return new LoginResponse(jwtUtil.createToken(loginUser), toProfile(user, role));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserProfileVO register(RegisterRequest request) {
        Long count = sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername()));
        if (count > 0) {
            throw new BusinessException("账号已存在");
        }

        SysRole role = sysRoleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, request.getRoleCode()));
        if (role == null) {
            throw new BusinessException("注册身份未初始化");
        }

        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setPasswordHash(PasswordUtil.sha256(request.getPassword()));
        user.setRealName(request.getRealName());
        user.setRoleId(role.getId());
        user.setDepartment(request.getDepartment());
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        user.setStatus(1);
        user.setDeleted(0);
        sysUserMapper.insert(user);
        return toProfile(user, role);
    }

    @Override
    public UserProfileVO currentUser() {
        Long userId = UserContext.userId();
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        SysUser user = sysUserMapper.selectById(userId);
        SysRole role = sysRoleMapper.selectById(user.getRoleId());
        return toProfile(user, role);
    }

    private UserProfileVO toProfile(SysUser user, SysRole role) {
        UserProfileVO vo = new UserProfileVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setRoleCode(role.getRoleCode());
        vo.setRoleName(role.getRoleName());
        vo.setDepartment(user.getDepartment());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setAvatarUrl(user.getAvatarUrl());
        return vo;
    }
}
